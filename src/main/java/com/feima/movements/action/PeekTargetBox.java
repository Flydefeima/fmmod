package com.feima.movements.action;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;

/** 只用于 ProjectileUtil 本次候选的 inflate → clip / contains，不改变玩家实体的移动碰撞箱。 */
public final class PeekTargetBox extends AABB {
    private final PeekGeometry pose;
    private final double margin;

    public PeekTargetBox(PeekGeometry pose) {
        this(pose, pose.bounds(), 0);
    }

    private PeekTargetBox(PeekGeometry pose, AABB bounds, double margin) {
        super(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);
        this.pose = pose;
        this.margin = margin;
    }

    @Override public AABB inflate(double amount) {
        return amount == 0 ? this : new PeekTargetBox(pose, super.inflate(amount), margin + amount);
    }

    @Override public Optional<Vec3> clip(Vec3 start, Vec3 end) {
        return pose.clip(start, end, margin);
    }

    @Override public boolean contains(Vec3 point) {
        // 沿用探头的起点判定：拾取半径只作用于线段求交。
        return pose.contains(point);
    }
}
