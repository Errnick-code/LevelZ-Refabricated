package dev.errnicraft.levelz_refabricated.mixin.compat;

import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.zurrtum.create.content.equipment.blueprint.BlueprintEntity")
public class CreateBlueprintMixin {

    @Unique
    private Player levelz$player;

    @Inject(method = "interactAt", at = @At("HEAD"))
    private void levelz$capturePlayer(Player player, Vec3 vec, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        this.levelz$player = player;
    }

    @Redirect(
        method = "interactAt",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;")
    )
    private ItemStack levelz$restrictBlueprintCraft(CraftingRecipe recipe, RecipeInput input, HolderLookup.Provider registries) {
        ItemStack result = recipe.assemble((CraftingInput) input, registries);
        Player player = this.levelz$player;
        if (result.isEmpty() || player == null || player.isCreative() || player.isSpectator()) {
            return result;
        }
        LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
        if (!levelManager.hasRequiredCraftingLevel(result.getItem())) {
            player.displayClientMessage(
                Component.translatable("restriction.levelz.locked.tooltip").withStyle(ChatFormatting.RED), true
            );
            return ItemStack.EMPTY;
        }
        return result;
    }
}
