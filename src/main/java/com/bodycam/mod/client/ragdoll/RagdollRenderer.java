package com.bodycam.mod.client.ragdoll;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.client.renderer.ShellCasingRenderer;
import com.bodycam.mod.network.RagdollSpawnPacket;
import com.bodycam.mod.wounds.BodyZone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Renders persistent 3D articulated ragdolls, flying severed limbs with full 3D tumbling rotation,
 * AND crimson/bone bloody stumps on both the torso sockets and severed limb ends!
 */
@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, value = Dist.CLIENT)
public class RagdollRenderer {

    private static final ResourceLocation BONE_TEX = new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/bone_shard_3d.png");
    private static final ResourceLocation STUMP_TEX = new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/blood_stump_3d.png");
    private static final ResourceLocation[] SKIN_TEXTURES = {
            new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/ballistic_tester.png"),
            new ResourceLocation("minecraft", "textures/entity/zombie/zombie.png"),
            new ResourceLocation("minecraft", "textures/entity/skeleton/skeleton.png"),
            new ResourceLocation("minecraft", "textures/entity/illager/pillager.png"),
            new ResourceLocation("minecraft", "textures/entity/zombie/husk.png"),
            new ResourceLocation("minecraft", "textures/entity/zombie/drowned.png"),
            new ResourceLocation("minecraft", "textures/entity/piglin/piglin.png"),
            new ResourceLocation("minecraft", "textures/entity/player/wide/steve.png"),
            new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/enemy_assault.png"),
            new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/enemy_medic.png"),
            new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/enemy_shotgun.png"),
            new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/enemy_rpg.png")
    };

    @SubscribeEvent
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity().deathTime > 0 && RagdollPhysicsManager.hasActiveRagdollFor(event.getEntity().getId())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        List<RagdollPhysicsManager.RagdollInstance> ragdolls = RagdollPhysicsManager.getRagdollsSnapshot();
        if (ragdolls.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        float pt = event.getPartialTick();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        for (RagdollPhysicsManager.RagdollInstance r : ragdolls) {
            ResourceLocation skin = SKIN_TEXTURES[Math.max(0, Math.min(SKIN_TEXTURES.length - 1, r.skinType))];

            renderTorsoWithStumps(ps, buffers, mc, r, skin, pt);
            renderLimb(ps, buffers, mc, r.head, r.torso, skin, pt, (r.exposedBonesMask & BodyZone.HEAD.mask()) != 0, false);
            renderLimb(ps, buffers, mc, r.leftArm, r.torso, skin, pt, (r.exposedBonesMask & BodyZone.LEFT_ARM.mask()) != 0, true);
            renderLimb(ps, buffers, mc, r.rightArm, r.torso, skin, pt, (r.exposedBonesMask & BodyZone.RIGHT_ARM.mask()) != 0, true);
            renderLimb(ps, buffers, mc, r.leftLeg, r.torso, skin, pt, (r.exposedBonesMask & BodyZone.LEFT_LEG.mask()) != 0, true);
            renderLimb(ps, buffers, mc, r.rightLeg, r.torso, skin, pt, (r.exposedBonesMask & BodyZone.RIGHT_LEG.mask()) != 0, true);
        }

        ps.popPose();
        buffers.endBatch();
    }

    private static void renderTorsoWithStumps(PoseStack ps, MultiBufferSource.BufferSource buffers, Minecraft mc,
                                              RagdollPhysicsManager.RagdollInstance r, ResourceLocation skin, float pt) {
        RagdollPhysicsManager.LimbNode t = r.torso;
        double lx = Mth.lerp(pt, t.prevX, t.x);
        double ly = Mth.lerp(pt, t.prevY, t.y);
        double lz = Mth.lerp(pt, t.prevZ, t.z);
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(lx, ly, lz));
        boolean exposed = (r.exposedBonesMask & BodyZone.CHEST.mask()) != 0;

        ps.pushPose();
        ps.translate(lx, ly, lz);

