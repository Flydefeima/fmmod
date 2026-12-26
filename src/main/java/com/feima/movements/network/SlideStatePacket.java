package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.SlideAction;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * 服务端 → 客户端：同步某个玩家的滑铲状态 + 权威耐力 + 权威初速 + 序号。
 *
 * <p>{@code sliding = true}：进入滑铲（speed 有效）。
 * <p>{@code sliding = false}：结束滑铲。
 * <p>{@code rejected = true}：本地玩家的请求被服务端拒绝，客户端应清理本地 CD。
 * <p>{@code seq}：服务端全局自增序号。客户端按玩家 UUID 记录 {@code lastSeq}，
 * 只接受严格更大的 seq。
 */
public record SlideStatePacket(
        UUID playerId,
        boolean sliding,
        double stamina,
        double speed,
        boolean rejected,
        long seq
) implements CustomPacketPayload {

    public static final Type<SlideStatePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "slide_state"));

    /**
     * UUID 编解码器。
     *
     * <p>1.21.1 的 {@link ByteBufCodecs} 没有内置 UUID 常量；{@code writeUUID} / {@code readUUID}
     * 定义在 {@link FriendlyByteBuf} 上，因此 codec 的 buffer 类型必须是
     * {@link FriendlyByteBuf}（不能是它的父类 {@code ByteBuf}）。
     */
    private static final StreamCodec<FriendlyByteBuf, UUID> UUID_CODEC =
            StreamCodec.of(
                    (buf, uuid) -> buf.writeUUID(uuid),
                    buf -> buf.readUUID()
            );

    public static final StreamCodec<FriendlyByteBuf, SlideStatePacket> STREAM_CODEC =
            StreamCodec.composite(
                    UUID_CODEC,             SlideStatePacket::playerId,
                    ByteBufCodecs.BOOL,     SlideStatePacket::sliding,
                    ByteBufCodecs.DOUBLE,   SlideStatePacket::stamina,
                    ByteBufCodecs.DOUBLE,   SlideStatePacket::speed,
                    ByteBufCodecs.BOOL,     SlideStatePacket::rejected,
                    ByteBufCodecs.VAR_LONG, SlideStatePacket::seq,
                    SlideStatePacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SlideStatePacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            handleClient(msg);
        });
    }

    private static void handleClient(SlideStatePacket msg) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;

        Player player = level.getPlayerByUUID(msg.playerId());
        if (player == null) return;

        SlideAction.INSTANCE.applyRemoteState(
                player, msg.sliding(), msg.stamina(), msg.speed(), msg.rejected(), msg.seq());
    }
}