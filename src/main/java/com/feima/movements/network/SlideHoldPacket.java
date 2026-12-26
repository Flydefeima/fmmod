package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.SlideAction;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 客户端 → 服务端：长按滑铲键的按下 / 松开状态。 */
public record SlideHoldPacket(boolean held) implements CustomPacketPayload {

    public static final Type<SlideHoldPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "slide_hold"));

    public static final StreamCodec<ByteBuf, SlideHoldPacket> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(SlideHoldPacket::new, SlideHoldPacket::held);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SlideHoldPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;

            if (!msg.held()) {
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
    }
}