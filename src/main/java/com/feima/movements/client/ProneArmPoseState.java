package com.feima.movements.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 客户端主线程持有。两种手臂姿态共用一个条目，避免每帧装箱和反复写表。 */
public final class ProneArmPoseState {
    private static final Map<UUID, ProneArmPoseState> ACTIVE = new HashMap<>();
    private float dive, prone;

    private ProneArmPoseState() {}

    public float dive() { return dive; }
    public float prone() { return prone; }

    public static ProneArmPoseState update(UUID id, boolean diving, boolean prone) {
        var state = ACTIVE.get(id);
        if (state == null) {
            // 无动作、无收尾动画：一次查找后直接退出，不创建零权重。
            if (!diving && !prone) return null;
            state = new ProneArmPoseState();
            ACTIVE.put(id, state);
        }
        state.dive = approach(state.dive, diving ? 1F : 0F);
        state.prone = approach(state.prone, prone ? 1F : 0F);
        if (state.dive + state.prone <= 0.001F) {
            ACTIVE.remove(id);
            return null;
        }
        return state;
    }

    private static float approach(float value, float target) {
        // 沿用每次模型回调逼近 1/8 的手感，飞扑转趴下时允许交叉淡入淡出。
        float next = value + (target - value) * 0.125F;
        return Math.abs(target - next) < 0.001F ? target : next;
    }

    public static void forget(UUID id) { ACTIVE.remove(id); }
}
