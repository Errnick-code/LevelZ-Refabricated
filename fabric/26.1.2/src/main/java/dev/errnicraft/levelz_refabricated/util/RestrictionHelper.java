package dev.errnicraft.levelz_refabricated.util;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.fabricmc.loader.api.FabricLoader;
import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public class RestrictionHelper {

    private static final boolean isAccessoriesLoaded = FabricLoader.getInstance().isModLoaded("accessories");
    private static final boolean isTrinketsLoaded = FabricLoader.getInstance().isModLoaded("trinkets");
    private static final boolean isTravelersBackpackLoaded = FabricLoader.getInstance().isModLoaded("travelersbackpack");

    private static boolean isBackpackStorageSlot(Slot slot) {
        if (!isTravelersBackpackLoaded) return false;
        String className = slot.getClass().getName();
        return className.equals("com.tiviacz.travelersbackpack.inventory.menu.slot.BackpackSlotItemHandler")
                || className.equals("com.tiviacz.travelersbackpack.inventory.menu.slot.ToolSlotItemHandler")
                || className.equals("com.tiviacz.travelersbackpack.inventory.menu.slot.SlotItemHandler");
    }

    private static boolean hasRestrictedEnchantment(LevelManager levelManager, ItemStack stack) {
        ItemEnchantments itemEnchantmentsComponent = EnchantmentHelper.getEnchantmentsForCrafting(stack);

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : itemEnchantmentsComponent.entrySet()) {
            if (!levelManager.hasRequiredEnchantmentLevel(entry.getKey(), entry.getIntValue())) {
                return true;
            }
        }

        return false;
    }

    private static boolean quickMoveWouldEquip(Player player, AbstractContainerMenu screenHandler, Slot slot, ItemStack stack) {
        if (!(screenHandler instanceof InventoryMenu)) {
            return false;
        }

        int index = screenHandler.slots.indexOf(slot);
        if (index < 9 || index > 44) {
            return false;
        }

        EquipmentSlot equipmentSlot = player.getEquipmentSlotForItem(stack);
        if (equipmentSlot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
            int pos = 8 - equipmentSlot.getIndex();
            if (pos >= 5 && pos <= 8 && !screenHandler.slots.get(pos).hasItem()) {
                return true;
            }
        }

        if (equipmentSlot == EquipmentSlot.OFFHAND && !screenHandler.slots.get(45).hasItem()) {
            return true;
        }

        for (int i = 46; i < screenHandler.slots.size(); i++) {
            Slot equipSlot = screenHandler.slots.get(i);
            if (isTrinketSlot(equipSlot) && !equipSlot.hasItem() && equipSlot.mayPlace(stack)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isSawmillResultSlot(AbstractContainerMenu screenHandler, Slot slot) {
        return screenHandler.getClass().getName().equals("net.mehvahdjukaar.sawmill.SawmillMenu")
                && !slot.getItem().isEmpty()
                && screenHandler.slots.indexOf(slot) == 1;
    }

    private static boolean isTrinketSlot(Slot slot) {
        if (!isTrinketsLoaded) return false;
        String className = slot.getClass().getName();
        return className.equals("eu.pb4.trinkets.impl.SurvivalTrinketSlot")
                || className.startsWith("eu.pb4.trinkets.");
    }

    public static boolean restrictSlotClick(Player playerEntity, ContainerInput actionType, ItemStack cursorStack, Slot slot, AbstractContainerMenu screenHandler) {
        if (!playerEntity.isCreative()) {
            LevelManager levelManager = ((LevelManagerAccess) playerEntity).getLevelManager();
            if (actionType.equals(ContainerInput.QUICK_MOVE)) {

                if (screenHandler instanceof BrewingStandMenu) {
                    return !slot.getItem().isEmpty() && !levelManager.hasRequiredCraftingLevel(slot.getItem().getItem()) || !levelManager.hasRequiredPotionLevel(slot.getItem());
                }

                if (screenHandler instanceof CraftingMenu craftingScreenHandler) {
                    Slot outputSlot = craftingScreenHandler.getResultSlot();

                    if (slot == outputSlot) {
                        ItemStack stack = slot.getItem();
                        if (!stack.isEmpty()) {
                            return !levelManager.hasRequiredCraftingLevel(stack.getItem());
                        }
                    }
                }

                if (screenHandler instanceof InventoryMenu inventoryMenu) {
                    Slot outputSlot = inventoryMenu.getResultSlot();

                    if (slot == outputSlot) {
                        ItemStack stack = slot.getItem();
                        if (!stack.isEmpty()) {
                            return !levelManager.hasRequiredCraftingLevel(stack.getItem());
                        }
                    }
                }

                if (screenHandler instanceof AnvilMenu anvilScreenHandler) {
                    Slot outputSlot = anvilScreenHandler.getSlot(2);

                    if (slot == outputSlot) {
                        return !levelManager.hasRequiredCraftingLevel(slot.getItem().getItem()) || hasRestrictedEnchantment(levelManager, slot.getItem());
                    }
                    return false;
                }

                if (screenHandler instanceof MerchantMenu merchantScreenHandler) {
                    Slot outputSlot = merchantScreenHandler.getSlot(2);

                    if (slot == outputSlot) {
                        return hasRestrictedEnchantment(levelManager, slot.getItem());
                    }

                    return false;
                }

                if (screenHandler instanceof SmithingMenu smithingScreenHandler) {
                    Slot outputSlot = smithingScreenHandler.getSlot(3);
                    if (slot == outputSlot) {
                        return !levelManager.hasRequiredCraftingLevel(slot.getItem().getItem());
                    }
                }

                if (isSawmillResultSlot(screenHandler, slot)) {
                    return !levelManager.hasRequiredCraftingLevel(slot.getItem().getItem());
                }

                if (!slot.getItem().isEmpty()) {
                    ItemStack slotStack = slot.getItem();

                    if (isBackpackStorageSlot(slot)) {
                        return false;
                    }

                    if (!levelManager.hasRequiredItemLevel(slotStack.getItem())) {
                        return quickMoveWouldEquip(playerEntity, screenHandler, slot, slotStack);
                    }
                }
                return false;

            }

            if (screenHandler instanceof BrewingStandMenu) {

                ItemStack targetStack = cursorStack.isEmpty() ? slot.getItem() : cursorStack;
                if (!targetStack.isEmpty()) {
                    return !levelManager.hasRequiredCraftingLevel(targetStack.getItem()) ||
                            !levelManager.hasRequiredPotionLevel(targetStack);
                }
            }

            if (screenHandler instanceof CraftingMenu craftingScreenHandler) {
                Slot outputSlot = craftingScreenHandler.getResultSlot();

                if (slot == outputSlot) {
                    ItemStack stack = slot.getItem();
                    if (!stack.isEmpty()) {
                        return !levelManager.hasRequiredCraftingLevel(stack.getItem());
                    }
                }
            }

            if (screenHandler instanceof InventoryMenu inventoryMenu) {
                Slot outputSlot = inventoryMenu.getResultSlot();

                if (slot == outputSlot) {
                    ItemStack stack = slot.getItem();
                    if (!stack.isEmpty()) {
                        return !levelManager.hasRequiredCraftingLevel(stack.getItem());
                    }
                }
            }

            if (screenHandler instanceof SmithingMenu smithingScreenHandler) {
                Slot outputSlot = smithingScreenHandler.getSlot(3);

                if (slot == outputSlot && !slot.getItem().isEmpty()) {
                    return !levelManager.hasRequiredCraftingLevel(slot.getItem().getItem());
                }
            }

            if (isSawmillResultSlot(screenHandler, slot)) {
                return !levelManager.hasRequiredCraftingLevel(slot.getItem().getItem());
            }

            if (screenHandler instanceof AnvilMenu anvilScreenHandler) {
                Slot outputSlot = anvilScreenHandler.getSlot(2);

                if (slot == outputSlot) {
                    return !levelManager.hasRequiredCraftingLevel(slot.getItem().getItem()) || hasRestrictedEnchantment(levelManager, slot.getItem());
                }

                return false;
            }

            if (screenHandler instanceof MerchantMenu merchantScreenHandler) {
                Slot outputSlot = merchantScreenHandler.getSlot(2);

                if (slot == outputSlot) {
                    return hasRestrictedEnchantment(levelManager, slot.getItem());
                }

                return false;
            }

            else if (!cursorStack.isEmpty()) {
                boolean isNonNormalSlot = !slot.getClass().equals(Slot.class);

                if (isBackpackStorageSlot(slot)) {
                    return false;
                }

                if (!levelManager.hasRequiredItemLevel(cursorStack.getItem())) {
                    if (screenHandler instanceof InventoryMenu) {
                        if (isNonNormalSlot) {
                            return true;
                        }
                    }

                    if (isTrinketSlot(slot)) {
                        return true;
                    }
                }

                if (!levelManager.hasRequiredCraftingLevel(cursorStack.getItem())) {
                    boolean isNonEquipSlot = !(screenHandler instanceof InventoryMenu && isNonNormalSlot)
                            && !isTrinketSlot(slot);
                    if (isNonEquipSlot && isNonNormalSlot) {
                        return true;
                    }
                }
            }
        }

        return false;
    }
}
