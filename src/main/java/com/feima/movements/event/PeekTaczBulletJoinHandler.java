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
 * 拦截 TaCZ 子弹的生成位置。
 *
 * <p><b>NeoForge 1.21.1 迁移说明</b>：
 * <ul>
 *   <li>包路径替换；事件语义不变。</li>
 *   <li><b>TaCZ 类名核查</b>：1.21.1 NeoForge 版 TaCZ 的子弹类名预期仍为
 *       {@code com.tacz.guns.entity.EntityKineticBullet}。
 *       若 TaCZ 团队改了包路径，需同步修改 {@link #TACZ_BULLET_CLASS} 常量。</li>
 *   <li>无 TaCZ 依赖时：{@code instanceof Projectile} 检查会短路掉所有
 *       投射物，{@code TACZ_BULLET_CLASS.equals(...)} 恒为 false，
 *       无副作用。</li>
 * </ul>
 */
@EventBusSubscriber(modid = FeimaMoveMod.MODID)
public final class PeekTaczBulletJoinHandler {

    private PeekTaczBulletJoinHandler() {}

    private static final String TACZ_BULLET_CLASS =
            "com.tacz.guns.entity.EntityKineticBullet";

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        // 只在服务端修改实体位置，客户端交由 TaCZ 自动同步
        if (event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof Projectile projectile)) return;
        if (!TACZ_BULLET_CLASS.equals(projectile.getClass().getName())) return;
        if (!(projectile.getOwner() instanceof Player player)) return;
        if (!PeekAction.INSTANCE.isPeeking(player)) return;

        // 使用 smoothOffset 获取当前的实际位移量（与相机完全一致）
        // 必须乘上第一人称相机倍数，保证子弹出生点与你眼睛看到的准星重合
        double offset = PeekAction.INSTANCE.smoothOffset(player, 1.0F)
                      * MoveConfig.INSTANCE.peekFirstPersonCameraMultiplier.get();

        if (Math.abs(offset) < 1.0E-4) return;

        // 使用 bodyYaw 计算右向量，与 PeekEyeMixin / PeekCameraMixin 保持一致
        float bodyYaw = PeekAction.bodyYaw(player, 1.0F);
        Vec3 right = PeekAction.rightVector(bodyYaw);

        // 获取 TaCZ 计算出的原始出生点
        Vec3 pos = projectile.position();

        // 直接应用平移
        projectile.setPos(
                pos.x + right.x * offset,
                pos.y,
                pos.z + right.z * offset
        );
    }
}