package com.bodycam.mod.client;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.client.ragdoll.RagdollPhysicsManager;
import com.bodycam.mod.item.AttachmentHelper;
import com.bodycam.mod.item.BodycamGunItem;
import com.bodycam.mod.item.MedkitItem;
import com.bodycam.mod.item.TacticalGrenadeItem;
import com.bodycam.mod.item.TacticalKnifeItem;
import com.bodycam.mod.item.TesterDeployerItem;
import com.bodycam.mod.network.FlashlightPacket;
import com.bodycam.mod.network.GrenadeActionPacket;
import com.bodycam.mod.network.InspectPacket;
import com.bodycam.mod.network.ToggleAttachmentPacket;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import com.bodycam.mod.network.KnifeAttackPacket;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.PingPacket;
import com.bodycam.mod.network.ReloadPacket;
import com.bodycam.mod.network.ShootPacket;
import com.bodycam.mod.network.SquadSyncPacket;
import com.bodycam.mod.wounds.BodyZone;
import com.bodycam.mod.wounds.WoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, value = Dist.CLIENT)
public class BodycamCameraHandler {

    private static final ResourceLocation BODYCAM_SHADER =
            new ResourceLocation(BodycamMod.MOD_ID, "shaders/post/bodycam.json");
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DustParticleOptions RED_LASER_DOT =
            new DustParticleOptions(new Vector3f(1.0f, 0.08f, 0.08f), 0.55f);

    private static boolean bodycamEnabled = true;
    private static int tacticalLightMode = 1;
    private static int shaderRetryCooldown = 0;
    private static boolean aiming = false;
    private static boolean prevLeftDown = false;
    private static boolean prevRightDown = false;
    private static int inspectHudTicks = 0;
    private static boolean cookingGrenade = false;
    private static int cookFuseRemaining = 0;
    private static int cookFuseMax = 60;
    private static boolean customizeMenuOpen = false;
    private static final boolean[] prevNumKey = new boolean[4];

    private static float currentRoll = 0f;
    private static float leanRoll = 0f;
    private static float recoilPitch = 0f;
    private static float recoilYaw = 0f;
    private static float visualKick = 0f;
    private static float walkPhase = 0f;
    private static float currentFov = 104f;
    private static int localShotCooldown = 0;

    public static boolean isCustomizeMenuOpen() {
        return customizeMenuOpen;
    }

    public static boolean isAiming() {
        return aiming;
    }

    public static float getVisualKick() {
        return visualKick;
    }

    public static void addRecoil(float pitch, float yaw) {
        float mult = aiming ? 0.55f : 1.0f;
        recoilPitch += pitch * mult;
        recoilYaw += (float) ((Math.random() - 0.5) * 2.0 * yaw * mult);
        visualKick = Math.min(visualKick + 1.0f, 1.9f);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ClientEffectsHandler.tick();
        ClientWoundManager.tick();
        RagdollPhysicsManager.tick();

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            aiming = false;
            return;
        }

        if (localShotCooldown > 0) localShotCooldown--;
        if (inspectHudTicks > 0) inspectHudTicks--;
        if (shaderRetryCooldown > 0) shaderRetryCooldown--;

