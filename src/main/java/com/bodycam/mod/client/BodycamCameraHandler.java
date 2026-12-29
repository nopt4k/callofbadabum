package com.bodycam.mod.client;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.item.BodycamGunItem;
import com.bodycam.mod.item.MedkitItem;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.PingPacket;
import com.bodycam.mod.network.ReloadPacket;
import com.bodycam.mod.network.ShootPacket;
import com.bodycam.mod.network.SquadSyncPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, value = Dist.CLIENT)
public class BodycamCameraHandler {

    private static final ResourceLocation BODYCAM_SHADER =
            new ResourceLocation(BodycamMod.MOD_ID, "shaders/post/bodycam.json");
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static boolean bodycamEnabled = true;
    private static boolean shaderActive = false;
    private static boolean aiming = false;
    private static boolean prevLeftDown = false;

    private static float currentRoll = 0f;
    private static float leanRoll = 0f;
    private static float recoilPitch = 0f;
    private static float recoilYaw = 0f;
    private static float visualKick = 0f;
    private static float walkPhase = 0f;
    private static float currentFov = 104f;
    private static int localShotCooldown = 0;

    public static boolean isAiming() {
        return aiming;
    }

    public static float getVisualKick() {
        return visualKick;
    }

    public static void addRecoil(float pitch, float yaw) {
        float mult = aiming ? 0.58f : 1.0f;
        recoilPitch += pitch * mult;
        recoilYaw += (float) ((Math.random() - 0.5) * 2.0 * yaw * mult);
        visualKick = Math.min(visualKick + 1.0f, 1.8f);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.screen != null) {
            aiming = false;
            return;
        }

        if (localShotCooldown > 0) localShotCooldown--;

        while (ModKeyBindings.TOGGLE_BODYCAM.consumeClick()) {
            bodycamEnabled = !bodycamEnabled;
        }

