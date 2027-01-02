package com.feima.movements.action;

import com.feima.movements.config.MoveConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** 一次探头查询的坐标系。位置、姿态或方向变化后重新构造，不跨 tick 缓存。 */
public final class PeekGeometry {
    private static final double HALF = 0.3D;
    private final AABB base, lower;
    private AABB local;
    private final Vec3 pivot;
    private final double cosYaw, sinYaw, cosTilt, sinTilt;
    private final boolean shifted;

    public static PeekGeometry current(Player p) {
        return new PeekGeometry(p, PeekAction.INSTANCE.targetOffset(p), p.yHeadRot);
    }

    PeekGeometry(Player p, double offset, float yaw) {
        double rad = Math.toRadians(yaw);
        cosYaw = Math.cos(rad);
        sinYaw = Math.sin(rad);
        double theta = angle(offset);
        cosTilt = Math.cos(theta);
        sinTilt = Math.sin(theta);
        shifted = Math.abs(offset) >= 1.0E-4;
        base = baseBox(p, offset, cosYaw, sinYaw);
        lower = MoveConfig.INSTANCE.peekSplitBody.get() ? lowerBox(p, base) : null;
        pivot = lower == null ? pivotOf(base) : waistPivot(lower);
    }

    public static double waistHeight(Player p) { return p.isCrouching() ? 0.6D : 0.75D; }

    static double angle(double offset) {
        double max = MoveConfig.INSTANCE.peekDistance.get();
        if (max <= 0 || Math.abs(offset) < 1.0E-4) return 0;
        return Math.toRadians(offset / max * MoveConfig.INSTANCE.peekAngleThirdPerson.get());
    }

    static AABB baseBox(Player p, double offset, float yaw) {
        double rad = Math.toRadians(yaw);
        return baseBox(p, offset, Math.cos(rad), Math.sin(rad));
    }

    private static AABB baseBox(Player p, double offset, double cos, double sin) {
        AABB b = p.getBoundingBox();
        if (Math.abs(offset) <= 1.0E-4) offset = 0;
        double x = (b.minX + b.maxX) * 0.5 - cos * offset;
        double z = (b.minZ + b.maxZ) * 0.5 - sin * offset;
        double height = p.isCrouching() ? 1.5D : 1.8D;
        return new AABB(x - HALF, b.minY, z - HALF, x + HALF, b.minY + height, z + HALF);
    }

    public static AABB lowerBox(Player p, AABB b) {
        return new AABB(b.minX, b.minY, b.minZ, b.maxX, b.minY + waistHeight(p), b.maxZ);
    }

    static Vec3 pivotOf(AABB b) {
        return new Vec3((b.minX + b.maxX) * 0.5, b.minY, (b.minZ + b.maxZ) * 0.5);
    }

    public static Vec3 waistPivot(AABB lower) {
        return new Vec3((lower.minX + lower.maxX) * 0.5, lower.maxY, (lower.minZ + lower.maxZ) * 0.5);
    }

    /** 整体模式绕脚底，分体模式只将腰部以上转回局部系。 */
    public AABB localBox() {
        // 空间检查只需外接盒；分体爆炸的所有采样点共享这一个局部盒。
        if (local == null) local = lower == null ? base.move(-pivot.x, -pivot.y, -pivot.z)
                : new AABB(-HALF, 0, -HALF, HALF, base.maxY - pivot.y, HALF);
        return local;
    }

    private Vec3 toLocal(Vec3 w) {
        double x = w.x - pivot.x, y = w.y - pivot.y, z = w.z - pivot.z;
        double right = -x * cosYaw - z * sinYaw;
        return new Vec3(right * cosTilt - y * sinTilt, right * sinTilt + y * cosTilt, -x * sinYaw + z * cosYaw);
    }

    public Vec3 toWorld(Vec3 v) {
        double right = v.x * cosTilt + v.y * sinTilt;
        double y = -v.x * sinTilt + v.y * cosTilt;
        return new Vec3(pivot.x - right * cosYaw - v.z * sinYaw, pivot.y + y, pivot.z - right * sinYaw + v.z * cosYaw);
    }

    /** 旋转盒在各世界轴上的投影半径等于三条半轴投影绝对值之和。 */
    private AABB tiltedBounds() {
        if (!shifted) return new AABB(base.minX, pivot.y, base.minZ, base.maxX, base.maxY, base.maxZ);
        double halfHeight = (base.maxY - pivot.y) * 0.5;
        double width = (base.maxX - base.minX) * 0.5;
        double right = width * Math.abs(cosTilt) + halfHeight * Math.abs(sinTilt);
        double dx = right * Math.abs(cosYaw) + width * Math.abs(sinYaw);
        double dy = width * Math.abs(sinTilt) + halfHeight * Math.abs(cosTilt);
        double dz = right * Math.abs(sinYaw) + width * Math.abs(cosYaw);
        Vec3 center = toWorld(new Vec3(0, halfHeight, 0));
        return new AABB(center.x - dx, center.y - dy, center.z - dz, center.x + dx, center.y + dy, center.z + dz);
    }

    boolean clear(Player p) {
        if (!shifted) return true;
        // 整体倾斜后脚底有一角会进入地面；只测试脚底以上的空间。
        AABB b = tiltedBounds();
        double y = Math.max(b.minY, base.minY);
        if (y != b.minY) b = new AABB(b.minX, y, b.minZ, b.maxX, b.maxY, b.maxZ);
        return p.level().noCollision(p, b) && (lower == null || p.level().noCollision(p, lower));
    }

    public boolean split() { return lower != null; }
    public AABB bounds() { return lower == null ? tiltedBounds() : lower.minmax(tiltedBounds()); }

    public boolean contains(Vec3 point) {
        return lower != null && lower.contains(point) || localBox().contains(toLocal(point));
    }

    public Optional<Vec3> clip(Vec3 start, Vec3 end, double margin) {
        AABB box = localBox();
        if (margin != 0) box = box.inflate(margin);
        var hit = box.clip(toLocal(start), toLocal(end)).map(this::toWorld);
        if (lower == null) return hit;
        // 腰部可能同时命中两个盒，按世界距离只结算最近的一次。
        var leg = (margin == 0 ? lower : lower.inflate(margin)).clip(start, end);
        if (leg.isEmpty()) return hit;
        if (hit.isEmpty() || start.distanceToSqr(leg.get()) <= start.distanceToSqr(hit.get())) return leg;
        return hit;
    }
}
