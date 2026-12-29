package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.client.ClientWoundManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Renders persistent 3D bullet holes flush against walls, floors, and ceilings shot by players.
 */
@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, value = Dist.CLIENT)
public class WorldBulletHoleRenderer {

    private static final ResourceLocation WALL_HOLE_TEX =
            new ResourceLocation(BodycamMod.MOD_ID, "textures/decal/hole_wall_bullet.png");

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        List<ClientWoundManager.WallHole> holes = ClientWoundManager.getWallHolesSnapshot();
        if (holes.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucent(WALL_HOLE_TEX);
        VertexConsumer vc = buffers.getBuffer(rt);

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        for (int i = 0; i < holes.size(); i++) {
            ClientWoundManager.WallHole h = holes.get(i);
            Direction f = h.face();
            float offset = 0.006f + (i % 16) * 0.0004f;
            float half = h.size() * 0.5f;

            poseStack.pushPose();
            poseStack.translate(
                    h.x() + f.getStepX() * offset,
                    h.y() + f.getStepY() * offset,
                    h.z() + f.getStepZ() * offset
            );

            switch (f) {
                case NORTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180f));
                case SOUTH -> {}
                case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(90f));
                case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(-90f));
                case UP -> poseStack.mulPose(Axis.XP.rotationDegrees(-90f));
                case DOWN -> poseStack.mulPose(Axis.XP.rotationDegrees(90f));
            }
            poseStack.mulPose(Axis.ZP.rotationDegrees(h.rotDeg()));

            BlockPos lightPos = BlockPos.containing(
                    h.x() + f.getStepX() * 0.1,
                    h.y() + f.getStepY() * 0.1,
                    h.z() + f.getStepZ() * 0.1
            );
            int light = LevelRenderer.getLightColor(mc.level, lightPos);

            PoseStack.Pose last = poseStack.last();
            Matrix4f mat = last.pose();
            Matrix3f norm = last.normal();

            vc.vertex(mat, -half, -half, 0f).color(255, 255, 255, 230).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0f, 0f, 1f).endVertex();
            vc.vertex(mat,  half, -half, 0f).color(255, 255, 255, 230).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0f, 0f, 1f).endVertex();
            vc.vertex(mat,  half,  half, 0f).color(255, 255, 255, 230).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0f, 0f, 1f).endVertex();
            vc.vertex(mat, -half,  half, 0f).color(255, 255, 255, 230).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0f, 0f, 1f).endVertex();

            poseStack.popPose();
        }

        poseStack.popPose();
        buffers.endBatch(rt);
    }
}
