package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * F3+B：探头时隐藏原版静态 AABB，改画探头碰撞箱。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：{@code EntityRenderDispatcher.renderHitbox}
 * 在 1.21.1 中签名由 1 个 float（partialTicks）变为 4 个 float
 * （partialTicks + 3 个额外参数）。本类其余逻辑完全不变，仅 @Inject 方法
 * 签名补上 3 个 float 占位参数以匹配目标方法。
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class PeekHitboxRenderMixin {

    @Inject(method = "renderHitbox", at = @At("HEAD"), cancellable = true)
    private static void fmm$renderPeekHitbox(
            PoseStack poseStack,
            VertexConsumer buffer,
            Entity entity,
            float partialTicks,
            float f1,
            float f2,
            float f3,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player)) return;
        if (!PeekAction.INSTANCE.isPeekActive(player)) return;

        // ---- 视线终点小方块（保留原版风格）----
        Vec3 viewVec = player.getViewVector(partialTicks);
        Vec3 eyePos = player.getEyePosition(partialTicks);
        Vec3 endPos = eyePos.add(viewVec.scale(2.0));
        LevelRenderer.renderLineBox(poseStack, buffer,
                endPos.x - 0.15D, endPos.y - 0.15D, endPos.z - 0.15D,
                endPos.x + 0.15D, endPos.y + 0.15D, endPos.z + 0.15D,
                1.0F, 0.0F, 0.0F, 1.0F);

        if (PeekAction.INSTANCE.splitPose()) {
            fmm$renderSplitHitbox(poseStack, buffer, player, entity, partialTicks);
            ci.cancel();
            return;
        }

        // ---- 旧逻辑：整体绕脚底旋转的白色长方体 ----
        AABB base = PeekAction.INSTANCE.baseBoxRender(player, partialTicks);
        Vec3 pv = PeekAction.pivotOf(base);

        double pivotRelX = pv.x - entity.getX();
        double pivotRelY = pv.y - entity.getY();
        double pivotRelZ = pv.z - entity.getZ();

        double theta = PeekAction.INSTANCE.thetaRender(player, partialTicks);
        float bodyYaw = PeekAction.bodyYaw(player, partialTicks);
        double rad = Math.toRadians(bodyYaw);
        double fX = -Math.sin(rad);
        double fZ =  Math.cos(rad);

        double halfW  = (base.maxX - base.minX) * 0.5;
        double height = base.maxY - base.minY;

        poseStack.pushPose();
        try {
            poseStack.translate(pivotRelX, pivotRelY, pivotRelZ);

            if (Math.abs(theta) > 1.0E-4) {
                Vector3f axis = new Vector3f((float) fX, 0.0F, (float) fZ);
                if (axis.lengthSquared() > 1.0E-8F) {
                    axis.normalize();
                    Quaternionf q = new Quaternionf().rotateAxis((float) theta, axis);
                    poseStack.mulPose(q);
                }
            }

            AABB localBox = new AABB(-halfW, 0.0, -halfW, halfW, height, halfW);
            LevelRenderer.renderLineBox(poseStack, buffer, localBox,
                    1.0F, 1.0F, 1.0F, 1.0F);
        } finally {
            poseStack.popPose();
        }

        ci.cancel();
    }

    private static void fmm$renderSplitHitbox(
            PoseStack poseStack,
            VertexConsumer buffer,
            Player player,
            Entity entity,
            float partialTicks
    ) {
        // ---- 下半身：垂直轴对齐盒 ----
        AABB lower = PeekAction.INSTANCE.lowerBoxRender(player, partialTicks);
        double lx0 = lower.minX - entity.getX();
        double ly0 = lower.minY - entity.getY();
        double lz0 = lower.minZ - entity.getZ();
        double lx1 = lower.maxX - entity.getX();
        double ly1 = lower.maxY - entity.getY();
        double lz1 = lower.maxZ - entity.getZ();

        LevelRenderer.renderLineBox(poseStack, buffer,
                lx0, ly0, lz0, lx1, ly1, lz1,
                1.0F, 1.0F, 1.0F, 1.0F);

        // ---- 上半身：绕腰部枢轴倾斜 ----
        AABB base = PeekAction.INSTANCE.baseBoxRender(player, partialTicks);
        double waistY = Math.min(base.maxY, base.minY + PeekAction.INSTANCE.waistHeight(player));
        double halfW = (base.maxX - base.minX) * 0.5;
        double upperH = Math.max(0.0D, base.maxY - waistY);

        if (upperH <= 1.0E-4D) return;

        Vec3 waistPivot = PeekAction.INSTANCE.waistPivotRender(player, partialTicks);

        double pivotRelX = waistPivot.x - entity.getX();
        double pivotRelY = waistPivot.y - entity.getY();
        double pivotRelZ = waistPivot.z - entity.getZ();

        double theta = PeekAction.INSTANCE.thetaRender(player, partialTicks);
        float yaw = PeekAction.headYaw(player, partialTicks);
        double rad = Math.toRadians(yaw);
        double fX = -Math.sin(rad);
        double fZ =  Math.cos(rad);

        poseStack.pushPose();
        try {
            poseStack.translate(pivotRelX, pivotRelY, pivotRelZ);

            if (Math.abs(theta) > 1.0E-4) {
                Vector3f axis = new Vector3f((float) fX, 0.0F, (float) fZ);
                if (axis.lengthSquared() > 1.0E-8F) {
                    axis.normalize();
                    Quaternionf q = new Quaternionf().rotateAxis((float) theta, axis);
                    poseStack.mulPose(q);
                }
            }

            AABB localUpper = new AABB(-halfW, 0.0D, -halfW, halfW, upperH, halfW);
            LevelRenderer.renderLineBox(poseStack, buffer, localUpper,
                    1.0F, 1.0F, 1.0F, 1.0F);
        } finally {
            poseStack.popPose();
        }
    }
}