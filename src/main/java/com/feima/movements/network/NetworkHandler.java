package com.feima.movements.network;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.PeekAction;
import com.feima.movements.action.SlideAction;
import com.feima.movements.action.StaminaTracker;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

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
    private static final int PROTOCOL = 11;

    private static final AtomicLong SLIDE_BROADCAST_SEQ = new AtomicLong();

    public static final SimpleChannel CHANNEL = ChannelBuilder
            .named(new ResourceLocation(FeimaMoveMod.MODID, "main"))
            .clientAcceptedVersions(
                    net.minecraftforge.network.Channel.VersionTest.ACCEPT_MISSING
                            .or(net.minecraftforge.network.Channel.VersionTest.ACCEPT_VANILLA)
                            .or(net.minecraftforge.network.Channel.VersionTest.exact(PROTOCOL)))
            .serverAcceptedVersions(
                    net.minecraftforge.network.Channel.VersionTest.ACCEPT_MISSING
                            .or(net.minecraftforge.network.Channel.VersionTest.ACCEPT_VANILLA)
                            .or(net.minecraftforge.network.Channel.VersionTest.exact(PROTOCOL)))
            .networkProtocolVersion(PROTOCOL)
            .simpleChannel();

    public static void register() {
        int id = 0;

        CHANNEL.messageBuilder(SlidePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SlidePacket::encode).decoder(SlidePacket::decode)
                .consumerNetworkThread(SlidePacket::handle).add();
        CHANNEL.messageBuilder(SlideHoldPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SlideHoldPacket::encode).decoder(SlideHoldPacket::decode)
                .consumerNetworkThread(SlideHoldPacket::handle).add();
        CHANNEL.messageBuilder(SlideStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SlideStatePacket::encode).decoder(SlideStatePacket::decode)
                .consumerNetworkThread(SlideStatePacket::handle).add();
        CHANNEL.messageBuilder(SlideJumpPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SlideJumpPacket::encode).decoder(SlideJumpPacket::decode)
                .consumerNetworkThread(SlideJumpPacket::handle).add();
        CHANNEL.messageBuilder(ProneSetPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ProneSetPacket::encode).decoder(ProneSetPacket::decode)
                .consumerNetworkThread(ProneSetPacket::handle).add();
        CHANNEL.messageBuilder(ProneHoldPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ProneHoldPacket::encode).decoder(ProneHoldPacket::decode)
                .consumerNetworkThread(ProneHoldPacket::handle).add();
        CHANNEL.messageBuilder(ProneStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ProneStatePacket::encode).decoder(ProneStatePacket::decode)
                .consumerNetworkThread(ProneStatePacket::handle).add();
        CHANNEL.messageBuilder(PeekSetPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PeekSetPacket::encode).decoder(PeekSetPacket::decode)
                .consumerNetworkThread(PeekSetPacket::handle).add();
        CHANNEL.messageBuilder(PeekStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PeekStatePacket::encode).decoder(PeekStatePacket::decode)
                .consumerNetworkThread(PeekStatePacket::handle).add();
        CHANNEL.messageBuilder(DivePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(DivePacket::encode).decoder(DivePacket::decode)
                .consumerNetworkThread(DivePacket::handle).add();
        CHANNEL.messageBuilder(DiveStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DiveStatePacket::encode).decoder(DiveStatePacket::decode)
                .consumerNetworkThread(DiveStatePacket::handle).add();
    }

    // C2S：客户端向服务端发送请求
    public static void sendSlide() {
        CHANNEL.send(new SlidePacket(), PacketDistributor.SERVER.noArg());
    }

    public static void sendSlideHold(boolean held) {
        CHANNEL.send(new SlideHoldPacket(held), PacketDistributor.SERVER.noArg());
    }

    public static void sendSlideJump() {
        CHANNEL.send(new SlideJumpPacket(), PacketDistributor.SERVER.noArg());
    }

    public static void sendProneSet(boolean prone) {
        CHANNEL.send(new ProneSetPacket(prone), PacketDistributor.SERVER.noArg());
    }

    public static void sendProneHold(boolean held) {
        CHANNEL.send(new ProneHoldPacket(held), PacketDistributor.SERVER.noArg());
    }

    public static void sendPeekSet(PeekAction.Dir dir) {
        CHANNEL.send(new PeekSetPacket(dir), PacketDistributor.SERVER.noArg());
    }

    public static void sendDive() {
        CHANNEL.send(new DivePacket(), PacketDistributor.SERVER.noArg());
    }

    // S2C：广播（TRACKING_ENTITY_AND_SELF）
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
                new SlideStatePacket(entity.getUUID(), sliding, stamina, speed, false, seq),
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(entity)
        );
    }

    public static void sendSlideReject(ServerPlayer player) {
        UUID id = player.getUUID();
        double stamina = StaminaTracker.INSTANCE.get(player);
        long seq = SLIDE_BROADCAST_SEQ.incrementAndGet();
        CHANNEL.send(
                new SlideStatePacket(id, false, stamina, 0.0D, true, seq),
                PacketDistributor.PLAYER.with(player)
        );
    }

    public static void broadcastProneState(Entity entity, boolean prone) {
        CHANNEL.send(
                new ProneStatePacket(entity.getUUID(), prone),
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(entity)
        );
    }

    public static void sendProneReject(ServerPlayer player) {
        CHANNEL.send(
                new ProneStatePacket(player.getUUID(), false),
                PacketDistributor.PLAYER.with(player)
        );
    }

    public static void broadcastPeekState(Entity entity, PeekAction.Dir dir) {
        double stamina = 0.0D;
        if (entity instanceof Player p) {
            stamina = StaminaTracker.INSTANCE.get(p);
        }
        CHANNEL.send(
                new PeekStatePacket(entity.getUUID(), dir, false, stamina),
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(entity)
        );
    }

    public static void sendPeekReject(ServerPlayer player) {
        double stamina = StaminaTracker.INSTANCE.get(player);
        CHANNEL.send(
                // 换向失败时旧方向可能仍合法，回传服务端实际值。
                new PeekStatePacket(player.getUUID(), PeekAction.INSTANCE.dir(player), true, stamina),
                PacketDistributor.PLAYER.with(player)
        );
    }

    public static void broadcastDiveState(Entity entity, boolean diving) {
        double stamina = 0.0D;
        if (entity instanceof Player p) {
            stamina = StaminaTracker.INSTANCE.get(p);
        }
        CHANNEL.send(
                new DiveStatePacket(entity.getUUID(), diving, false, stamina),
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(entity)
        );
    }

    public static void sendDiveReject(ServerPlayer player) {
        double stamina = StaminaTracker.INSTANCE.get(player);
        CHANNEL.send(
                new DiveStatePacket(player.getUUID(), false, true, stamina),
                PacketDistributor.PLAYER.with(player)
        );
    }

    // S2C：StartTracking 补发（单播给新追踪者）
    public static void sendSlideStateTo(ServerPlayer receiver, Player target) {
        double stamina = StaminaTracker.INSTANCE.get(target);
        double speed = SlideAction.INSTANCE.currentSpeed(target);
        long seq = SLIDE_BROADCAST_SEQ.incrementAndGet();
        CHANNEL.send(
                new SlideStatePacket(target.getUUID(), true, stamina, speed, false, seq),
                PacketDistributor.PLAYER.with(receiver)
        );
    }

    public static void sendProneStateTo(ServerPlayer receiver, Player target) {
        CHANNEL.send(
                new ProneStatePacket(target.getUUID(), true),
                PacketDistributor.PLAYER.with(receiver)
        );
    }

    public static void sendPeekStateTo(ServerPlayer receiver, Player target) {
        PeekAction.Dir dir = PeekAction.INSTANCE.dir(target);
        if (dir == PeekAction.Dir.NONE) return;
        double stamina = StaminaTracker.INSTANCE.get(target);
        CHANNEL.send(
                new PeekStatePacket(target.getUUID(), dir, false, stamina),
                PacketDistributor.PLAYER.with(receiver)
        );
    }

    public static void sendDiveStateTo(ServerPlayer receiver, Player target) {
        double stamina = StaminaTracker.INSTANCE.get(target);
        CHANNEL.send(
                new DiveStatePacket(target.getUUID(), true, false, stamina),
                PacketDistributor.PLAYER.with(receiver)
        );
    }
}