        // Tactical Co-op Ping (V key)
        while (ModKeyBindings.TACTICAL_PING.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new PingPacket());
        }

        boolean wantShader = bodycamEnabled && mc.options.getCameraType().isFirstPerson();
        if (wantShader && !shaderActive) {
            try {
                mc.gameRenderer.loadEffect(BODYCAM_SHADER);
                shaderActive = true;
            } catch (Exception ignored) {
                shaderActive = false;
            }
        } else if (!wantShader && shaderActive) {
            try {
                mc.gameRenderer.shutdownEffect();
            } catch (Exception ignored) {}
            shaderActive = false;
        }

        SquadSyncPacket.MemberData me = ClientSquadState.findMember(player.getUUID());
        boolean localDowned = me != null && me.downed();

        ItemStack mainHand = player.getMainHandItem();
        if (!localDowned && mainHand.getItem() instanceof BodycamGunItem gun) {
            aiming = mc.options.keyUse.isDown();

            while (ModKeyBindings.RELOAD.consumeClick()) {
                ModNetwork.CHANNEL.sendToServer(new ReloadPacket());
            }

            boolean leftDown = mc.options.keyAttack.isDown();
            boolean shouldShoot = gun.getStats().fullAuto() ? leftDown : (leftDown && !prevLeftDown);

            if (shouldShoot && localShotCooldown <= 0 && !player.getCooldowns().isOnCooldown(gun)) {
                int ammo = gun.getAmmo(mainHand);
                if (ammo > 0) {
                    BodycamGunItem.GunStats st = gun.getStats();
                    addRecoil(st.recoilPitch(), st.recoilYaw());
                    localShotCooldown = st.cooldownTicks();
                }
                ModNetwork.CHANNEL.sendToServer(new ShootPacket(aiming));
            }
            prevLeftDown = leftDown;
        } else {
            aiming = false;
            prevLeftDown = mc.options.keyAttack.isDown();
        }
    }

    @SubscribeEvent
    public static void onInteractionInput(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.player.getMainHandItem().getItem() instanceof BodycamGunItem) {
            if (event.isAttack() || event.isUseItem()) {
                event.setCanceled(true);
                event.setSwingHand(false);
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || !mc.options.getCameraType().isFirstPerson()) return;

        float pt = (float) event.getPartialTick();
        float time = (player.tickCount + pt) * 0.05f;

        float targetLean = 0f;
        if (ModKeyBindings.LEAN_LEFT.isDown()) targetLean -= 11.5f;
        if (ModKeyBindings.LEAN_RIGHT.isDown()) targetLean += 11.5f;
        leanRoll = Mth.lerp(0.16f, leanRoll, targetLean);

        float strafeRoll = -player.xxa * (bodycamEnabled ? 4.2f : 1.5f);
        currentRoll = Mth.lerp(0.12f, currentRoll, strafeRoll);

        double speed = player.getDeltaMovement().horizontalDistance();
        float aimDamp = aiming ? 0.35f : 1.0f;
        float bobPitch = Mth.sin(time * 2.1f) * 0.38f * aimDamp;
        float bobRoll = Mth.cos(time * 1.4f) * 0.28f * aimDamp;

        if (player.onGround() && speed > 0.02) {
            float mult = player.isSprinting() ? 2.5f : 1.35f;
            walkPhase += (float) speed * 1.45f;
            bobPitch += Mth.sin(walkPhase * 2.0f) * 1.2f * mult * aimDamp;
            bobRoll += Mth.cos(walkPhase) * 1.75f * mult * aimDamp;
        }

        // Tilt camera when downed!
        SquadSyncPacket.MemberData me = ClientSquadState.findMember(player.getUUID());
        float downedRoll = (me != null && me.downed()) ? 24.0f : 0f;

        float hurtRoll = player.hurtTime > 0 ? (float) Math.sin(player.hurtTime * 1.1) * 4.5f : 0f;

        recoilPitch = Mth.lerp(0.16f, recoilPitch, 0f);
        recoilYaw = Mth.lerp(0.16f, recoilYaw, 0f);
        visualKick = Mth.lerp(0.22f, visualKick, 0f);

        event.setPitch(event.getPitch() - recoilPitch + bobPitch);
        event.setYaw(event.getYaw() + recoilYaw);
        event.setRoll(event.getRoll() + currentRoll + leanRoll + bobRoll + hurtRoll + downedRoll);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (!bodycamEnabled) return;
        float target = aiming ? 72.0f : 104.0f;
        currentFov = Mth.lerp(0.18f, currentFov, target);
        event.setFOV(currentFov);
    }

    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        if (held.getItem() instanceof BodycamGunItem || held.getItem() instanceof MedkitItem) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderCrosshair(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getMainHandItem().getItem() instanceof BodycamGunItem) {
                if (bodycamEnabled || aiming) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui) return;

        GuiGraphics gui = event.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        boolean blink = (player.tickCount / 14) % 2 == 0;

        SquadSyncPacket.MemberData me = ClientSquadState.findMember(player.getUUID());
        String myCallsign = me != null ? me.callsign() : "UNIT-01";
        String myDim = player.level().dimension().location().toString();

        // 1. AXON BODY 4 Overlay (Top-Right)
        if (bodycamEnabled) {
            String rec = (blink ? "● " : "  ") + "REC  AXON BODY 4";
            String ts = LocalDateTime.now().format(TIME_FMT) + "  CO-OP";
            String ff = ClientSquadState.isFriendlyFire() ? "FF:ON" : "FF:SAFE";
            String camId = myCallsign + " // " + ff + "   BAT 89%";

            gui.fill(w - 172, 8, w - 8, 44, 0x66000000);
            gui.drawString(mc.font, rec, w - 166, 12, blink ? 0xFF3838 : 0xEFEFEF, true);
            gui.drawString(mc.font, ts, w - 166, 23, 0xDCDCDC, true);
            gui.drawString(mc.font, camId, w - 166, 34, 0xA8B4B8, true);
        }

        // 2. LIVE 4+ PLAYER CO-OP SQUAD FEED (Top-Left)
        List<SquadSyncPacket.MemberData> squad = ClientSquadState.getMembers();
        if (bodycamEnabled && !squad.isEmpty()) {
            int maxShow = Math.min(squad.size(), 8);
            int boxH = 16 + maxShow * 14;
            gui.fill(8, 8, 186, 8 + boxH, 0x66000000);
            gui.drawString(mc.font, "SQUAD LINK (" + squad.size() + " ONLINE)", 14, 12, 0x8CE8FF, true);

            int y = 25;
            for (int i = 0; i < maxShow; i++) {
                SquadSyncPacket.MemberData m = squad.get(i);
                boolean isSelf = m.uuid().equals(player.getUUID());
                String distStr = isSelf ? "YOU"
                        : (m.dimension().equals(myDim)
                        ? ((int) Math.round(Math.sqrt(player.distanceToSqr(m.x(), m.y(), m.z()))) + "m")
                        : "DIM");

                int hpPct = (int) Mth.clamp((m.health() / Math.max(1f, m.maxHealth())) * 100f, 0f, 100f);
                String status = m.downed()
                        ? (blink ? "SOS " + m.downedSeconds() + "s!" : "DOWNED!")
                        : (hpPct + "%");
                int color = m.downed() ? (blink ? 0xFF3333 : 0xFFAA33)
                        : (hpPct <= 35 ? 0xFF7744 : (isSelf ? 0xAAFFAA : 0xE2E2E2));

                String shortName = m.name().length() > 9 ? m.name().substring(0, 9) : m.name();
                String line = m.callsign() + " " + shortName + " " + status + " [" + distStr + "]";
                gui.drawString(mc.font, line, 14, y, color, true);
                y += 14;
            }
        }

        // 3. TACTICAL CO-OP PINGS (Top-Center directional bar)
        List<ClientSquadState.ActivePing> activePings = ClientSquadState.getActivePings();
        int py = 10;
        for (ClientSquadState.ActivePing ap : activePings) {
            if (!ap.data().dimension().equals(myDim)) continue;
            double dx = ap.data().x() - player.getX();
            double dz = ap.data().z() - player.getZ();
            int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));

            double targetAngle = Math.toDegrees(Math.atan2(-dx, dz));
            double rel = Mth.wrapDegrees(targetAngle - player.getYRot());
            String arrow = rel < -25 ? "◄ " : (rel > 25 ? " ►" : "▲ ");

            String txt = arrow + "[" + ap.data().callsign() + "] " + ap.data().label() + " (" + dist + "m)";
            int tw = mc.font.width(txt);
            int cx = w / 2 - tw / 2;
            gui.fill(cx - 5, py - 2, cx + tw + 5, py + 10, ap.data().contact() ? 0x88550000 : 0x88332800);
            gui.drawString(mc.font, txt, cx, py, ap.data().contact() ? 0xFF6666 : 0xFFDD66, true);
            py += 15;
        }

        // 4. DOWNED EMERGENCY OVERLAY
        if (me != null && me.downed()) {
            gui.fill(0, 0, w, h, 0x38AA0000);
            String alert = "ВЫ РАНЕНЫ! ОЖИДАНИЕ РЕАНИМАЦИИ ОТРЯДА (" + me.downedSeconds() + "с)";
            int aw = mc.font.width(alert);
            gui.fill(w / 2 - aw / 2 - 8, h / 2 - 22, w / 2 + aw / 2 + 8, h / 2 - 4, 0xAA000000);
            gui.drawString(mc.font, alert, w / 2 - aw / 2, h / 2 - 17, blink ? 0xFF4444 : 0xFFFFFF, true);
        }

        // 5. WEAPON TELEMETRY (Bottom-Right)
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof BodycamGunItem gun) {
            int ammo = gun.getAmmo(held);
            int max = gun.getStats().magSize();
            String mode = gun.getStats().rpgLauncher() ? "HE-AT"
                    : (gun.getStats().fullAuto() ? "AUTO" : "SEMI");
            boolean reloading = player.getCooldowns().isOnCooldown(gun) && ammo == max;

            gui.fill(w - 144, h - 42, w - 10, h - 10, 0x77000000);
            gui.drawString(mc.font, held.getHoverName(), w - 138, h - 38, 0xEEEEEE, true);
            String ammoLine = reloading ? "RELOADING..." : (ammo + " / " + max + "  [" + mode + "]");
            int color = ammo == 0 ? 0xFF4444 : (reloading ? 0xFFCC44 : 0x99FF99);
            gui.drawString(mc.font, ammoLine, w - 138, h - 24, color, true);
        }
    }
}
