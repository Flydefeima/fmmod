package com.feima.movements.mixin;

import com.feima.movements.action.SlideAction;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 同一个 PlayerModel 会连续绘制多个玩家。只在本次绘制期间覆盖姿态，避免污染下一位玩家或其他动画。 */
@Mixin(value = LivingEntityRenderer.class, priority = 1500)
public abstract class SlidePartPoseMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow protected M model;
    @Unique private Player fmm$sliding;
    @Unique private ModelPart[] fmm$parts;
    @Unique private float[] fmm$pose;

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void fmm$slidePose(LivingEntity entity, float yaw, float partial, PoseStack stack,
                               MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (!(entity instanceof Player p) || !(model instanceof PlayerModel<?> m) || !SlideAction.INSTANCE.isSliding(p)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == p && mc.options.getCameraType().isFirstPerson()) return;
        // 在 setupAnim 之后保存真实姿态，连同外层皮肤一起恢复。缓存只随渲染器存在。
        if (fmm$parts == null || fmm$parts[0] != m.head) {
            fmm$parts = new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg,
                    m.hat, m.jacket, m.rightSleeve, m.leftSleeve, m.rightPants, m.leftPants};
            fmm$pose = new float[fmm$parts.length * 6];
        }
        fmm$sliding = p;
        int i = 0;
        for (ModelPart part : fmm$parts) {
            fmm$pose[i++] = part.x; fmm$pose[i++] = part.y; fmm$pose[i++] = part.z;
            fmm$pose[i++] = part.xRot; fmm$pose[i++] = part.yRot; fmm$pose[i++] = part.zRot;
        }
        // 保留原滑铲角度（度）和绝对位置（模型像素），不累加上帧位移。
        fmm$apply(m.head,      38.3466F, -16.7208F,  -4.6321F, 0, 0, 3);
        fmm$apply(m.body,       0,       -31.6631F,   1.3388F, 0, 0, 2);
        fmm$apply(m.rightArm, -65.6576F, -59.6194F,  37.7303F, -3.5F, 2, 0);
        fmm$apply(m.leftArm,   36.4338F,  16.9161F, -68.6414F, 5, 1, 5);
        fmm$apply(m.rightLeg, -41.9596F, -19.224F,   29.2305F, -1.9F, 12, 0.1F);
        fmm$apply(m.leftLeg,  -40.8224F, -16.019F,   -3.34F, 1.9F, 12, 1.1F);
        // copyFrom 也会复制缩放；只同步本模组改过的平移与旋转。
        for (int j = 0; j < 6; j++) {
            ModelPart part = fmm$parts[j], layer = fmm$parts[j + 6];
            layer.setPos(part.x, part.y, part.z);
            layer.setRotation(part.xRot, part.yRot, part.zRot);
        }
    }

    @Unique private static void fmm$apply(ModelPart part, float rx, float ry, float rz, float x, float y, float z) {
        part.setPos(x, y, z);
        part.setRotation((float) Math.toRadians(rx), (float) Math.toRadians(ry), (float) Math.toRadians(rz));
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void fmm$restorePose(LivingEntity entity, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (entity != fmm$sliding) return;
        fmm$sliding = null;
        int i = 0;
        for (ModelPart part : fmm$parts) {
            part.setPos(fmm$pose[i++], fmm$pose[i++], fmm$pose[i++]);
            part.setRotation(fmm$pose[i++], fmm$pose[i++], fmm$pose[i++]);
        }
    }
}
