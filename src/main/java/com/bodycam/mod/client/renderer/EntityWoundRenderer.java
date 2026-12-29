package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.client.ClientWoundManager;
import com.bodycam.mod.wounds.HoleStyle;
import com.bodycam.mod.wounds.WoundInstance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * 100% Volumetric 3D Wound Renderer:
 * Every bullet wound, knife cut, buckshot cluster, arterial neck tear, and bone fracture
 * is built from real 3D geometry (recessed dark 3D cavity + 4 raised 3D torn-flesh rim segments
 * + volumetric 3D blood drips + protruding 3D bone shards/artery)!
 */
@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, value = Dist.CLIENT)
public class EntityWoundRenderer {

    private static final ResourceLocation BONE_SHARD_TEX =
            new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/bone_shard_3d.png");
    private static final ResourceLocation CAVITY_3D_TEX =
            new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/wound_cavity_3d.png");
    private static final ResourceLocation FLESH_RIM_3D_TEX =
            new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/wound_flesh_rim_3d.png");
    private static final ResourceLocation BLOOD_DRIP_3D_TEX =
            new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/wound_blood_drip_3d.png");

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity();
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player && mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        renderWoundsForEntity(entity, event.getPartialTick(), event.getPoseStack(),
                event.getMultiBufferSource(), event.getPackedLight());
    }

    public static void renderWoundsForEntity(LivingEntity entity, float partialTick,
                                             PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        List<WoundInstance> wounds = ClientWoundManager.getWounds(entity.getId());
        if (wounds.isEmpty()) return;

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));

        for (int i = 0; i < wounds.size(); i++) {
            WoundInstance wi = wounds.get(i);
            HoleStyle style = wi.type().holeStyle;
            float baseRadius = Math.max(0.032f, style.worldSize * 0.36f);
            float zBias = 0.008f + i * 0.0009f;

            poseStack.pushPose();
            poseStack.translate(
                    wi.localX() + wi.normalX() * zBias,
                    wi.localY(),
                    wi.localZ() + wi.normalZ() * zBias
            );

            float rotY = (float) Math.toDegrees(Math.atan2(wi.normalX(), wi.normalZ()));
            poseStack.mulPose(Axis.YP.rotationDegrees(rotY));

            if (style == HoleStyle.BUCKSHOT_CLUSTER) {
                renderBuckshot3DCluster(poseStack, bufferSource, packedLight, baseRadius, wi.seed());
            } else if (style == HoleStyle.THROAT_ARTERIAL) {
                renderArterial3DTear(poseStack, bufferSource, packedLight, baseRadius, wi.seed());
            } else if (style == HoleStyle.SHOTGUN_BONES || wi.type().exposesBones) {
                renderHeavyGore3DCrater(poseStack, bufferSource, packedLight, baseRadius * 1.15f, wi.seed());
                renderProtruding3DBones(poseStack, bufferSource, packedLight, baseRadius * 1.25f, wi.seed());
            } else {
                // Small 9mm, Medium Rifle, Large Heavy: full volumetric 3D crater with raised torn flesh + 3D blood drips!
                renderVolumetric3DCrater(poseStack, bufferSource, packedLight, baseRadius, wi.seed(), true);
            }

            poseStack.popPose();
        }

        poseStack.popPose();
    }

    /**
     * Renders a true 3D volumetric bullet crater:
     * - Recessed dark crimson inner core box
     * - 4 raised torn 3D flesh lip segments around the hole perimeter
     * - 1-2 volumetric 3D blood drips running downward along gravity
     */
    private static void renderVolumetric3DCrater(PoseStack ps, MultiBufferSource buffers, int light,
                                                 float r, int seed, boolean withDrips) {
        float rimThick = Math.max(0.011f, r * 0.34f);
        float rimDepth = Math.max(0.014f, r * 0.38f);
        float coreDepth = Math.max(0.008f, r * 0.22f);

        // 1. Dark recessed 3D wound cavity core
        VertexConsumer cavityVc = buffers.getBuffer(RenderType.entityCutoutNoCull(CAVITY_3D_TEX));
        ps.pushPose();
        ps.translate(0.0f, 0.0f, coreDepth * 0.35f);
        ShellCasingRenderer.drawBox3D(ps, cavityVc, r * 0.62f, r * 0.62f, coreDepth * 0.5f, light);
        ps.popPose();

        // 2. Four raised irregular 3D torn-flesh crater walls around the cavity
        VertexConsumer rimVc = buffers.getBuffer(RenderType.entityCutoutNoCull(FLESH_RIM_3D_TEX));
        float jitterA = ((seed & 7) - 3.5f) * 0.002f;
        float jitterB = (((seed >> 3) & 7) - 3.5f) * 0.002f;

        // Top torn lip
        ps.pushPose();
        ps.translate(jitterA, r * 0.64f, rimDepth * 0.48f);
        ps.mulPose(Axis.ZP.rotationDegrees(((seed & 15) - 8) * 1.4f));
        ShellCasingRenderer.drawBox3D(ps, rimVc, r * 0.88f, rimThick * 0.55f, rimDepth * 0.55f, light);
        ps.popPose();

        // Bottom torn lip
        ps.pushPose();
        ps.translate(-jitterB, -r * 0.64f, rimDepth * 0.48f);
        ps.mulPose(Axis.ZP.rotationDegrees((((seed >> 4) & 15) - 8) * 1.4f));
        ShellCasingRenderer.drawBox3D(ps, rimVc, r * 0.86f, rimThick * 0.58f, rimDepth * 0.55f, light);
        ps.popPose();

        // Left torn lip
        ps.pushPose();
        ps.translate(-r * 0.64f, jitterB, rimDepth * 0.45f);
        ps.mulPose(Axis.ZP.rotationDegrees((((seed >> 8) & 15) - 8) * 1.3f));
        ShellCasingRenderer.drawBox3D(ps, rimVc, rimThick * 0.55f, r * 0.72f, rimDepth * 0.52f, light);
        ps.popPose();

        // Right torn lip
        ps.pushPose();
        ps.translate(r * 0.64f, -jitterA, rimDepth * 0.45f);
        ps.mulPose(Axis.ZP.rotationDegrees((((seed >> 12) & 15) - 8) * 1.3f));
        ShellCasingRenderer.drawBox3D(ps, rimVc, rimThick * 0.55f, r * 0.72f, rimDepth * 0.52f, light);
        ps.popPose();

        // 3. Volumetric 3D blood drips trickling downward
        if (withDrips) {
            VertexConsumer dripVc = buffers.getBuffer(RenderType.entityCutoutNoCull(BLOOD_DRIP_3D_TEX));
            float dripLen1 = r * (1.25f + (Math.abs(seed) % 5) * 0.28f);
            float dripW1 = Math.max(0.008f, r * 0.22f);
            ps.pushPose();
            ps.translate(jitterA * 1.5f, -r * 0.65f - dripLen1 * 0.5f, rimDepth * 0.32f);
            ShellCasingRenderer.drawBox3D(ps, dripVc, dripW1, dripLen1 * 0.5f, 0.007f, light);
            ps.popPose();

            if ((seed & 1) == 0) {
                float dripLen2 = r * (0.85f + (Math.abs(seed >> 3) % 4) * 0.22f);
                ps.pushPose();
                ps.translate(r * 0.35f, -r * 0.55f - dripLen2 * 0.5f, rimDepth * 0.28f);
                ShellCasingRenderer.drawBox3D(ps, dripVc, dripW1 * 0.8f, dripLen2 * 0.5f, 0.006f, light);
                ps.popPose();
            }
        }
    }

    private static void renderBuckshot3DCluster(PoseStack ps, MultiBufferSource buffers, int light,
                                                float r, int seed) {
        float[][] offsets = {
                {0.0f, 0.0f},
                {-0.78f, 0.58f},
                {0.72f, 0.52f},
                {-0.64f, -0.62f},
                {0.68f, -0.56f}
        };
        float pelletR = Math.max(0.022f, r * 0.34f);
        for (int p = 0; p < offsets.length; p++) {
            int subSeed = seed + p * 7919;
            float ox = offsets[p][0] * r * 0.95f + (((subSeed & 7) - 3.5f) * 0.005f);
            float oy = offsets[p][1] * r * 0.95f + ((((subSeed >> 3) & 7) - 3.5f) * 0.005f);
            ps.pushPose();
            ps.translate(ox, oy, 0.0f);
            renderVolumetric3DCrater(ps, buffers, light, pelletR, subSeed, p < 2);
            ps.popPose();
        }
    }

    private static void renderArterial3DTear(PoseStack ps, MultiBufferSource buffers, int light,
                                             float r, int seed) {
        // Wide deep horizontal 3D throat gash
        VertexConsumer cavityVc = buffers.getBuffer(RenderType.entityCutoutNoCull(CAVITY_3D_TEX));
        ps.pushPose();
        ps.translate(0.0f, 0.0f, 0.008f);
        ShellCasingRenderer.drawBox3D(ps, cavityVc, r * 1.15f, r * 0.44f, 0.011f, light);
        ps.popPose();

        // Raised torn upper & lower throat flesh lips
        VertexConsumer rimVc = buffers.getBuffer(RenderType.entityCutoutNoCull(FLESH_RIM_3D_TEX));
        ps.pushPose();
        ps.translate(0.0f, r * 0.48f, 0.015f);
        ShellCasingRenderer.drawBox3D(ps, rimVc, r * 1.25f, r * 0.18f, 0.014f, light);
        ps.popPose();

        ps.pushPose();
        ps.translate(0.0f, -r * 0.48f, 0.015f);
        ShellCasingRenderer.drawBox3D(ps, rimVc, r * 1.25f, r * 0.18f, 0.014f, light);
        ps.popPose();

        // Severed pulsing crimson carotid vessel protruding out of the gash
        VertexConsumer dripVc = buffers.getBuffer(RenderType.entityCutoutNoCull(BLOOD_DRIP_3D_TEX));
        ps.pushPose();
        ps.translate(r * 0.22f, 0.0f, 0.022f);
        ps.mulPose(Axis.XP.rotationDegrees(18f));
        ShellCasingRenderer.drawBox3D(ps, dripVc, r * 0.22f, r * 0.36f, 0.018f, light);
        ps.popPose();

        // Heavy 3D arterial blood cascades pouring down neck & chest
        for (int s = -1; s <= 1; s++) {
            float len = r * (2.2f + (Math.abs(seed + s * 31) % 4) * 0.45f);
            ps.pushPose();
            ps.translate(s * r * 0.46f, -r * 0.45f - len * 0.5f, 0.013f);
            ShellCasingRenderer.drawBox3D(ps, dripVc, r * 0.15f, len * 0.5f, 0.009f, light);
            ps.popPose();
        }
    }

    private static void renderHeavyGore3DCrater(PoseStack ps, MultiBufferSource buffers, int light,
                                                float r, int seed) {
        renderVolumetric3DCrater(ps, buffers, light, r, seed, true);
        // Additional jagged outer torn meat chunks for close-range shotgun devastation
        VertexConsumer rimVc = buffers.getBuffer(RenderType.entityCutoutNoCull(FLESH_RIM_3D_TEX));
        for (int c = 0; c < 4; c++) {
            int s = seed + c * 4099;
            float ang = (float) (c * Math.PI * 0.5 + ((s & 15) - 8) * 0.06);
            float dist = r * 0.88f;
            ps.pushPose();
            ps.translate((float) Math.cos(ang) * dist, (float) Math.sin(ang) * dist, 0.018f);
            ps.mulPose(Axis.ZP.rotationDegrees((float) Math.toDegrees(ang) + 25f));
            ShellCasingRenderer.drawBox3D(ps, rimVc, r * 0.32f, r * 0.20f, 0.016f, light);
            ps.popPose();
        }
    }

    private static void renderProtruding3DBones(PoseStack ps, MultiBufferSource buffers, int light,
                                                float half, int seed) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(BONE_SHARD_TEX));
        for (int b = 0; b < 3; b++) {
            int s = seed + b * 9173;
            float ox = ((s & 31) / 31.0f - 0.5f) * half * 0.95f;
            float oy = (((s >> 5) & 31) / 31.0f - 0.5f) * half * 0.95f;
            float rx = (((s >> 10) & 31) / 31.0f - 0.5f) * 58.0f;
            float ry = (((s >> 15) & 31) / 31.0f - 0.5f) * 58.0f;
            float len = half * (0.58f + ((s >> 20) & 7) * 0.06f);
            float thick = Math.max(0.016f, half * 0.16f);

            ps.pushPose();
            ps.translate(ox, oy, len * 0.42f);
            ps.mulPose(Axis.XP.rotationDegrees(rx));
            ps.mulPose(Axis.YP.rotationDegrees(ry));
            ShellCasingRenderer.drawBox3D(ps, vc, thick, thick * 0.78f, len, light);
            ps.popPose();
        }
    }
}
