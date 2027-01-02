package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.action.StaminaTracker;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public final class NetworkHandler {

    private NetworkHandler() {}

    /**
     * 协议版本：
     *   - 5 → 6：DiveStatePacket 增加 fromAir 字段
     *   - 6 → 7：SlideStatePacket 增加 seq 字段
     *   - 7 → 8：移除空中飞扑，DiveStatePacket 删除 fromAir 字段
     *   - 8 → 9：DiveStatePacket / PeekStatePacket 增加 stamina 字段
     *   - 9 → 10：新增 StartTracking 补发（协议格式不变，但语义扩展）
     *   - 10 → 11：新增长按滑铲 / 长按趴下输入包
     */
    private static final String PROTOCOL = "11";

    private static final AtomicLong SLIDE_BROADCAST_SEQ = new AtomicLong();

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(FeimaMoveMod.MODID, "main"),
            () -> PROTOCOL,
            NetworkRegistry.acceptMissingOr(PROTOCOL::equals),
            NetworkRegistry.acceptMissingOr(PROTOCOL::equals)
    );

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, SlidePacket.class,
                SlidePacket::encode, SlidePacket::decode, SlidePacket::handle);
        CHANNEL.registerMessage(id++, SlideHoldPacket.class,
                SlideHoldPacket::encode, SlideHoldPacket::decode, SlideHoldPacket::handle);
        CHANNEL.registerMessage(id++, SlideStatePacket.class,
                SlideStatePacket::encode, SlideStatePacket::decode, SlideStatePacket::handle);
        CHANNEL.registerMessage(id++, SlideJumpPacket.class,
                SlideJumpPacket::encode, SlideJumpPacket::decode, SlideJumpPacket::handle);
        CHANNEL.registerMessage(id++, ProneSetPacket.class,
                ProneSetPacket::encode, ProneSetPacket::decode, ProneSetPacket::handle);
        CHANNEL.registerMessage(id++, ProneHoldPacket.class,
                ProneHoldPacket::encode, ProneHoldPacket::decode, ProneHoldPacket::handle);
        CHANNEL.registerMessage(id++, ProneStatePacket.class,
                ProneStatePacket::encode, ProneStatePacket::decode, ProneStatePacket::handle);
        CHANNEL.registerMessage(id++, PeekSetPacket.class,
                PeekSetPacket::encode, PeekSetPacket::decode, PeekSetPacket::handle);
        CHANNEL.registerMessage(id++, PeekStatePacket.class,
                PeekStatePacket::encode, PeekStatePacket::decode, PeekStatePacket::handle);
        CHANNEL.registerMessage(id++, DivePacket.class,
                DivePacket::encode, DivePacket::decode, DivePacket::handle);
        CHANNEL.registerMessage(id++, DiveStatePacket.class,
                DiveStatePacket::encode, DiveStatePacket::decode, DiveStatePacket::handle);
    }

    // ============================================================
    // C2S
    // ============================================================
    public static void sendSlide() {
        CHANNEL.sendToServer(new SlidePacket());
    }

    public static void sendSlideHold(boolean held) {
        CHANNEL.sendToServer(new SlideHoldPacket(held));
    }

    public static void sendSlideJump() {
        CHANNEL.sendToServer(new SlideJumpPacket());
    }

    public static void sendProneSet(boolean prone) {
        CHANNEL.sendToServer(new ProneSetPacket(prone));
    }

    public static void sendProneHold(boolean held) {
        CHANNEL.sendToServer(new ProneHoldPacket(held));
    }

    public static void sendPeekSet(PeekAction.Dir dir) {
        CHANNEL.sendToServer(new PeekSetPacket(dir));
    }

    public static void sendDive() {
        CHANNEL.sendToServer(new DivePacket());
    }

    // ============================================================
    // S2C：广播（TRACKING_ENTITY_AND_SELF）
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
        CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity),
                new SlideStatePacket(entity.getUUID(), sliding, stamina, speed, false, seq)
        );
    }

    public static void sendSlideReject(ServerPlayer player) {
        UUID id = player.getUUID();
        double stamina = StaminaTracker.INSTANCE.get(player);
        long seq = SLIDE_BROADCAST_SEQ.incrementAndGet();
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new SlideStatePacket(id, false, stamina, 0.0D, true, seq)
        );
    }

    public static void broadcastProneState(Entity entity, boolean prone) {
        CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity),
                new ProneStatePacket(entity.getUUID(), prone)
        );
    }

    public static void sendProneReject(ServerPlayer player) {
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ProneStatePacket(player.getUUID(), false)
        );
    }

    public static void broadcastPeekState(Entity entity, PeekAction.Dir dir) {
        double stamina = 0.0D;
        if (entity instanceof Player p) {
            stamina = StaminaTracker.INSTANCE.get(p);
        }
        CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity),
                new PeekStatePacket(entity.getUUID(), dir, false, stamina)
        );
    }

    public static void sendPeekReject(ServerPlayer player) {
        double stamina = StaminaTracker.INSTANCE.get(player);
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                // 换向失败时旧方向可能仍合法，回传服务端实际值。
                new PeekStatePacket(player.getUUID(), PeekAction.INSTANCE.dir(player), true, stamina)
        );
    }

    public static void broadcastDiveState(Entity entity, boolean diving) {
        double stamina = 0.0D;
        if (entity instanceof Player p) {
            stamina = StaminaTracker.INSTANCE.get(p);
        }
        CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity),
                new DiveStatePacket(entity.getUUID(), diving, false, stamina)
        );
    }

    public static void sendDiveReject(ServerPlayer player) {
        double stamina = StaminaTracker.INSTANCE.get(player);
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new DiveStatePacket(player.getUUID(), false, true, stamina)
        );
    }

    // ============================================================
    // S2C：StartTracking 补发（单播给新追踪者）
    //
    // 广播类包只发给「当前正在追踪」的客户端。新进入视距的客户端不会
    // 收到「当前已激活」的状态，会看到已探头 / 已趴下 / 已飞扑的玩家
    // 缺失效果，直到目标切换状态。以下四个方法由 ServerTrackingHandler
    // 在 PlayerEvent.StartTracking 时调用，消除这个窗口。
    // ============================================================

    public static void sendSlideStateTo(ServerPlayer receiver, Player target) {
        double stamina = StaminaTracker.INSTANCE.get(target);
        double speed = SlideAction.INSTANCE.currentSpeed(target);
        long seq = SLIDE_BROADCAST_SEQ.incrementAndGet();
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> receiver),
                new SlideStatePacket(target.getUUID(), true, stamina, speed, false, seq)
        );
    }

    public static void sendProneStateTo(ServerPlayer receiver, Player target) {
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> receiver),
                new ProneStatePacket(target.getUUID(), true)
        );
    }

    public static void sendPeekStateTo(ServerPlayer receiver, Player target) {
        PeekAction.Dir dir = PeekAction.INSTANCE.dir(target);
        if (dir == PeekAction.Dir.NONE) return;
        double stamina = StaminaTracker.INSTANCE.get(target);
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> receiver),
                new PeekStatePacket(target.getUUID(), dir, false, stamina)
        );
    }

    public static void sendDiveStateTo(ServerPlayer receiver, Player target) {
        double stamina = StaminaTracker.INSTANCE.get(target);
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> receiver),
                new DiveStatePacket(target.getUUID(), true, false, stamina)
        );
    }
}
