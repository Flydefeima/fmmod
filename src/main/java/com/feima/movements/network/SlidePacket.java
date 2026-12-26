package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.SlideAction;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 客户端 → 服务端：请求触发滑铲 */
public record SlidePacket() implements CustomPacketPayload {

    public static final SlidePacket INSTANCE = new SlidePacket();

    public static final Type<SlidePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "slide"));

    public static final StreamCodec<ByteBuf, SlidePacket> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SlidePacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;

            // 已经在滑铲：不重复启动，也不发拒绝
            if (SlideAction.INSTANCE.isSliding(player)) return;

            // 广播由 SlideAction.commitStart 内部负责，与 DiveAction 统一。
            // 这里只处理拒绝路径。
            if (!SlideAction.INSTANCE.tryStart(player)) {
                NetworkHandler.sendSlideReject(player);
            }
        });
    }
}