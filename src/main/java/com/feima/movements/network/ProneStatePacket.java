package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.ProneAction;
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

/** 服务端 → 客户端：同步某个玩家的趴下状态。 */
public record ProneStatePacket(UUID playerId, boolean prone) implements CustomPacketPayload {

    public static final Type<ProneStatePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "prone_state"));

    /** UUID 编解码器，与 SlideStatePacket 保持同一实现。 */
    private static final StreamCodec<FriendlyByteBuf, UUID> UUID_CODEC =
            StreamCodec.of(
                    (buf, uuid) -> buf.writeUUID(uuid),
                    buf -> buf.readUUID()
            );

    public static final StreamCodec<FriendlyByteBuf, ProneStatePacket> STREAM_CODEC =
            StreamCodec.composite(
                    UUID_CODEC,         ProneStatePacket::playerId,
                    ByteBufCodecs.BOOL, ProneStatePacket::prone,
                    ProneStatePacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ProneStatePacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            handleClient(msg);
        });
    }

    private static void handleClient(ProneStatePacket msg) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Player player = level.getPlayerByUUID(msg.playerId());
        if (player == null) return;
        ProneAction.INSTANCE.applyRemoteState(player, msg.prone());
    }
}