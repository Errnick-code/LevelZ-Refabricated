package dev.errnicraft.levelz_refabricated.item;

import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.access.ServerPlayerSyncAccess;
import dev.errnicraft.levelz_refabricated.init.ConfigInit;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import dev.errnicraft.levelz_refabricated.level.Skill;
import dev.errnicraft.levelz_refabricated.util.PacketHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;

public class RareCandyItem extends Item {

    public RareCandyItem(Properties settings) {
        super(settings);
    }

    private static int resolveExpAmount(net.minecraft.util.RandomSource rng, String pattern, int fallback) {
        if (pattern == null || pattern.isBlank()) return fallback;
        StringBuilder sb = new StringBuilder();
        for (char c : pattern.toCharArray()) {
            if (c == '%') {
                sb.append(rng.nextInt(10));
            } else {
                sb.append(c);
            }
        }
        try {
            int result = Integer.parseInt(sb.toString());
            return Math.max(1, result);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        if (!world.isClientSide() && user instanceof ServerPlayer player) {
            LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();

            LevelManager.RareCandyCooldownResult cooldownResult = levelManager.tryConsumeRareCandyUse();

            if (cooldownResult == LevelManager.RareCandyCooldownResult.BLOCKED) {

                long secondsLeft = levelManager.getRareCandyCooldownRemainingSeconds();
                player.displayClientMessage(Component.translatable(
                        "text.levelz.rare_candy.cooldown_active", secondsLeft
                ).withStyle(ChatFormatting.RED), true);
                return stack;
            }

            int currentLevel = levelManager.getOverallLevel();
            int maxLevel = ConfigInit.CONFIG.overallMaxLevel;

            if (ConfigInit.CONFIG.rareCandyGiveExp) {
                int expToGive = resolveExpAmount(player.level().getRandom(), ConfigInit.CONFIG.rareCandyExpPattern, ConfigInit.CONFIG.rareCandyExpAmount);
                ((ServerPlayerSyncAccess) player).addLevelExperience(expToGive);
                if (!player.isCreative()) {
                    stack.shrink(1);
                }
                player.getFoodData().eat(2, 1.0f);
                notifyCooldownIfLastUse(player, levelManager, cooldownResult);
                return stack;
            }

            if (currentLevel < maxLevel) {

                ((ServerPlayerSyncAccess) player).addLevelExperience(
                        levelManager.getNextLevelExperience()
                                - ((int) (levelManager.getLevelProgress() * levelManager.getNextLevelExperience()))
                );
            }

            else {
                int pointsToGive = 3;
                int currentPoints = levelManager.getSkillPoints();

                int neededPoints = 0;
                for (Skill skill : LevelManager.SKILLS.values()) {
                    int currentSkillLvl = levelManager.getSkillLevel(skill.getId());
                    if (currentSkillLvl < skill.getMaxLevel()) {
                        neededPoints += (skill.getMaxLevel() - currentSkillLvl);
                    }
                }

                if (currentPoints + pointsToGive > neededPoints) {
                    pointsToGive = Math.max(0, neededPoints - currentPoints);
                }

                if (pointsToGive > 0) {
                    levelManager.setSkillPoints(currentPoints + pointsToGive);
                    PacketHelper.updateLevels(player);

                    player.displayClientMessage(Component.translatable("text.levelz.rare_candy.bonus_points", pointsToGive).withStyle(ChatFormatting.GOLD), true);
                } else {

                    player.displayClientMessage(Component.translatable("text.levelz.rare_candy.maxed_skills").withStyle(ChatFormatting.RED), true);
                }
            }

            if (!player.isCreative()) {
                stack.shrink(1);
            }
            player.getFoodData().eat(2, 1.0f);

            notifyCooldownIfLastUse(player, levelManager, cooldownResult);
        }

        return stack;
    }

    private static void notifyCooldownIfLastUse(ServerPlayer player, LevelManager levelManager, LevelManager.RareCandyCooldownResult result) {
        if (result != LevelManager.RareCandyCooldownResult.ALLOWED_LAST_USE) return;
        long secondsLeft = ConfigInit.CONFIG.rareCandyCooldownSeconds;
        player.displayClientMessage(Component.translatable(
                "text.levelz.rare_candy.cooldown_started", secondsLeft
        ).withStyle(ChatFormatting.YELLOW), true);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (user instanceof ServerPlayer player) {
            LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
            if (!levelManager.canEatRareCandyNow()) {

                long secondsLeft = levelManager.getRareCandyCooldownRemainingSeconds();
                player.displayClientMessage(Component.translatable(
                        "text.levelz.rare_candy.cooldown_active", secondsLeft
                ).withStyle(ChatFormatting.RED), true);
                return InteractionResult.PASS;
            }
        }
        return ItemUtils.startUsingInstantly(world, user, hand);
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.EAT;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 32;
    }
}
