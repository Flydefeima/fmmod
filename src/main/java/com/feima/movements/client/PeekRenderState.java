package com.feima.movements.client;

import net.minecraft.client.model.geom.ModelPart;

import java.util.Set;

public final class PeekRenderState {

    public static final ThreadLocal<State> CURRENT = new ThreadLocal<>();

    public static final class State {
        public final Set<ModelPart> upperRoots;
        public final ModelPart leftLeg;
        public final ModelPart rightLeg;
        public final ModelPart leftPants;
        public final ModelPart rightPants;
        public final float angleRad;
        public final boolean mirror;
        public final float waistPivotY;

        public State(Set<ModelPart> upperRoots,
                     ModelPart leftLeg,
                     ModelPart rightLeg,
                     ModelPart leftPants,
                     ModelPart rightPants,
                     float angleRad,
                     boolean mirror,
                     float waistPivotY) {
            this.upperRoots = upperRoots;
            this.leftLeg = leftLeg;
            this.rightLeg = rightLeg;
            this.leftPants = leftPants;
            this.rightPants = rightPants;
            this.angleRad = angleRad;
            this.mirror = mirror;
            this.waistPivotY = waistPivotY;
        }
    }

    private PeekRenderState() {}
}