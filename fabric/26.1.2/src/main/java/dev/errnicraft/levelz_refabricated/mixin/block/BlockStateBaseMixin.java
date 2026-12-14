package dev.errnicraft.levelz_refabricated.mixin.block;

import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {

    @Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
    private void levelz$lockedBlockIsUnbreakable(Player player, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (player == null) {
            return;
        }
        BlockState state = (BlockState) (Object) this;
        if (((LevelManagerAccess) player).getLevelManager().isBlockBreakingLocked(state)) {
            cir.setReturnValue(0.0F);
        }
    }
}
