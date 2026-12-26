package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.StaminaTracker;
import com.feima.movements.client.SlideClientHelper;
import com.feima.movements.config.MoveConfig;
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
 * 服务端 → 客户端：同步某个玩家的探头方向 + 权威耐力。
 *
 * <p><b>为什么要带 stamina</b>：探头每 tick 消耗耐力，服务端先耗尽
 * 时会广播 {@code dir = NONE}；但客户端本地耐力若仍 > 0，下一次 tick
 * 会重新 {@code trySet} 并发请求，被服务端拒绝后再清零，形成
 * 「伸出 → 收回 → 再伸出」的每 tick 抽搐。
 */
public record PeekStatePacket(
        UUID playerId,
        PeekAction.Dir dir,
        boolean rejected,
        double stamina
) implements CustomPacketPayload {

    public static final Type<PeekStatePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "peek_state"));

    /** UUID 编解码器，与 SlideStatePacket 保持同一实现。 */
    private static final StreamCodec<FriendlyByteBuf, UUID> UUID_CODEC =
            StreamCodec.of(
                    (buf, uuid) -> buf.writeUUID(uuid),
                    buf -> buf.readUUID()
            );

    public static final StreamCodec<FriendlyByteBuf, PeekStatePacket> STREAM_CODEC =
            StreamCodec.composite(
                    UUID_CODEC,              PeekStatePacket::playerId,
                    PeekSetPacket.DIR_CODEC, PeekStatePacket::dir,
                    ByteBufCodecs.BOOL,      PeekStatePacket::rejected,
                    ByteBufCodecs.DOUBLE,    PeekStatePacket::stamina,
                    PeekStatePacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PeekStatePacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            handleClient(msg);
        });
    }

    private static void handleClient(PeekStatePacket msg) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Player player = level.getPlayerByUUID(msg.playerId());
        if (player == null) return;

        // 本地玩家的耐力跟随权威值
        if (SlideClientHelper.isLocalPlayer(player)
                && MoveConfig.INSTANCE.staminaEnabled.get()) {
            StaminaTracker.INSTANCE.set(player, msg.stamina());
        }

        PeekAction.INSTANCE.applyRemoteState(player, msg.dir());
    }
}