package com.feima.movements.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

public final class PeekRenderState {

    public static final ThreadLocal<State> CURRENT = new ThreadLocal<>();

    public static final class State {
        private final HumanoidModel<?> model;
        public final ModelPart leftLeg;
        public final ModelPart rightLeg;
        public final ModelPart leftPants;
        public final ModelPart rightPants;

        /** 上半身倾斜弧度，仍受探头角度配置影响。 */
        public final float angleRad;

        /** 是否向右探头（用于下半身左右镜像，独立于角度配置）。 */
        public final boolean mirror;

        /** 探头展开进度 0..1，只与 offset / peekDistance 有关，不随角度配置变化。 */
        public final float progress;

        public final float waistPivotY;

        public State(HumanoidModel<?> model,
                     float angleRad,
                     float waistPivotY,
                     float progress,
                     boolean mirror) {
            this.model = model;
            this.leftLeg = model.leftLeg;
            this.rightLeg = model.rightLeg;
            this.leftPants = model instanceof PlayerModel<?> p ? p.leftPants : null;
            this.rightPants = model instanceof PlayerModel<?> p ? p.rightPants : null;
            this.angleRad = angleRad;
            this.waistPivotY = waistPivotY;
            this.progress = progress;
            this.mirror = mirror;
        }

        /** 部件由当前模型持有，直接比引用，分体渲染不再逐帧构造集合。 */
        public boolean isUpper(ModelPart part) {
            return part == model.head || part == model.hat || part == model.body
                    || part == model.leftArm || part == model.rightArm
                    || model instanceof PlayerModel<?> p
                    && (part == p.jacket || part == p.leftSleeve || part == p.rightSleeve);
        }
    }

    private PeekRenderState() {}
}