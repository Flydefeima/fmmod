package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.PeekAction;
import com.feima.movements.config.MoveConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * 拦截原版投射物（弓箭、三叉戟、雪球、末影珍珠等）的生成位置。
 *
 * <p>原版在生成投射物时，直接用 {@code player.getX()} / {@code player.getZ()} 计算出生点，
 * 绕过了 {@code getEyePosition}。这里在服务端生成时手动将它们的出生点修正到探头位置，
 * 保证射击方向与你眼睛看到的准星一致。
 *
 * <p><b>注意</b>：此 Handler 会跳过 TaCZ 的子弹（{@code EntityKineticBullet}），
 * 因为 TaCZ 子弹由 {@link PeekTaczBulletJoinHandler} 单独处理。若两个都处理，
 * 会导致 TaCZ 子弹被位移两次而飞出屏幕。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>包路径替换：{@code EntityJoinLevelEvent} → {@code net.neoforged.neoforge.event.entity.EntityJoinLevelEvent}。</li>
 *   <li>事件语义不变：{@code getLevel()} / {@code getEntity()} 均保留。</li>
 *   <li><b>TaCZ 类名核查</b>：1.21.1 NeoForge 版 TaCZ 的子弹类名预期仍为
 *       {@code com.tacz.guns.entity.EntityKineticBullet}，但请务必在集成测试中确认。
 *       若 TaCZ 团队改了包路径（如 {@code com.tacz.guns_1_21_1.*}），
 *       需同步修改本类的 {@link #TACZ_BULLET_CLASS} 常量。</li>
 * </ul>
 */
@EventBusSubscriber(modid = FeimaMoveMod.MODID)
public final class PeekProjectileHandler {

    private PeekProjectileHandler() {}

    /** TaCZ 子弹类名，用于跳过重复处理。 */
    private static final String TACZ_BULLET_CLASS =
            "com.tacz.guns.entity.EntityKineticBullet";

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        // 只在服务端修改，客户端会自动同步
        if (event.getLevel().isClientSide) return;

        // 只处理投射物
        if (!(event.getEntity() instanceof Projectile projectile)) return;

        // 跳过 TaCZ 子弹，交给 PeekTaczBulletJoinHandler 处理
        if (TACZ_BULLET_CLASS.equals(projectile.getClass().getName())) return;

        // 只处理探头玩家射出的投射物
        if (!(projectile.getOwner() instanceof Player player)) return;
        if (!PeekAction.INSTANCE.isPeeking(player)) return;

        // 获取应用倍数后的偏移量（与第一人称相机完全一致）
        double offset = PeekAction.INSTANCE.smoothOffset(player, 1.0F)
                      * MoveConfig.INSTANCE.peekFirstPersonCameraMultiplier.get();
        if (Math.abs(offset) < 1.0E-4) return;

        // 使用 bodyYaw 计算右向量，与 PeekEyeMixin / PeekCameraMixin 保持一致
        float bodyYaw = PeekAction.bodyYaw(player, 1.0F);
        Vec3 right = PeekAction.rightVector(bodyYaw);

        // 获取投射物原始出生点
        Vec3 pos = projectile.position();

        // 应用平移
        projectile.setPos(
                pos.x + right.x * offset,
                pos.y,
                pos.z + right.z * offset
        );
    }
}