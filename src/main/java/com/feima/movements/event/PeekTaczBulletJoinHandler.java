package com.feima.movements.event;

import com.feima.movements.FeimaMoveMod;
import com.feima.movements.action.PeekAction;
import com.feima.movements.config.MoveConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FeimaMoveMod.MODID)
public final class PeekTaczBulletJoinHandler {

    private PeekTaczBulletJoinHandler() {}

    private static final String TACZ_BULLET_CLASS =
            "com.tacz.guns.entity.EntityKineticBullet";

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        // 只在服务端修改实体位置，客户端交由 TauCZ 自动同步
        if (event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof Projectile projectile)) return;
        if (!TACZ_BULLET_CLASS.equals(projectile.getClass().getName())) return;
        if (!(projectile.getOwner() instanceof Player player)) return;
        if (!PeekAction.INSTANCE.isPeeking(player)) return;

        // 1. 使用 smoothOffset 获取当前的实际位移量（与相机完全一致）
        // 2. 必须乘上第一人称相机倍数，保证子弹出生点与你眼睛看到的准星重合
        double offset = PeekAction.INSTANCE.smoothOffset(player, 1.0F) 
                      * MoveConfig.INSTANCE.peekFirstPersonCameraMultiplier.get();
        
        if (Math.abs(offset) < 1.0E-4) return;

        // 3. 关键修复：必须使用 bodyYaw 计算右向量，与 PeekEyeMixin / PeekCameraMixin 保持一致！
        // 之前用 yHeadRot 会导致转头时子弹偏向，导致散布变样。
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