package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.DiveAction;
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
 * 服务端 → 客户端：同步某个玩家的飞扑状态 + 权威耐力。
 *
 * <p><b>为什么要带 stamina</b>：飞扑的每 tick 耐力消耗由服务端与本地
 * 客户端各自独立执行，两者副本在临界值上会短暂偏差。当服务端耐力先
 * 归零、客户端仍 > 0 时，客户端会误判 {@code canDive} 通过 → 本地预测
 * → 服务端拒绝 → 客户端已飞出去一小段但无动画。
 */
public record DiveStatePacket(
        UUID playerId,
        boolean diving,
        boolean rejected,
        double stamina
) implements CustomPacketPayload {

    public static final Type<DiveStatePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FeimaMoveMod.MODID, "dive_state"));

    /** UUID 编解码器，与 SlideStatePacket 保持同一实现。 */
    private static final StreamCodec<FriendlyByteBuf, UUID> UUID_CODEC =
            StreamCodec.of(
                    (buf, uuid) -> buf.writeUUID(uuid),
                    buf -> buf.readUUID()
            );

    public static final StreamCodec<FriendlyByteBuf, DiveStatePacket> STREAM_CODEC =
            StreamCodec.composite(
                    UUID_CODEC,           DiveStatePacket::playerId,
                    ByteBufCodecs.BOOL,   DiveStatePacket::diving,
                    ByteBufCodecs.BOOL,   DiveStatePacket::rejected,
                    ByteBufCodecs.DOUBLE, DiveStatePacket::stamina,
                    DiveStatePacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DiveStatePacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            handleClient(msg);
        });
    }

    private static void handleClient(DiveStatePacket msg) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Player player = level.getPlayerByUUID(msg.playerId());
        if (player == null) return;

        // 本地玩家的耐力跟随权威值
        if (SlideClientHelper.isLocalPlayer(player)
                && MoveConfig.INSTANCE.staminaEnabled.get()) {
            StaminaTracker.INSTANCE.set(player, msg.stamina());
        }

        DiveAction.INSTANCE.applyRemoteState(player, msg.diving(), msg.rejected());
    }
}