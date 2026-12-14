package dev.errnicraft.levelz_refabricated.mixin.block;

import dev.errnicraft.levelz_refabricated.access.MobEntityAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerMixin {

    @Redirect(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"
            )
    )
    private boolean levelz$tryAddFreshEntityWithPassengers(ServerLevel level, Entity entity) {
        markSpawnerMob(entity);
        return level.tryAddFreshEntityWithPassengers(entity);
    }

    private static void markSpawnerMob(Entity entity) {
        if (entity instanceof Mob mob) {
            ((MobEntityAccess) mob).setSpawnerMob(true);
        }
        for (Entity passenger : entity.getPassengers()) {
            markSpawnerMob(passenger);
        }
    }
}
