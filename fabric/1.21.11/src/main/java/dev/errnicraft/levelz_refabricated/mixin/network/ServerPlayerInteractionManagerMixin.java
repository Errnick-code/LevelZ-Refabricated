package dev.errnicraft.levelz_refabricated.mixin.network;

import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerInteractionManagerMixin {

    @Shadow
    protected ServerLevel level;

    @Shadow
    @Final
    protected ServerPlayer player;

    @Shadow
    private boolean isDestroyingBlock;

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void levelz$cancelLockedBreakAction(BlockPos pos, ServerboundPlayerActionPacket.Action action, Direction direction, int maxY, int sequence, CallbackInfo ci) {
        if (action != ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK && action != ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK) {
            return;
        }
        BlockState state = this.level.getBlockState(pos);
        if (state.isAir()) {
            return;
        }
        LevelManager levelManager = ((LevelManagerAccess) this.player).getLevelManager();
        if (!levelManager.isBlockBreakingLocked(state)) {
            return;
        }
        this.isDestroyingBlock = false;
        this.level.destroyBlockProgress(this.player.getId(), pos, -1);
        this.player.connection.send(new ClientboundBlockUpdatePacket(pos, state));
        ci.cancel();
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void levelz$rejectLockedBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        BlockState state = this.level.getBlockState(pos);
        if (state.isAir()) {
            return;
        }
        LevelManager levelManager = ((LevelManagerAccess) this.player).getLevelManager();
        if (!levelManager.isBlockBreakingLocked(state)) {
            return;
        }
        this.level.destroyBlockProgress(this.player.getId(), pos, -1);
        this.player.connection.send(new ClientboundBlockUpdatePacket(pos, state));
        cir.setReturnValue(false);
    }
}
