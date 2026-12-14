package dev.errnicraft.levelz_refabricated.mixin.misc;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {

    @WrapOperation(
            method = "runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;accept(Lnet/minecraft/core/Holder;ILnet/minecraft/world/item/enchantment/EnchantedItemInUse;)V"
            )
    )
    private static void player_level_skills$filterEnchantmentEffects(
            EnchantmentHelper.EnchantmentInSlotVisitor instance,
            Holder<Enchantment> enchantment,
            int level,
            EnchantedItemInUse context,
            Operation<Void> original
    ) {
        LivingEntity owner = context.owner();

        if (owner instanceof Player playerEntity && (!playerEntity.isCreative())) {
            LevelManager levelManager = ((LevelManagerAccess) playerEntity).getLevelManager();

            if (!levelManager.hasRequiredEnchantmentLevel(enchantment, level)) {
                return;
            }
        }

        original.call(instance, enchantment, level, context);
    }

    @WrapOperation(
            method = "runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentVisitor;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentVisitor;accept(Lnet/minecraft/core/Holder;I)V")
    )
    private static void player_level_skills$filterEnchantmentEffect(
            EnchantmentHelper.EnchantmentVisitor instance,
            Holder<Enchantment> enchantment,
            int level,
            Operation<Void> original
    ) {
        ServerPlayer player = LevelManager.CURRENT_ATTACKER.get();

        if (player != null && (!player.isCreative())) {
            LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
            if (!levelManager.hasRequiredEnchantmentLevel(enchantment, level)) {
                return;
            }
        }

        original.call(instance, enchantment, level);
    }

    @Inject(method = "forEachModifier(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V", at = @At("HEAD"), cancellable = true)
    private static void player_level_skills$applyAttributeModifiers(
            ItemStack stack, EquipmentSlot slot, BiConsumer<Holder<Attribute>, AttributeModifier> attributeModifierConsumer, CallbackInfo ci
    ) {

        ServerPlayer player = LevelManager.CURRENT_MINER.get();
        if (player == null) return;
        if (player.isCreative()) return;

        LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();

        for (var entry : stack.getEnchantments().entrySet()) {
            Holder<Enchantment> enchant = entry.getKey();
            int level = entry.getIntValue();

            if (!levelManager.hasRequiredEnchantmentLevel(enchant, level)) {

                ci.cancel();
                return;
            }
        }
    }

    @Inject(method = "modifyDamage", at = @At("RETURN"), cancellable = true)
    private static void player_level_skills$filterSpearDamage(
            ServerLevel world,
            ItemStack stack,
            Entity target,
            DamageSource damageSource,
            float baseDamage,
            CallbackInfoReturnable<Float> cir
    ) {

        if (damageSource.getEntity() instanceof ServerPlayer player && (!player.isCreative())) {
            LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
            float extraDamage = cir.getReturnValue() - baseDamage;

            if (extraDamage > 0) {

                for (var entry : stack.getEnchantments().entrySet()) {
                    Holder<Enchantment> enchant = entry.getKey();
                    int level = entry.getIntValue();

                    if (!levelManager.hasRequiredEnchantmentLevel(enchant, level)) {

                        cir.setReturnValue(baseDamage);
                        return;
                    }
                }
            }
        }
    }

    @Inject(method = "modifyKnockback", at = @At("RETURN"), cancellable = true)
    private static void player_level_skills$cancelKnockback(ServerLevel world, ItemStack stack, Entity target, DamageSource damageSource, float baseKnockback, CallbackInfoReturnable<Float> cir) {
        if (damageSource.getEntity() instanceof ServerPlayer player && (!player.isCreative())) {
            LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
            var knockbackEntry = player.registryAccess() .lookupOrThrow(Registries.ENCHANTMENT) .get(Enchantments.PUNCH.identifier()) .orElse(null);
            int level = EnchantmentHelper.getItemEnchantmentLevel(knockbackEntry, stack);
            if (level > 0 && !levelManager.hasRequiredEnchantmentLevel(knockbackEntry, level)) {

                cir.setReturnValue(baseKnockback);
            }
        }
    }

    @Inject(
            method = "doPostAttackEffectsWithItemSource(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void player_level_skills$blockRestrictedWeaponUse(
            ServerLevel world,
            Entity target,
            DamageSource damageSource,
            ItemStack weapon,
            CallbackInfo ci
    ) {
        if (weapon == null || weapon.isEmpty()) {
            return;
        }

        if (!(damageSource.getEntity() instanceof Player playerEntity)) {
            return;
        }
        if (playerEntity.isCreative()) {
            return;
        }

        LevelManager levelManager = ((LevelManagerAccess) playerEntity).getLevelManager();

        if (!levelManager.hasRequiredItemLevel(weapon.getItem())) {
            ci.cancel();
        }
    }

    @Inject(method = "getTridentSpinAttackStrength", at = @At("HEAD"), cancellable = true)
    private static void player_level_skills$filterRiptideImpulse(ItemStack stack, LivingEntity user, CallbackInfoReturnable<Float> ci) {

        if (!(user instanceof net.minecraft.world.entity.player.Player player)) {
            return;
        }
        if (player.isCreative()) {
            return;
        }

        LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();

        Holder<Enchantment> riptideEntry = user.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(Enchantments.RIPTIDE.identifier()).orElse(null);

        int level = EnchantmentHelper.getItemEnchantmentLevel(riptideEntry, stack);

        if (!levelManager.hasRequiredEnchantmentLevel(riptideEntry, level)) {
            ci.cancel();
        }
    }
}
