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

/** 客户端 → 服务端：请求设置趴下状态。 */
public record ProneSetPacket(boolean prone) implements CustomPacketPayload {

    public static final Type<ProneSetPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "prone_set"));

    public static final StreamCodec<ByteBuf, ProneSetPacket> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(ProneSetPacket::new, ProneSetPacket::prone);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ProneSetPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;

            boolean cur = ProneAction.INSTANCE.isProne(player);
            if (msg.prone() == cur) return; // 幂等

            if (msg.prone()) {
                if (ProneAction.INSTANCE.tryStart(player)) {
                    NetworkHandler.broadcastProneState(player, true);
                } else {
                    NetworkHandler.sendProneReject(player);
                }
            } else {
                ProneAction.INSTANCE.stop(player);
                NetworkHandler.broadcastProneState(player, false);
            }
        });
    }
}