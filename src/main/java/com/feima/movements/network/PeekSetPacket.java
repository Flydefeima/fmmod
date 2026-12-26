package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.PeekAction;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 客户端 → 服务端：请求设置探头方向。 */
public record PeekSetPacket(PeekAction.Dir dir) implements CustomPacketPayload {

    /**
     * 探头方向枚举的 codec。用 1 字节序数编解码，与 Forge 版的
     * {@code buf.writeEnum}（读 4 字节 varint）字节数不同，但载荷语义一致。
     * {@link PeekStatePacket} 复用此 codec。
     */
    public static final StreamCodec<ByteBuf, PeekAction.Dir> DIR_CODEC =
            ByteBufCodecs.BYTE.map(
                    ordinal -> PeekAction.Dir.values()[ordinal],
                    dir -> (byte) dir.ordinal()
            );

    public static final Type<PeekSetPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "peek_set"));

    public static final StreamCodec<ByteBuf, PeekSetPacket> STREAM_CODEC =
            DIR_CODEC.map(PeekSetPacket::new, PeekSetPacket::dir);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PeekSetPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;

            if (PeekAction.INSTANCE.dir(player) == msg.dir()) return;

            if (PeekAction.INSTANCE.trySet(player, msg.dir())) {
                NetworkHandler.broadcastPeekState(player, msg.dir());
            } else {
                NetworkHandler.sendPeekReject(player);
            }
        });
    }
}