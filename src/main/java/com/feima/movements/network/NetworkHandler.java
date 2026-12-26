package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.action.StaminaTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 网络层入口。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>Forge 的 {@code SimpleChannel} + {@code NetworkRegistry.newSimpleChannel}
 *       被完全移除。改用 {@code RegisterPayloadHandlersEvent} +
 *       {@code PayloadRegistrar}（mod bus 事件）。</li>
 *   <li>每个包类是独立的 {@code CustomPacketPayload} record，
 *       自带 {@code StreamCodec}；不再由本类集中编解码。</li>
 *   <li>本类对外暴露的 {@code sendXxx / broadcastXxx} 方法签名与 Forge 版
 *       完全一致，调用方（action 类、input handler 等）<b>无需修改</b>。</li>
 *   <li>协议版本号从 "11" 提升到 "12"（NeoForge 1.21.1 全新协议栈，
 *       与旧 1.20 客户端不互通）。</li>
 * </ul>
 */
public final class NetworkHandler {

    private NetworkHandler() {}

    /**
     * 协议版本。NeoForge 1.21.1 用这个字符串做 payload 匹配：
     * 客户端与服务端不一致时直接断连，而不是静默丢弃包。
     */
    private static final String PROTOCOL = "12";

    private static final AtomicLong SLIDE_BROADCAST_SEQ = new AtomicLong();

