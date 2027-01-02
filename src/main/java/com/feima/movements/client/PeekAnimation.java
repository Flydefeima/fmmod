package com.feima.movements.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 只负责客户端的探头插值。服务端碰撞始终使用目标方向。 */
public final class PeekAnimation {
    private static final Map<UUID, PeekAnimation> ACTIVE = new HashMap<>();
    private double prev, cur, start, target;
    private float time, duration;

    private PeekAnimation() {}

    public static boolean active(UUID id) { return ACTIVE.containsKey(id); }
    public static void forget(UUID id) { ACTIVE.remove(id); }

    public static double offset(UUID id, float partial) {
        var s = ACTIVE.get(id);
        return s == null ? 0 : s.prev + partial * (s.cur - s.prev);
    }

    public static void tick(UUID id, double target, double distance, float ticks) {
        var s = ACTIVE.get(id);
        if (s == null) {
            if (target == 0) return;
            s = new PeekAnimation();
            ACTIVE.put(id, s);
        }
        s.prev = s.cur;
        if (Math.abs(target - s.target) > 1.0E-4) {
            s.start = s.cur;
            s.time = 0;
            s.duration = distance > 0 ? (float) (ticks * (Math.abs(target - s.cur) / distance)) : 0;
            if (s.target * target < 0) s.duration *= 0.85F;
            s.target = target;
        }
        if (s.time >= s.duration) {
            s.cur = target;
        } else {
            float t = Math.min(++s.time / s.duration, 1F);
            float eased = 1F - (float) Math.pow(1.0 - t, 3.0);
            s.cur = s.start + (target - s.start) * eased;
        }
        // 最后一帧仍需从 prev 插值到 0，下一 tick 再释放。
        if (target == 0 && s.prev == 0 && s.cur == 0) ACTIVE.remove(id);
    }
}