        if (!r.head.detached) {
            double ax = Mth.lerp(pt, r.head.prevX, r.head.x);
            double ay = Mth.lerp(pt, r.head.prevY, r.head.y);
            double az = Mth.lerp(pt, r.head.prevZ, r.head.z);
            double dx = ax - lx, dy = ay - ly, dz = az - lz;
            float yaw = (float) Math.toDegrees(Math.atan2(dx, dz));
            float pitch = (float) Math.toDegrees(Math.atan2(Math.sqrt(dx * dx + dz * dz), Math.max(0.001, Math.abs(dy)))) * (dy >= 0 ? 1f : -1f);
            ps.mulPose(Axis.YP.rotationDegrees(yaw));
            ps.mulPose(Axis.XP.rotationDegrees(pitch + t.rotX * 0.15f));
            ps.mulPose(Axis.ZP.rotationDegrees(t.rotZ * 0.15f));
        } else {
            ps.mulPose(Axis.YP.rotationDegrees(t.rotY));
            ps.mulPose(Axis.XP.rotationDegrees(t.rotX));
            ps.mulPose(Axis.ZP.rotationDegrees(t.rotZ));
        }

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(exposed ? BONE_TEX : skin));
        ShellCasingRenderer.drawBox3D(ps, vc, t.halfW, t.halfH, t.halfD, light);

        // Render crimson/bone bloody stumps at every socket where a limb was blown off!
        if (r.detachedMask != 0) {
            VertexConsumer stumpVc = buffers.getBuffer(RenderType.entityCutoutNoCull(STUMP_TEX));
            if ((r.detachedMask & RagdollSpawnPacket.DETACH_HEAD) != 0) {
                drawStump(ps, stumpVc, 0f, t.halfH + 0.03f, 0f, 0.12f, 0.06f, 0.12f, light);
            }
            if ((r.detachedMask & RagdollSpawnPacket.DETACH_LEFT_ARM) != 0) {
                drawStump(ps, stumpVc, -t.halfW - 0.03f, t.halfH * 0.65f, 0f, 0.06f, 0.11f, 0.11f, light);
            }
            if ((r.detachedMask & RagdollSpawnPacket.DETACH_RIGHT_ARM) != 0) {
                drawStump(ps, stumpVc, t.halfW + 0.03f, t.halfH * 0.65f, 0f, 0.06f, 0.11f, 0.11f, light);
            }
            if ((r.detachedMask & RagdollSpawnPacket.DETACH_LEFT_LEG) != 0) {
                drawStump(ps, stumpVc, -0.12f, -t.halfH - 0.03f, 0f, 0.10f, 0.06f, 0.10f, light);
            }
            if ((r.detachedMask & RagdollSpawnPacket.DETACH_RIGHT_LEG) != 0) {
                drawStump(ps, stumpVc, 0.12f, -t.halfH - 0.03f, 0f, 0.10f, 0.06f, 0.10f, light);
            }
        }

        ps.popPose();
    }

    private static void renderLimb(PoseStack ps, MultiBufferSource.BufferSource buffers, Minecraft mc,
                                   RagdollPhysicsManager.LimbNode limb, RagdollPhysicsManager.LimbNode anchor,
                                   ResourceLocation skin, float pt, boolean exposedBone, boolean topStump) {
        double lx = Mth.lerp(pt, limb.prevX, limb.x);
        double ly = Mth.lerp(pt, limb.prevY, limb.y);
        double lz = Mth.lerp(pt, limb.prevZ, limb.z);

        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(lx, ly, lz));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(exposedBone ? BONE_TEX : skin));

        ps.pushPose();
        ps.translate(lx, ly, lz);

        if (limb.detached) {
            // Flying / resting SEVERED LIMB tumbles freely in 3D space!
            ps.mulPose(Axis.YP.rotationDegrees(limb.rotY));
            ps.mulPose(Axis.XP.rotationDegrees(limb.rotX));
            ps.mulPose(Axis.ZP.rotationDegrees(limb.rotZ));
        } else {
            double ax = Mth.lerp(pt, anchor.prevX, anchor.x);
            double ay = Mth.lerp(pt, anchor.prevY, anchor.y);
            double az = Mth.lerp(pt, anchor.prevZ, anchor.z);
            double dx = ax - lx, dy = ay - ly, dz = az - lz;
            double horiz = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) Math.toDegrees(Math.atan2(dx, dz));
            float pitch = (float) Math.toDegrees(Math.atan2(horiz, Math.max(0.001, Math.abs(dy)))) * (dy >= 0 ? 1f : -1f);
            ps.mulPose(Axis.YP.rotationDegrees(yaw));
            ps.mulPose(Axis.XP.rotationDegrees(pitch + limb.rotX * 0.15f));
            ps.mulPose(Axis.ZP.rotationDegrees(limb.rotZ * 0.15f));
        }

        ShellCasingRenderer.drawBox3D(ps, vc, limb.halfW, limb.halfH, limb.halfD, light);

        // Render bloody bone stump cap on the severed end of flying/fallen limb!
        if (limb.detached) {
            VertexConsumer stumpVc = buffers.getBuffer(RenderType.entityCutoutNoCull(STUMP_TEX));
            float sy = topStump ? (limb.halfH + 0.025f) : (-limb.halfH - 0.025f);
            drawStump(ps, stumpVc, 0f, sy, 0f, limb.halfW * 0.88f, 0.045f, limb.halfD * 0.88f, light);
            // Protruding white severed bone shaft!
            VertexConsumer boneVc = buffers.getBuffer(RenderType.entityCutoutNoCull(BONE_TEX));
            drawStump(ps, boneVc, 0f, sy + (topStump ? 0.05f : -0.05f), 0f, 0.032f, 0.055f, 0.032f, light);
        }

        ps.popPose();
    }

    private static void drawStump(PoseStack ps, VertexConsumer vc, float x, float y, float z,
                                  float hx, float hy, float hz, int light) {
        ps.pushPose();
        ps.translate(x, y, z);
        ShellCasingRenderer.drawBox3D(ps, vc, hx, hy, hz, light);
        ps.popPose();
    }
}
