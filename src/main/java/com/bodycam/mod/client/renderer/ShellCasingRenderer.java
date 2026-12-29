package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Simulates and renders genuine 3D rotating brass bullet casings & 3D 12ga shotgun shells
 * bouncing off blocks with realistic physics and floor clink audio!
 */
@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, value = Dist.CLIENT)
public class ShellCasingRenderer {

    private static final ResourceLocation BRASS_TEX = new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/casing_brass.png");
    private static final ResourceLocation SHELL_TEX = new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/casing_shell.png");

    private static final class Casing {
        double x, y, z;
        double vx, vy, vz;
        float rx, ry, rz;
        float vrX, vrY, vrZ;
        boolean shotgunShell;
        boolean clinked;
        int age;
    }

    private static final List<Casing> CASINGS = new ArrayList<>();

    public static void spawnCasing(Vec3 pos, Vec3 vel, boolean shotgunShell) {
        synchronized (CASINGS) {
            if (CASINGS.size() > 90) CASINGS.remove(0);
            Casing c = new Casing();
            c.x = pos.x; c.y = pos.y; c.z = pos.z;
            c.vx = vel.x; c.vy = vel.y; c.vz = vel.z;
            c.rx = (float) (Math.random() * 360.0);
            c.ry = (float) (Math.random() * 360.0);
            c.rz = (float) (Math.random() * 360.0);
            c.vrX = (float) ((Math.random() - 0.5) * 48.0);
            c.vrY = (float) ((Math.random() - 0.5) * 48.0);
            c.vrZ = (float) ((Math.random() - 0.5) * 48.0);
            c.shotgunShell = shotgunShell;
            CASINGS.add(c);
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            synchronized (CASINGS) { CASINGS.clear(); }
            return;
        }

        synchronized (CASINGS) {
            Iterator<Casing> it = CASINGS.iterator();
            while (it.hasNext()) {
                Casing c = it.next();
                c.age++;
                if (c.age > 240) { // stay on ground for 12 seconds
                    it.remove();
                    continue;
                }
                c.vy -= 0.036; // gravity
                double nx = c.x + c.vx;
                double ny = c.y + c.vy;
                double nz = c.z + c.vz;

                BlockPos below = BlockPos.containing(nx, ny - 0.03, nz);
                if (!level.getBlockState(below).isAir()) {
                    if (!c.clinked && Math.abs(c.vy) > 0.06) {
                        c.clinked = true;
                        level.playLocalSound(nx, ny, nz, SoundEvents.CHAIN_STEP, SoundSource.PLAYERS,
                                0.24f, c.shotgunShell ? 1.25f : 1.95f, false);
                    }
                    c.vy = -c.vy * 0.34;
                    if (Math.abs(c.vy) < 0.02) c.vy = 0;
                    c.vx *= 0.62;
                    c.vz *= 0.62;
                    c.vrX *= 0.55f;
                    c.vrY *= 0.55f;
                    c.vrZ *= 0.55f;
                } else {
                    c.y = ny;
                }
                c.x = nx;
                c.z = nz;
                c.rx += c.vrX;
                c.ry += c.vrY;
                c.rz += c.vrZ;
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        List<Casing> snap;
        synchronized (CASINGS) {
            if (CASINGS.isEmpty()) return;
            snap = new ArrayList<>(CASINGS);
        }

        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        for (Casing c : snap) {
            RenderType rt = RenderType.entityCutoutNoCull(c.shotgunShell ? SHELL_TEX : BRASS_TEX);
            VertexConsumer vc = buffers.getBuffer(rt);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(c.x, c.y, c.z));

            float hw = c.shotgunShell ? 0.022f : 0.012f;
            float hh = c.shotgunShell ? 0.046f : 0.032f;

            ps.pushPose();
            ps.translate(c.x, c.y, c.z);
            ps.mulPose(Axis.XP.rotationDegrees(c.rx));
            ps.mulPose(Axis.YP.rotationDegrees(c.ry));
            ps.mulPose(Axis.ZP.rotationDegrees(c.rz));

            drawBox3D(ps, vc, hw, hh, hw, light);
            ps.popPose();
        }

        ps.popPose();
        buffers.endBatch();
    }

    public static void drawBox3D(PoseStack ps, VertexConsumer vc, float hx, float hy, float hz, int light) {
        PoseStack.Pose last = ps.last();
        Matrix4f m = last.pose();
        Matrix3f n = last.normal();

        // Front (+Z)
        quad(vc, m, n, -hx, -hy, hz,  hx, -hy, hz,  hx, hy, hz, -hx, hy, hz, 0, 0, 1, light);
        // Back (-Z)
        quad(vc, m, n,  hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz,  hx, hy, -hz, 0, 0, -1, light);
        // Left (-X)
        quad(vc, m, n, -hx, -hy, -hz, -hx, -hy,  hz, -hx, hy,  hz, -hx, hy, -hz, -1, 0, 0, light);
        // Right (+X)
        quad(vc, m, n,  hx, -hy,  hz,  hx, -hy, -hz,  hx, hy, -hz,  hx, hy,  hz, 1, 0, 0, light);
        // Top (+Y)
        quad(vc, m, n, -hx,  hy,  hz,  hx,  hy,  hz,  hx, hy, -hz, -hx, hy, -hz, 0, 1, 0, light);
        // Bottom (-Y)
        quad(vc, m, n, -hx, -hy, -hz,  hx, -hy, -hz,  hx, -hy,  hz, -hx, -hy,  hz, 0, -1, 0, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float x4, float y4, float z4,
                             float nx, float ny, float nz, int light) {
        vc.vertex(m, x1, y1, z1).color(255, 255, 255, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x2, y2, z2).color(255, 255, 255, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x3, y3, z3).color(255, 255, 255, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x4, y4, z4).color(255, 255, 255, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }
}