        if (mc.screen == null) {
            while (ModKeyBindings.TOGGLE_BODYCAM.consumeClick()) {
                bodycamEnabled = !bodycamEnabled;
            }
            while (ModKeyBindings.TACTICAL_PING.consumeClick()) {
                ModNetwork.CHANNEL.sendToServer(new PingPacket());
            }
            while (ModKeyBindings.TACTICAL_LIGHT.consumeClick()) {
                tacticalLightMode = (tacticalLightMode + 1) % 3;
                ModNetwork.CHANNEL.sendToServer(new FlashlightPacket(tacticalLightMode == 2));
            }
            while (ModKeyBindings.CUSTOMIZE_WEAPON.consumeClick()) {
                if (player.getMainHandItem().getItem() instanceof BodycamGunItem) {
                    customizeMenuOpen = !customizeMenuOpen;
                } else {
                    customizeMenuOpen = false;
                }
            }
            if (!(player.getMainHandItem().getItem() instanceof BodycamGunItem)) {
                customizeMenuOpen = false;
            }
            // While Tactical Attachment Menu (K) is open, keys 1/2/3/4 attach/detach slots with 3D animation!
            if (customizeMenuOpen) {
                long win = mc.getWindow().getWindow();
                int[] glfwKeys = {GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_2, GLFW.GLFW_KEY_3, GLFW.GLFW_KEY_4};
                for (int s = 0; s < 4; s++) {
                    boolean down = InputConstants.isKeyDown(win, glfwKeys[s]);
                    if (down && !prevNumKey[s]) {
                        ModNetwork.CHANNEL.sendToServer(new ToggleAttachmentPacket(s));
                    }
                    prevNumKey[s] = down;
                }
            } else {
                for (int s = 0; s < 4; s++) prevNumKey[s] = false;
            }

            while (ModKeyBindings.INSPECT_WEAPON.consumeClick()) {
                ItemStack heldInspect = player.getMainHandItem();
                if (heldInspect.getItem() instanceof BodycamGunItem
                        || heldInspect.getItem() instanceof TacticalKnifeItem
                        || heldInspect.getItem() instanceof TacticalGrenadeItem
                        || heldInspect.getItem() instanceof MedkitItem) {
                    ModNetwork.CHANNEL.sendToServer(new InspectPacket());
                    inspectHudTicks = 68; // 3.4s tactical inspection telemetry card
                }
            }
        }

        boolean wantShader = bodycamEnabled && mc.options.getCameraType().isFirstPerson();
        boolean effectRunning = mc.gameRenderer.currentEffect() != null;
        if (wantShader && !effectRunning && shaderRetryCooldown == 0) {
            try {
                mc.gameRenderer.loadEffect(BODYCAM_SHADER);
            } catch (Exception ignored) {}
            shaderRetryCooldown = 40;
        } else if (!wantShader && effectRunning) {
            try {
                mc.gameRenderer.shutdownEffect();
            } catch (Exception ignored) {}
        }

        SquadSyncPacket.MemberData me = ClientSquadState.findMember(player.getUUID());
        boolean localDowned = me != null && me.downed();

