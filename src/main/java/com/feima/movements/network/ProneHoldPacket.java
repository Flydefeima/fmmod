package com.feima.movements.network;

import com.feima.movements.action.ProneAction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 客户端 → 服务端：长按趴下键的按住意图。
 *
 * <p>动作启动仍由原有 DivePacket / ProneSetPacket 负责；本包只同步按住状态，
 * 以便飞扑结束时判断是否应转为趴下，以及在松开时可靠地恢复站立。
 */
public class ProneHoldPacket {

    private final boolean held;

    public ProneHoldPacket(boolean held) {
        this.held = held;
    }

    public static void encode(ProneHoldPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.held);
    }

    public static ProneHoldPacket decode(FriendlyByteBuf buf) {
        return new ProneHoldPacket(buf.readBoolean());
    }

    public static void handle(ProneHoldPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;

            if (msg.held) {
                ProneAction.INSTANCE.setHoldIntent(player, true);
                return;
            }

            ProneAction.INSTANCE.setHoldIntent(player, false);
            if (ProneAction.INSTANCE.isProne(player)) {
                ProneAction.INSTANCE.stop(player);
                NetworkHandler.broadcastProneState(player, false);
            }
        });
        context.setPacketHandled(true);
    }
}
