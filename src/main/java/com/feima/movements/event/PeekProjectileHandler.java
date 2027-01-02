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
public final class PeekProjectileHandler {
    private PeekProjectileHandler() {}

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        // TaCZ 子弹同样继承 Projectile。只处理新发射的弹体，读档或换维度不能再次横移。
        if (event.getLevel().isClientSide || event.loadedFromDisk()) return;
        if (!(event.getEntity() instanceof Projectile shot) || shot.tickCount != 0) return;
        if (!(shot.getOwner() instanceof Player player)) return;
        var peek = PeekAction.INSTANCE;
        double offset = peek.targetOffset(player);
        if (offset == 0) return;
        Vec3 pos = shot.position();
        double distance = offset * MoveConfig.INSTANCE.peekFirstPersonCameraMultiplier.get();
        shot.setPos(pos.add(peek.clippedCameraShift(player, pos, distance, 1F)));
    }
}
