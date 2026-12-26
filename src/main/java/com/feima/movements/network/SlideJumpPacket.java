package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.SlideAction;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 客户端 → 服务端：请求滑铲跳。
 *
 * <p>重复调用安全：{@link SlideAction#trySlideJump} 幂等。
 */
public record SlideJumpPacket() implements CustomPacketPayload {

    public static final SlideJumpPacket INSTANCE = new SlideJumpPacket();

    public static final Type<SlideJumpPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "slide_jump"));

    public static final StreamCodec<ByteBuf, SlideJumpPacket> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SlideJumpPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            SlideAction.INSTANCE.trySlideJump(player);
        });
    }
}