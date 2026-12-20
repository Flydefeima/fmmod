package com.feima.movements.network;

import com.feima.movements.action.SlideAction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 客户端 → 服务端：长按滑铲键的按下 / 松开状态。 */
public class SlideHoldPacket {

    private final boolean held;

    public SlideHoldPacket(boolean held) {
        this.held = held;
    }

    public static void encode(SlideHoldPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.held);
    }

    public static SlideHoldPacket decode(FriendlyByteBuf buf) {
        return new SlideHoldPacket(buf.readBoolean());
    }

    public static void handle(SlideHoldPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;

            if (!msg.held) {
                // 只结束长按启动的滑铲，不影响原有点按滑铲。
                SlideAction.INSTANCE.stopHeld(player);
                return;
            }

            // 其它方式已经启动的滑铲不应被长按请求覆盖。
            if (SlideAction.INSTANCE.isSliding(player)) return;

            if (!SlideAction.INSTANCE.tryStartHeld(player)) {
                NetworkHandler.sendSlideReject(player);
            }
        });
        context.setPacketHandled(true);
    }
}
