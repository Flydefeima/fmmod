package com.feima.movements.network;

import com.feima.movements.action.SlideAction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 客户端 → 服务端：请求滑铲跳。
 *
 * <p>为什么需要：
 *   客户端 LivingJumpEvent 在部分 Forge 版本不触发，客户端无法及时本地结束滑铲。
 *   客户端通过 keyJump 边沿检测 → 立即本地 trySlideJump() + 发送此包；
 *   服务端收到后立即 trySlideJump()。
 *
 * <p><b>重复调用安全</b>：{@link SlideAction#trySlideJump} 幂等——
 * 若服务端 State 已经被清理（例如客户端与服务端时序不同步、或包被重复
 * 发送），第二次调用返回 false 且无副作用。注意客户端与服务端的 State
 * 独立维护，双方各自调用各自清理，不是共享状态。
 */
public class SlideJumpPacket {

    public SlideJumpPacket() {}

    public static void encode(SlideJumpPacket msg, FriendlyByteBuf buf) {
        // no payload
    }

    public static SlideJumpPacket decode(FriendlyByteBuf buf) {
        return new SlideJumpPacket();
    }

    public static void handle(SlideJumpPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            // 重复调用安全：不在滑铲中会返回 false，不会产生副作用
            SlideAction.INSTANCE.trySlideJump(player);
        });
        context.setPacketHandled(true);
    }
}