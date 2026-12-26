package com.feima.movements.mixin;

import com.feima.movements.action.PeekAction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 探头时锁定身体旋转，抑制原版横向移动产生的视觉倾斜。
 *
 * <p><b>为什么只挂在 client</b>：
 * <ul>
 *   <li>{@code yBodyRot} <b>不走网络同步</b>——服务端只发
 *       {@code ClientboundRotateHeadPacket} 同步 {@code yHeadRot}；</li>
 *   <li>远端玩家的 {@code yBodyRot} 由<b>每个客户端本地</b>在 tick 时
 *       通过 {@code LivingEntity.tickHeadTurn} 算出，渲染时读的就是
 *       这份本地值；</li>
 *   <li>因此服务端 tick 里把 {@code yBodyRot = yHeadRot} 不会被同步出去，
 *       对「其它玩家看到探头倾斜且不歪」没有任何贡献，反而让服务端
 *       任何读 {@code yBodyRot} 的逻辑（感知类 / 载具 / 反作弊）看到
 *       被锁的状态。</li>
 * </ul>
 *
 * <p>挂到 client 之后：每个客户端在 tick 自己及远端玩家时都会锁住
 * {@code yBodyRot}，第一人称本地玩家与第三人称远端渲染都正确；
 * 「其它玩家看到探头倾斜、且倾斜轴始终跟随头朝向」的效果不变。
 *
 * <p>用 {@link PeekAction#isPeekActive}（而非 isPeeking），
 * 保证收回过渡期间也保持锁定，避免过渡中突然解锁产生的抖动。
 */
@Mixin(LivingEntity.class)
public abstract class PeekBodyRotMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void fmm$lockBodyRotWhilePeeking(CallbackInfo ci) {
        // 1. 只处理玩家
        if (!((Object) this instanceof Player player)) return;
        // 2. 只在探头（含收回过渡）时生效
        if (!PeekAction.INSTANCE.isPeekActive(player)) return;

        // 3. 强制身体旋转跟随头部，消除横向移动的倾斜。
        //    注意 O 用上一 tick 的头旋转，否则渲染插值 lerp(partial, O, cur) 会失效。
        player.yBodyRotO = player.yHeadRotO;
        player.yBodyRot  = player.yHeadRot;
    }
}