    /**
     * 在 mod bus 上监听 {@link RegisterPayloadHandlersEvent} 注册全部 payload。
     * 由 {@code FeimaMoveMod} 构造函数调用 {@code modEventBus.addListener(...)}。
     */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);

        // ---- C2S ----
        registrar.playToServer(SlidePacket.TYPE,      SlidePacket.STREAM_CODEC,      SlidePacket::handle);
        registrar.playToServer(SlideHoldPacket.TYPE,  SlideHoldPacket.STREAM_CODEC,  SlideHoldPacket::handle);
        registrar.playToServer(SlideJumpPacket.TYPE,  SlideJumpPacket.STREAM_CODEC,  SlideJumpPacket::handle);
        registrar.playToServer(ProneSetPacket.TYPE,   ProneSetPacket.STREAM_CODEC,   ProneSetPacket::handle);
        registrar.playToServer(ProneHoldPacket.TYPE,  ProneHoldPacket.STREAM_CODEC,  ProneHoldPacket::handle);
        registrar.playToServer(PeekSetPacket.TYPE,    PeekSetPacket.STREAM_CODEC,    PeekSetPacket::handle);
        registrar.playToServer(DivePacket.TYPE,       DivePacket.STREAM_CODEC,       DivePacket::handle);

        // ---- S2C ----
        registrar.playToClient(SlideStatePacket.TYPE, SlideStatePacket.STREAM_CODEC, SlideStatePacket::handle);
        registrar.playToClient(ProneStatePacket.TYPE, ProneStatePacket.STREAM_CODEC, ProneStatePacket::handle);
        registrar.playToClient(PeekStatePacket.TYPE,  PeekStatePacket.STREAM_CODEC,  PeekStatePacket::handle);
        registrar.playToClient(DiveStatePacket.TYPE,  DiveStatePacket.STREAM_CODEC,  DiveStatePacket::handle);
    }

    // ============================================================
    // C2S
    // ============================================================
    public static void sendSlide() {
        PacketDistributor.sendToServer(new SlidePacket());
    }

    public static void sendSlideHold(boolean held) {
        PacketDistributor.sendToServer(new SlideHoldPacket(held));
    }

    public static void sendSlideJump() {
        PacketDistributor.sendToServer(new SlideJumpPacket());
    }

    public static void sendProneSet(boolean prone) {
        PacketDistributor.sendToServer(new ProneSetPacket(prone));
    }

    public static void sendProneHold(boolean held) {
        PacketDistributor.sendToServer(new ProneHoldPacket(held));
    }

    public static void sendPeekSet(PeekAction.Dir dir) {
        PacketDistributor.sendToServer(new PeekSetPacket(dir));
    }

    public static void sendDive() {
        PacketDistributor.sendToServer(new DivePacket());
    }

    // ============================================================
    // S2C：广播（等价旧 TRACKING_ENTITY_AND_SELF）
    // ============================================================
    public static void broadcastSlideState(Entity entity, boolean sliding) {
        double stamina = 0.0D;
        double speed = 0.0D;
        if (entity instanceof Player p) {
            stamina = StaminaTracker.INSTANCE.get(p);
            if (sliding) {
                speed = SlideAction.INSTANCE.currentSpeed(p);
            }
        }
        long seq = SLIDE_BROADCAST_SEQ.incrementAndGet();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                entity,
                new SlideStatePacket(entity.getUUID(), sliding, stamina, speed, false, seq)
        );
    }

    public static void sendSlideReject(ServerPlayer player) {
        UUID id = player.getUUID();
        double stamina = StaminaTracker.INSTANCE.get(player);
        long seq = SLIDE_BROADCAST_SEQ.incrementAndGet();
        PacketDistributor.sendToPlayer(
                player,
                new SlideStatePacket(id, false, stamina, 0.0D, true, seq)
        );
    }

    public static void broadcastProneState(Entity entity, boolean prone) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                entity,
                new ProneStatePacket(entity.getUUID(), prone)
        );
    }

    public static void sendProneReject(ServerPlayer player) {
        PacketDistributor.sendToPlayer(
                player,
                new ProneStatePacket(player.getUUID(), false)
        );
    }

    public static void broadcastPeekState(Entity entity, PeekAction.Dir dir) {
        double stamina = 0.0D;
        if (entity instanceof Player p) {
            stamina = StaminaTracker.INSTANCE.get(p);
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                entity,
                new PeekStatePacket(entity.getUUID(), dir, false, stamina)
        );
    }

    public static void sendPeekReject(ServerPlayer player) {
        double stamina = StaminaTracker.INSTANCE.get(player);
        PacketDistributor.sendToPlayer(
                player,
                new PeekStatePacket(player.getUUID(), PeekAction.Dir.NONE, true, stamina)
        );
    }

    public static void broadcastDiveState(Entity entity, boolean diving) {
        double stamina = 0.0D;
        if (entity instanceof Player p) {
            stamina = StaminaTracker.INSTANCE.get(p);
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                entity,
                new DiveStatePacket(entity.getUUID(), diving, false, stamina)
        );
    }

    public static void sendDiveReject(ServerPlayer player) {
        double stamina = StaminaTracker.INSTANCE.get(player);
        PacketDistributor.sendToPlayer(
                player,
                new DiveStatePacket(player.getUUID(), false, true, stamina)
        );
    }

    // ============================================================
    // S2C：StartTracking 补发（单播给新追踪者）
    // ============================================================
    public static void sendSlideStateTo(ServerPlayer receiver, Player target) {
        double stamina = StaminaTracker.INSTANCE.get(target);
        double speed = SlideAction.INSTANCE.currentSpeed(target);
        long seq = SLIDE_BROADCAST_SEQ.incrementAndGet();
        PacketDistributor.sendToPlayer(
                receiver,
                new SlideStatePacket(target.getUUID(), true, stamina, speed, false, seq)
        );
    }

    public static void sendProneStateTo(ServerPlayer receiver, Player target) {
        PacketDistributor.sendToPlayer(
                receiver,
                new ProneStatePacket(target.getUUID(), true)
        );
    }

    public static void sendPeekStateTo(ServerPlayer receiver, Player target) {
        PeekAction.Dir dir = PeekAction.INSTANCE.dir(target);
        if (dir == PeekAction.Dir.NONE) return;
        double stamina = StaminaTracker.INSTANCE.get(target);
        PacketDistributor.sendToPlayer(
                receiver,
                new PeekStatePacket(target.getUUID(), dir, false, stamina)
        );
    }

    public static void sendDiveStateTo(ServerPlayer receiver, Player target) {
        double stamina = StaminaTracker.INSTANCE.get(target);
        PacketDistributor.sendToPlayer(
                receiver,
                new DiveStatePacket(target.getUUID(), true, false, stamina)
        );
    }
}