package dev.errnicraft.levelz_refabricated.mixin.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.init.ConfigInit;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(value = Minecraft.class, priority = 999)
public class MinecraftClientMixin {

    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Shadow
    @Nullable
    public ClientLevel level;

    @Inject(method = "continueAttack", at = @At("HEAD"))
    private void levelz$lockedMiningHint(boolean breaking, CallbackInfo info) {
        if (!breaking) {
            return;
        }
        if (isMiningLocked()) {
            showLockedMessage();
        }
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void doAttackMixin(CallbackInfoReturnable<Boolean> info) {
        if (ConfigInit.CONFIG.lockedHandUsage && isHeldItemLocked()) {
            showLockedMessage();
            info.setReturnValue(false);
        }
    }

    @Unique
    private long levelz$lastLockedMessage = 0L;

    @Unique
    private boolean isHeldItemLocked() {
        if (player == null || player.isCreative()) {
            return false;
        }
        Item item = player.getMainHandItem().getItem();
        if (item == null || item.equals(Items.AIR)) {
            return false;
        }
        LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
        return !levelManager.hasRequiredItemLevel(item);
    }

    @Unique
    private boolean isMiningLocked() {
        if (!ConfigInit.CONFIG.lockedHandUsage) {
            return false;
        }
        if (isHeldItemLocked()) {
            return true;
        }
        if (player != null && !player.isCreative() && level != null && hitResult instanceof BlockHitResult blockHit) {
            LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
            return !levelManager.hasRequiredMiningLevel(level.getBlockState(blockHit.getBlockPos()).getBlock());
        }
        return false;
    }

    @Unique
    private void showLockedMessage() {
        long now = System.currentTimeMillis();
        if (now - levelz$lastLockedMessage >= 1000L) {
            levelz$lastLockedMessage = now;
            player.displayClientMessage(Component.translatable("item.levelz.locked.tooltip").withStyle(ChatFormatting.RED), true);
        }
    }
}
