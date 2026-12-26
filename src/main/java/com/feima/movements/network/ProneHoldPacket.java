package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.ProneAction;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 客户端 → 服务端：长按趴下键的按住意图。
 *
 * <p>动作启动仍由原有 DivePacket / ProneSetPacket 负责；本包只同步按住状态，
 * 以便飞扑结束时判断是否应转为趴下，以及在松开时可靠地恢复站立。
 */
public record ProneHoldPacket(boolean held) implements CustomPacketPayload {

    public static final Type<ProneHoldPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "prone_hold"));

    public static final StreamCodec<ByteBuf, ProneHoldPacket> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(ProneHoldPacket::new, ProneHoldPacket::held);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ProneHoldPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;

            if (msg.held()) {
                ProneAction.INSTANCE.setHoldIntent(player, true);
                return;
            }

            ProneAction.INSTANCE.setHoldIntent(player, false);
            if (ProneAction.INSTANCE.isProne(player)) {
                ProneAction.INSTANCE.stop(player);
                NetworkHandler.broadcastProneState(player, false);
            }
        });
    }
}