        ItemStack mainHand = player.getMainHandItem();
        if (!(mainHand.getItem() instanceof TacticalGrenadeItem)) {
            cookingGrenade = false;
        }
        if (mc.screen == null && !localDowned && mainHand.getItem() instanceof BodycamGunItem gun) {
            aiming = mc.options.keyUse.isDown();

            if (tacticalLightMode >= 1 && !gun.getStats().rpgLauncher()) {
                Vec3 eye = player.getEyePosition();
                Vec3 look = player.getLookAngle();
                HitResult hit = mc.level.clip(new ClipContext(
                        eye, eye.add(look.scale(52.0)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() != HitResult.Type.MISS) {
                    Vec3 dot = hit.getLocation().subtract(look.scale(0.08));
                    mc.level.addParticle(RED_LASER_DOT, dot.x, dot.y, dot.z, 0, 0, 0);
                }
            }

            while (ModKeyBindings.RELOAD.consumeClick()) {
                ModNetwork.CHANNEL.sendToServer(new ReloadPacket());
            }

            boolean leftDown = mc.options.keyAttack.isDown();
            boolean shouldShoot = gun.getStats().fullAuto() ? leftDown : (leftDown && !prevLeftDown);

            if (shouldShoot && localShotCooldown <= 0 && !player.getCooldowns().isOnCooldown(gun)) {
                int ammo = gun.getAmmo(mainHand);
                if (ammo > 0) {
                    customizeMenuOpen = false;
                    BodycamGunItem.GunStats st = gun.getStats();
                    float recM = AttachmentHelper.getRecoilMultiplier(mainHand, gun.getModelName());
                    addRecoil(st.recoilPitch() * recM, st.recoilYaw() * recM);
                    localShotCooldown = st.cooldownTicks();
                    // Shootable 3D Ragdolls!
                    Vec3 rStart = player.getEyePosition();
                    Vec3 rEnd = rStart.add(player.getLookAngle().scale(65.0));
                    RagdollPhysicsManager.applyShotImpulse(rStart, rEnd, st.effectIntensity());
                }
                ModNetwork.CHANNEL.sendToServer(new ShootPacket(aiming));
            }
            prevLeftDown = leftDown;
        } else if (mc.screen == null && !localDowned && mainHand.getItem() instanceof TacticalGrenadeItem gren) {
            aiming = false;
            boolean leftDown = mc.options.keyAttack.isDown();
            boolean rightDown = mc.options.keyUse.isDown();

            if (cookingGrenade) {
                cookFuseRemaining--;
                if (cookFuseRemaining <= 0) {
                    cookingGrenade = false;
                    ModNetwork.CHANNEL.sendToServer(new GrenadeActionPacket(GrenadeActionPacket.ACTION_OVERCOOK, 1));
                } else if (!rightDown) {
                    cookingGrenade = false;
                    ModNetwork.CHANNEL.sendToServer(new GrenadeActionPacket(GrenadeActionPacket.ACTION_THROW, cookFuseRemaining));
                }
            } else if (!player.getCooldowns().isOnCooldown(gren)) {
                if (rightDown && !prevRightDown) {
                    cookingGrenade = true;
                    cookFuseMax = gren.getDefaultFuseTicks();
                    cookFuseRemaining = cookFuseMax;
                    ModNetwork.CHANNEL.sendToServer(new GrenadeActionPacket(GrenadeActionPacket.ACTION_PULL_PIN, cookFuseRemaining));
                } else if (leftDown && !prevLeftDown) {
                    ModNetwork.CHANNEL.sendToServer(new GrenadeActionPacket(GrenadeActionPacket.ACTION_THROW, gren.getDefaultFuseTicks()));
                }
            }
            prevLeftDown = leftDown;
            prevRightDown = rightDown;
        } else if (mc.screen == null && !localDowned && mainHand.getItem() instanceof TacticalKnifeItem knife) {
            aiming = false;
            boolean leftDown = mc.options.keyAttack.isDown();
            boolean rightDown = mc.options.keyUse.isDown();
            if (leftDown && !prevLeftDown && !player.getCooldowns().isOnCooldown(knife)) {
                inspectHudTicks = 0;
                ModNetwork.CHANNEL.sendToServer(new KnifeAttackPacket(false));
            } else if (rightDown && !prevRightDown && !player.getCooldowns().isOnCooldown(knife)) {
                inspectHudTicks = 0;
                ModNetwork.CHANNEL.sendToServer(new KnifeAttackPacket(true));
            }
            prevLeftDown = leftDown;
            prevRightDown = rightDown;
        } else {
            aiming = false;
            prevLeftDown = mc.options.keyAttack.isDown();
            prevRightDown = mc.options.keyUse.isDown();
        }
    }

    @SubscribeEvent
    public static void onInteractionInput(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.player.getMainHandItem().getItem() instanceof BodycamGunItem || mc.player.getMainHandItem().getItem() instanceof TacticalKnifeItem || mc.player.getMainHandItem().getItem() instanceof TacticalGrenadeItem) {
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
        if (ModKeyBindings.LEAN_LEFT.isDown()) targetLean -= 12.0f;
        if (ModKeyBindings.LEAN_RIGHT.isDown()) targetLean += 12.0f;
        leanRoll = Mth.lerp(0.16f, leanRoll, targetLean);

        float strafeRoll = -player.xxa * (bodycamEnabled ? 4.4f : 1.5f);
        currentRoll = Mth.lerp(0.12f, currentRoll, strafeRoll);

        double speed = player.getDeltaMovement().horizontalDistance();
        float aimDamp = aiming ? 0.32f : 1.0f;
        float bobPitch = Mth.sin(time * 2.1f) * 0.40f * aimDamp;
        float bobRoll = Mth.cos(time * 1.4f) * 0.30f * aimDamp;

        if (player.onGround() && speed > 0.02) {
            float mult = player.isSprinting() ? 2.6f : 1.35f;
            if (ClientWoundManager.isLocalLegLimp()) mult *= 1.85f; // Heavy limping camera tilt on leg fracture!
            walkPhase += (float) speed * 1.45f;
            bobPitch += Mth.sin(walkPhase * 2.0f) * 1.25f * mult * aimDamp;
            bobRoll += Mth.cos(walkPhase) * 1.80f * mult * aimDamp;
        }

        float shake = ClientEffectsHandler.getShockwaveShake();
        float shakePitch = shake > 0.01f ? (float) ((Math.random() - 0.5) * 2.0 * shake) : 0f;
        float shakeYaw = shake > 0.01f ? (float) ((Math.random() - 0.5) * 2.0 * shake) : 0f;
        float shakeRoll = shake > 0.01f ? (float) ((Math.random() - 0.5) * 2.4 * shake) : 0f;

        SquadSyncPacket.MemberData me = ClientSquadState.findMember(player.getUUID());
        float downedRoll = (me != null && me.downed()) ? 24.0f : 0f;
        float hurtRoll = player.hurtTime > 0 ? (float) Math.sin(player.hurtTime * 1.1) * 5.0f : 0f;

        recoilPitch = Mth.lerp(0.16f, recoilPitch, 0f);
        recoilYaw = Mth.lerp(0.16f, recoilYaw, 0f);
        visualKick = Mth.lerp(0.22f, visualKick, 0f);

        event.setPitch(event.getPitch() - recoilPitch + bobPitch + shakePitch);
        event.setYaw(event.getYaw() + recoilYaw + shakeYaw);
        event.setRoll(event.getRoll() + currentRoll + leanRoll + bobRoll + hurtRoll + downedRoll + shakeRoll);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (!bodycamEnabled) return;
        float adsFov = 70.0f;
        Minecraft mcFov = Minecraft.getInstance();
        if (mcFov.player != null && mcFov.player.getMainHandItem().getItem() instanceof BodycamGunItem g) {
            adsFov = AttachmentHelper.getAdsFov(mcFov.player.getMainHandItem(), g.getModelName());
        }
        float target = aiming ? adsFov : 104.0f;
        currentFov = Mth.lerp(0.18f, currentFov, target);
        event.setFOV(currentFov);
    }

    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        if (held.getItem() instanceof BodycamGunItem || held.getItem() instanceof MedkitItem || held.getItem() instanceof TacticalKnifeItem || held.getItem() instanceof TacticalGrenadeItem || held.getItem() instanceof TesterDeployerItem) {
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

        // 0. BODYCAM LENS FRAME & COMBAT EFFECTS
        if (bodycamEnabled) {
            gui.fillGradient(0, 0, w, 24, 0x55000000, 0x00000000);
            gui.fillGradient(0, h - 24, w, h, 0x00000000, 0x55000000);
            int cCol = 0x55FFFFFF;
            gui.fill(6, 6, 18, 7, cCol);
            gui.fill(6, 6, 7, 18, cCol);
            gui.fill(w - 18, 6, w - 6, 7, cCol);
            gui.fill(w - 7, 6, w - 6, 18, cCol);
            gui.fill(6, h - 7, 18, h - 6, cCol);
            gui.fill(6, h - 18, 7, h - 6, cCol);
            gui.fill(w - 18, h - 7, w - 6, h - 6, cCol);
            gui.fill(w - 7, h - 18, w - 6, h - 6, cCol);
        }

        float mFlash = ClientEffectsHandler.getMuzzleFlashAlpha();
        if (mFlash > 0.01f) {
            int a = (int) (mFlash * 110f) << 24;
            gui.fill(0, 0, w, h, a | 0xFFCC66);
        }

        float eFlash = ClientEffectsHandler.getExplosionFlashAlpha();
        if (eFlash > 0.01f) {
            int a = (int) (eFlash * 185f) << 24;
            gui.fill(0, 0, w, h, a | 0xFFF2D6);
        }

        float fb = ClientEffectsHandler.getFlashbangAlpha();
        if (fb > 0.01f) {
            int fa = Math.min(255, (int) (fb * 255f)) << 24;
            gui.fill(0, 0, w, h, fa | 0xFFFFFF);
        }

        // Low-HP / Hurt / Arterial Pulsing Blood Vignette!
        float hpRatio = player.getHealth() / Math.max(1f, player.getMaxHealth());
        boolean arterial = ClientWoundManager.isLocalArterialBleeding();
        if (hpRatio < 0.45f || player.hurtTime > 0 || arterial) {
            float pulse = (float) (0.5 + 0.5 * Math.sin(player.tickCount * (arterial ? 0.52 : 0.25)));
            float blood = (player.hurtTime > 0 ? 0.35f : 0f)
                    + (arterial ? (0.28f + 0.25f * pulse) : 0f)
                    + Math.max(0f, (0.45f - hpRatio) * (0.6f + 0.3f * pulse));
            int ba = Math.min(150, (int) (blood * 200f)) << 24;
            gui.fillGradient(0, 0, w, 40, ba | 0xA80000, 0x00A80000);
            gui.fillGradient(0, h - 40, w, h, 0x00A80000, ba | 0xA80000);
        }

        // Tactical Hitmarker
        int hm = ClientEffectsHandler.getHitmarkerTicks();
        if (hm > 0) {
            int cx = w / 2;
            int cy = h / 2;
            int hmColor = ClientEffectsHandler.isHitmarkerKill() ? 0xFFFF2A2A
                    : (ClientEffectsHandler.isHitmarkerHeadshot() ? 0xFFFF8800 : 0xFFFFFFFF);
            int span = ClientEffectsHandler.isHitmarkerKill() ? 8 : 6;
            for (int d = 3; d <= span; d++) {
                gui.fill(cx - d, cy - d, cx - d + 1, cy - d + 1, hmColor);
                gui.fill(cx + d, cy - d, cx + d + 1, cy - d + 1, hmColor);
                gui.fill(cx - d, cy + d, cx - d + 1, cy + d + 1, hmColor);
                gui.fill(cx + d, cy + d, cx + d + 1, cy + d + 1, hmColor);
            }
        }

        SquadSyncPacket.MemberData me = ClientSquadState.findMember(player.getUUID());
        String myCallsign = me != null ? me.callsign() : "UNIT-01";
        String myDim = player.level().dimension().location().toString();

        // 1. AXON BODY 4 Overlay (Top-Right)
        if (bodycamEnabled) {
            String rec = (blink ? "● " : "  ") + "REC  AXON BODY 4";
            String ts = LocalDateTime.now().format(TIME_FMT) + "  CO-OP";
            String ff = ClientSquadState.isFriendlyFire() ? "FF:ON" : "FF:SAFE";
            String lightTag = tacticalLightMode == 2 ? "IR+LT" : (tacticalLightMode == 1 ? "LASER" : "DARK");
            String camId = myCallsign + " // " + ff + " // " + lightTag;

            gui.fill(w - 178, 8, w - 8, 44, 0x6E000000);
            gui.drawString(mc.font, rec, w - 172, 12, blink ? 0xFF3838 : 0xEFEFEF, true);
            gui.drawString(mc.font, ts, w - 172, 23, 0xDCDCDC, true);
            gui.drawString(mc.font, camId, w - 172, 34, 0xA8C0C8, true);
        }

                // 2B. ACTIVE MISSION OBJECTIVE HUD TRACKER (Top-Center)
        if (ClientMissionState.isActive()) {
            String mTitle = ClientMissionState.getTitle();
            String mWave = "ВОЛНА " + ClientMissionState.getStage() + "/" + ClientMissionState.getMaxStages()
                    + "   |   ВРАГОВ ОСТАЛОСЬ: " + ClientMissionState.getEnemiesRemaining();
            String mObj = ClientMissionState.getObjective();

            int mw = Math.max(210, Math.max(mc.font.width(mTitle), Math.max(mc.font.width(mWave), mc.font.width(mObj))) + 18);
            int mx = (w - mw) / 2;
            int my = 8;
            gui.fill(mx, my, mx + mw, my + 39, 0x7A000000);
            gui.fill(mx, my, mx + mw, my + 2, 0xDD38C8FF);
            gui.drawCenteredString(mc.font, mTitle, w / 2, my + 5, 0x66E0FF);
            gui.drawCenteredString(mc.font, mWave, w / 2, my + 16, 0xFFCC44);
            gui.drawCenteredString(mc.font, mObj, w / 2, my + 27, 0xEFEFEF);
        }

        // 2. LIVE 4+ PLAYER CO-OP SQUAD FEED (Top-Left)
        List<SquadSyncPacket.MemberData> squad = ClientSquadState.getMembers();
        if (bodycamEnabled && !squad.isEmpty()) {
            int maxShow = Math.min(squad.size(), 8);
            int boxH = 16 + maxShow * 14;
            gui.fill(8, 8, 188, 8 + boxH, 0x6E000000);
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

        // 3. PLAYER MEDICAL BODY SILHOUETTE & ACTIVE WOUNDS HUD (Bottom-Left!)
        List<WoundInstance> myWounds = ClientWoundManager.getWounds(player.getId());
        if (bodycamEnabled && !myWounds.isEmpty()) {
            renderPlayerMedicalHud(mc, gui, myWounds, h, blink);
        }

        // 4. TACTICAL KILL FEED (Top-Right below AXON)
        List<ClientEffectsHandler.KillFeedEntry> feed = ClientEffectsHandler.getKillFeed();
        int ky = 50;
        for (ClientEffectsHandler.KillFeedEntry entry : feed) {
            int kw = mc.font.width(entry.text());
            gui.fill(w - kw - 18, ky - 2, w - 8, ky + 10, 0x77000000);
            gui.drawString(mc.font, entry.text(), w - kw - 13, ky, entry.headshot() ? 0xFF9944 : 0xE8E8E8, true);
            ky += 14;
        }

        // 5. TACTICAL CO-OP PINGS (Top-Center)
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

        // 6. DOWNED EMERGENCY OVERLAY
        if (me != null && me.downed()) {
            gui.fill(0, 0, w, h, 0x38AA0000);
            String alert = "ВЫ РАНЕНЫ! ОЖИДАНИЕ РЕАНИМАЦИИ ОТРЯДА (" + me.downedSeconds() + "с)";
            int aw = mc.font.width(alert);
            gui.fill(w / 2 - aw / 2 - 8, h / 2 - 22, w / 2 + aw / 2 + 8, h / 2 - 4, 0xAA000000);
            gui.drawString(mc.font, alert, w / 2 - aw / 2, h / 2 - 17, blink ? 0xFF4444 : 0xFFFFFF, true);
        }

        // 7. WEAPON TELEMETRY (Bottom-Right)
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof BodycamGunItem gun) {
            int ammo = gun.getAmmo(held);
            int max = gun.getStats().magSize();
            String mode = gun.getStats().rpgLauncher() ? "HE-AT"
                    : (gun.getStats().fullAuto() ? "AUTO" : "SEMI");
            boolean reloading = player.getCooldowns().isOnCooldown(gun) && ammo == max;

            gui.fill(w - 156, h - 46, w - 10, h - 10, 0x7A000000);
            gui.drawString(mc.font, held.getHoverName(), w - 150, h - 42, 0xEEEEEE, true);
            String ammoLine = reloading ? "RELOADING..." : (ammo + " / " + max + "  [" + mode + "]");
            int color = ammo == 0 ? 0xFF4444 : (reloading ? 0xFFCC44 : 0x99FF99);
            gui.drawString(mc.font, ammoLine, w - 150, h - 29, color, true);
            gui.drawString(mc.font, "R:Reload K:Обвесы H:Осмотр", w - 154, h - 18, 0x8899A6, true);

            // Live Crysis/Bodycam-style 3D Attachment Customization Overlay (Toggle with K!)
            if (customizeMenuOpen) {
                String gm = gun.getModelName();
                boolean isPistol = gm.equals("glock19") || gm.equals("m1911") || gm.equals("deagle");
                int cw = 236;
                int ch = 92;
                int cx = w / 2 - cw / 2;
                int cy = h / 2 + 22;
                gui.fill(cx, cy, cx + cw, cy + ch, 0xB8080D12);
                gui.fill(cx, cy, cx + cw, cy + 2, 0xFF44CCEE);
                gui.drawString(mc.font, "§b[ОБВЕСЫ ОРУЖИЯ — КЛАВИШИ 1-4 | K: ЗАКРЫТЬ]", cx + 8, cy + 6, 0xFFFFFF, true);

                String[] prefixes = {"[1] Прицел: ", "[2] Дуло:   ", "[3] Рукоять:", "[4] Планка: "};
                for (int s = 0; s < 4; s++) {
                    int maxS = AttachmentHelper.getMaxForSlot(gm, s);
                    int curV = AttachmentHelper.getSlot(held, gm, s);
                    String valTxt = maxS == 0 ? "§8Недоступно" : AttachmentHelper.getSlotLabelRu(s, curV, isPistol);
                    int col = maxS == 0 ? 0x666666 : (curV == 0 ? 0xBBBBBB : 0x77FF99);
                    gui.drawString(mc.font, prefixes[s] + " " + valTxt, cx + 10, cy + 22 + s * 14, col, true);
                }
                int recPct = Math.round((1.0f - AttachmentHelper.getRecoilMultiplier(held, gm)) * 100f);
                gui.drawString(mc.font, "§7Контроль отдачи: §a-" + recPct + "%  §7|  Зум ADS: §b"
                        + Math.round(AttachmentHelper.getAdsFov(held, gm)) + "°", cx + 10, cy + 79, 0xCCCCCC, true);
            }

            // Live Weapon Inspection Telemetry Card (when pressing H!)
            if (inspectHudTicks > 0) {
                int bx = w - 210;
                int by = h - 102;
                gui.fill(bx, by, w - 10, by + 50, 0x8A0A1014);
                gui.drawString(mc.font, "§b[INSPECT] §f" + held.getHoverName().getString(), bx + 6, by + 5, 0xFFFFFF, true);
                String spec1 = "DMG: " + String.format("%.1f", gun.getStats().damage())
                        + (gun.getStats().pellets() > 1 ? (" x" + gun.getStats().pellets()) : "")
                        + "  |  MAG: " + ammo + "/" + max;
                String spec2 = "MODE: " + mode + (gun.getStats().suppressed() ? "  [SUPPRESSED]" : "  [TACTICAL]");
                gui.drawString(mc.font, spec1, bx + 6, by + 18, 0xDCE8EE, true);
                gui.drawString(mc.font, spec2, bx + 6, by + 30, 0x99DDAA, true);
                gui.drawString(mc.font, "MAG-CHECK & CHAMBER VERIFIED", bx + 6, by + 40, 0x77B8D4, true);
            }
        } else if (held.getItem() instanceof TacticalKnifeItem) {
            gui.fill(w - 168, h - 44, w - 10, h - 10, 0x7A000000);
            gui.drawString(mc.font, held.getHoverName(), w - 162, h - 40, 0xEEEEEE, true);
            gui.drawString(mc.font, "ЛКМ: Удар | ПКМ: Колющий", w - 162, h - 28, 0x99EEAA, true);
            gui.drawString(mc.font, "H: Осмотр клинка | Удар в спину/горло x2", w - 162, h - 18, 0x8899A6, true);
        } else if (held.getItem() instanceof TacticalGrenadeItem) {
            gui.fill(w - 178, h - 46, w - 10, h - 10, 0x7A000000);
            gui.drawString(mc.font, held.getHoverName().getString() + " x" + held.getCount(), w - 172, h - 42, 0xEEEEEE, true);
            gui.drawString(mc.font, "ЛКМ: Бросить | ПКМ (держ.): Чека", w - 172, h - 30, 0x99EEAA, true);
            gui.drawString(mc.font, "H: Осмотр | Взрыв отрывает конечности!", w - 172, h - 19, 0x8899A6, true);

            if (cookingGrenade && cookFuseMax > 0) {
                float pct = Mth.clamp(cookFuseRemaining / (float) cookFuseMax, 0f, 1f);
                int bw = 110;
                int bx = w / 2 - bw / 2;
                int by = h / 2 + 24;
                gui.fill(bx - 2, by - 12, bx + bw + 2, by + 8, 0x99000000);
                String fuseTxt = String.format("ЧЕКА СНЯТА: %.1fs", cookFuseRemaining / 20.0f);
                gui.drawString(mc.font, fuseTxt, bx + 8, by - 10, pct < 0.35f ? 0xFF3333 : 0xFFCC44, true);
                gui.fill(bx, by, bx + (int) (bw * pct), by + 5, pct < 0.35f ? 0xFFFF2222 : 0xFFEEAA22);
            }
        }
    }

    private static void renderPlayerMedicalHud(Minecraft mc, GuiGraphics gui, List<WoundInstance> wounds, int h, boolean blink) {
        Map<BodyZone, Integer> zoneSev = new EnumMap<>(BodyZone.class);
        Map<BodyZone, Boolean> zoneArt = new EnumMap<>(BodyZone.class);
        Map<BodyZone, Boolean> zoneBone = new EnumMap<>(BodyZone.class);
        for (WoundInstance wi : wounds) {
            BodyZone z = wi.type().zone;
            zoneSev.put(z, Math.max(zoneSev.getOrDefault(z, 0), wi.type().severity));
            if (wi.type().arterialJet) zoneArt.put(z, true);
            if (wi.type().exposesBones) zoneBone.put(z, true);
        }

        int bx = 10;
        int by = h - 78;
        gui.fill(bx, by, bx + 44, by + 68, 0x7A000000);

        // Tactical Body Silhouette (8 anatomical zones!)
        drawZoneBox(gui, bx + 17, by + 4, 10, 10, zoneColor(BodyZone.HEAD, zoneSev, zoneArt, zoneBone, blink));
        drawZoneBox(gui, bx + 19, by + 15, 6, 4, zoneColor(BodyZone.THROAT, zoneSev, zoneArt, zoneBone, blink));
        drawZoneBox(gui, bx + 15, by + 20, 14, 12, zoneColor(BodyZone.CHEST, zoneSev, zoneArt, zoneBone, blink));
        drawZoneBox(gui, bx + 16, by + 33, 12, 9, zoneColor(BodyZone.ABDOMEN, zoneSev, zoneArt, zoneBone, blink));
        drawZoneBox(gui, bx + 7,  by + 20, 7, 20, zoneColor(BodyZone.RIGHT_ARM, zoneSev, zoneArt, zoneBone, blink));
        drawZoneBox(gui, bx + 30, by + 20, 7, 20, zoneColor(BodyZone.LEFT_ARM, zoneSev, zoneArt, zoneBone, blink));
        drawZoneBox(gui, bx + 15, by + 43, 6, 21, zoneColor(BodyZone.RIGHT_LEG, zoneSev, zoneArt, zoneBone, blink));
        drawZoneBox(gui, bx + 23, by + 43, 6, 21, zoneColor(BodyZone.LEFT_LEG, zoneSev, zoneArt, zoneBone, blink));

        // Active wounds list next to silhouette (up to 4 most recent)
        int show = Math.min(wounds.size(), 4);
        int lx = bx + 48;
        int ly = h - 18 - show * 11;
        gui.drawString(mc.font, "§cТРАВМЫ (" + wounds.size() + ") — используйте IFAK/Аптечку:", lx, ly - 11, 0xFFBBBB, true);
        for (int i = 0; i < show; i++) {
            WoundInstance wi = wounds.get(wounds.size() - 1 - i);
            String shortDesc = wi.type().displayNameRu;
            if (shortDesc.length() > 38) shortDesc = shortDesc.substring(0, 38) + "..";
            int col = wi.type().arterialJet ? (blink ? 0xFFFF2222 : 0xFFFF7744)
                    : (wi.type().exposesBones ? 0xFFFFFFFF : 0xFFFFCC66);
            gui.drawString(mc.font, "• " + shortDesc, lx, ly + i * 11, col, true);
        }
    }

    private static void drawZoneBox(GuiGraphics gui, int x, int y, int w, int h, int color) {
        gui.fill(x, y, x + w, y + h, color);
    }

    private static int zoneColor(BodyZone z, Map<BodyZone, Integer> sev, Map<BodyZone, Boolean> art,
                                 Map<BodyZone, Boolean> bone, boolean blink) {
        if (art.getOrDefault(z, false)) return blink ? 0xFFFF1818 : 0xFF990000;
        if (bone.getOrDefault(z, false)) return blink ? 0xFFF2F2F2 : 0xFFCC2222;
        int s = sev.getOrDefault(z, 0);
        return switch (s) {
            case 0 -> 0xAA3CB854;
            case 1 -> 0xDDE5C638;
            case 2 -> 0xEEED8A24;
            case 3 -> 0xF0DF3828;
            default -> 0xFFAA1218;
        };
    }
}
