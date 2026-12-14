package dev.errnicraft.levelz_refabricated.level;

import dev.errnicraft.levelz_refabricated.init.ConfigInit;
import dev.errnicraft.levelz_refabricated.level.restriction.PlayerRestriction;
import dev.errnicraft.levelz_refabricated.registry.EnchantmentRegistry;
import dev.errnicraft.levelz_refabricated.util.LevelHelper;
import dev.errnicraft.levelz_refabricated.util.PacketHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import java.util.ArrayList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import java.util.HashMap;
import java.util.Map;

public class LevelManager {

    public static final Map<Integer, Skill> SKILLS = new HashMap<>();
    public static final Map<Integer, PlayerRestriction> BLOCK_RESTRICTIONS = new HashMap<>();
    public static final Map<Integer, PlayerRestriction> CRAFTING_RESTRICTIONS = new HashMap<>();
    public static final Map<Integer, PlayerRestriction> ENTITY_RESTRICTIONS = new HashMap<>();
    public static final Map<Integer, PlayerRestriction> ITEM_RESTRICTIONS = new HashMap<>();
    public static final Map<Integer, PlayerRestriction> POTION_RESTRICTIONS = new HashMap<>();
    public static final Map<Integer, PlayerRestriction> MINING_RESTRICTIONS = new HashMap<>();
    public static final Map<Integer, PlayerRestriction> ENCHANTMENT_RESTRICTIONS = new HashMap<>();
    public static final Map<String, SkillBonus> BONUSES = new HashMap<>();

    public static final Map<java.util.UUID, Integer> PLAYER_LEVELS = new HashMap<>();

    private final Player playerEntity;
    private Map<Integer, PlayerSkill> playerSkills = new HashMap<>();

    private int overallLevel;
    private int totalLevelExperience;
    private float levelProgress;
    private int skillPoints;

    private boolean startPointsGiven = false;

    private String levelCurveSignature = "";

    private int rareCandyUsesRemaining = -1;

    private long rareCandyCooldownEndTime = 0L;

    public LevelManager(Player playerEntity) {
        this.playerEntity = playerEntity;

        for (Skill skill : SKILLS.values()) {
            if (!this.playerSkills.containsKey(skill.getId())) {
                this.playerSkills.put(skill.getId(), new PlayerSkill(skill.getId(), 0));
            } else if (this.playerSkills.get(skill.getId()).getLevel() > skill.getMaxLevel()) {
                this.playerSkills.get(skill.getId()).setLevel(skill.getMaxLevel());
            }
        }
    }

    public Player getPlayerEntity() {
        return playerEntity;
    }

    public void readNbt(ValueInput view) {
        this.overallLevel = view.getIntOr("Level", 1);
        this.levelProgress = view.getFloatOr("LevelProgress", 0.0f);
        this.totalLevelExperience = view.getIntOr("TotalLevelExperience", 0);
        this.skillPoints = view.getIntOr("SkillPoints", 0);

        this.startPointsGiven = view.getBooleanOr("StartPointsGiven", false);
        this.levelCurveSignature = view.getStringOr("LevelCurveSignature", "");

        if (!this.startPointsGiven && (this.overallLevel > 1 || this.skillPoints > 0)) {
            this.startPointsGiven = true;
        }

        this.rareCandyUsesRemaining = view.getIntOr("RareCandyUsesRemaining", -1);
        this.rareCandyCooldownEndTime = view.getLongOr("RareCandyCooldownEndTime", 0L);

        ValueInput skillsView = view.childOrEmpty("Skills");
        if (skillsView != null) {
            for (Integer skillId : SKILLS.keySet()) {
                ValueInput skillView = skillsView.childOrEmpty("Skill" + skillId);
                if (skillView == null) {
                    continue;
                }

                PlayerSkill skill = PlayerSkill.readDataFromView(skillView);
                if (SKILLS.containsKey(skill.getId())) {
                    playerSkills.put(skill.getId(), skill);
                }
            }
        }
    }

    public void writeNbt(ValueOutput view) {
        view.putInt("Level", this.overallLevel);
        view.putFloat("LevelProgress", this.levelProgress);
        view.putInt("TotalLevelExperience", this.totalLevelExperience);
        view.putInt("SkillPoints", this.skillPoints);

        view.putBoolean("StartPointsGiven", this.startPointsGiven);
        view.putString("LevelCurveSignature", this.levelCurveSignature);

        view.putInt("RareCandyUsesRemaining", this.rareCandyUsesRemaining);
        view.putLong("RareCandyCooldownEndTime", this.rareCandyCooldownEndTime);

        ValueOutput skillsView = view.child("Skills");
        for (Map.Entry<Integer, PlayerSkill> entry : playerSkills.entrySet()) {
            ValueOutput skillView = skillsView.child("Skill" + entry.getKey());
            entry.getValue().writeDataToNbt(skillView);
        }
    }

    public Map<Integer, PlayerSkill> getPlayerSkills() {
        return playerSkills;
    }

    public void setPlayerSkills(Map<Integer, PlayerSkill> playerSkills) {
        this.playerSkills = playerSkills;
    }

    public void setOverallLevel(int overallLevel) {
        this.overallLevel = overallLevel;
    }

    public int getOverallLevel() {
        return overallLevel;
    }

    public void setTotalLevelExperience(int totalLevelExperience) {
        this.totalLevelExperience = totalLevelExperience;
    }

    public int getTotalLevelExperience() {
        return totalLevelExperience;
    }

    public void setSkillPoints(int skillPoints) {
        this.skillPoints = skillPoints;
    }

    public int getSkillPoints() {
        return skillPoints;
    }

    public void setLevelProgress(float levelProgress) {
        this.levelProgress = levelProgress;
    }

    public float getLevelProgress() {
        return levelProgress;
    }

    public boolean isStartPointsGiven() {
        return startPointsGiven;
    }

    public void setStartPointsGiven(boolean startPointsGiven) {
        this.startPointsGiven = startPointsGiven;
    }

    public String getLevelCurveSignature() {
        return levelCurveSignature;
    }

    public void setLevelCurveSignature(String levelCurveSignature) {
        this.levelCurveSignature = levelCurveSignature == null ? "" : levelCurveSignature;
    }

    private static final String LEGACY_CURVE_SIGNATURE = curveSignature(98, 2.1042098999023438F, 2, 0, 1);

    private static String curveSignature(int baseCost, float multiplicator, int exponent, int maxCost, int pointsPerLevel) {
        return baseCost + "|" + multiplicator + "|" + exponent + "|" + maxCost + "|" + pointsPerLevel;
    }

    public static String currentCurveSignature() {
        return curveSignature(ConfigInit.CONFIG.xpBaseCost, ConfigInit.CONFIG.xpCostMultiplicator,
                ConfigInit.CONFIG.xpExponent, ConfigInit.CONFIG.xpMaxCost, ConfigInit.CONFIG.pointsPerLevel);
    }

    public boolean needsCurveRecalc(String currentSignature) {
        if (this.levelCurveSignature.isEmpty()) {
            return !LEGACY_CURVE_SIGNATURE.equals(currentSignature);
        }
        return !this.levelCurveSignature.equals(currentSignature);
    }

    public int getExperienceCostForLevel(int level) {
        int experienceCost = (int) (ConfigInit.CONFIG.xpBaseCost + ConfigInit.CONFIG.xpCostMultiplicator * Math.pow(level, ConfigInit.CONFIG.xpExponent));
        if (ConfigInit.CONFIG.xpMaxCost != 0) {
            return Math.min(experienceCost, ConfigInit.CONFIG.xpMaxCost);
        }
        return experienceCost;
    }

    private int getMaximumOverallLevel() {
        if (ConfigInit.CONFIG.overallMaxLevel > 0) {
            return ConfigInit.CONFIG.overallMaxLevel;
        }
        int maxLevel = 0;
        for (Skill skill : SKILLS.values()) {
            maxLevel += skill.getMaxLevel();
        }
        return maxLevel;
    }

    public record RecalcResult(int oldLevel, int newLevel, int oldPoints, int newPoints,
                               int pointsRemovedFromSkills, int levelDelta) {
    }

    public RecalcResult recalculateFromTotalExperience() {
        int maximumLevel = getMaximumOverallLevel();
        int newLevel = 1;
        int remainingExperience = Math.max(0, this.totalLevelExperience);
        while (newLevel < maximumLevel) {
            int cost = this.getExperienceCostForLevel(newLevel);
            if (cost <= 0 || remainingExperience < cost) {
                break;
            }
            remainingExperience -= cost;
            newLevel++;
        }
        float newProgress = newLevel >= maximumLevel ? 0.0F
                : (float) remainingExperience / Math.max(1, this.getExperienceCostForLevel(newLevel));

        int oldLevel = this.overallLevel;
        int oldPoints = this.skillPoints;
        int pointsDelta = (newLevel - oldLevel) * ConfigInit.CONFIG.pointsPerLevel;
        int removedFromSkills = 0;

        if (pointsDelta >= 0) {
            this.skillPoints = oldPoints + pointsDelta;
        } else {
            int pointsToRemove = -pointsDelta;
            int takeFromFreePoints = Math.min(oldPoints, pointsToRemove);
            this.skillPoints = oldPoints - takeFromFreePoints;
            pointsToRemove -= takeFromFreePoints;
            if (pointsToRemove > 0) {
                removedFromSkills = this.removeSkillLevelsRandomly(pointsToRemove);
            }
        }

        this.overallLevel = newLevel;
        this.levelProgress = newProgress;
        return new RecalcResult(oldLevel, newLevel, oldPoints, this.skillPoints, removedFromSkills, newLevel - oldLevel);
    }

    private int removeSkillLevelsRandomly(int amount) {
        java.util.Random random = new java.util.Random();
        int removed = 0;
        int safety = amount * 20 + 50;
        while (removed < amount && safety-- > 0) {
            java.util.List<Integer> available = new java.util.ArrayList<>();
            for (Map.Entry<Integer, PlayerSkill> entry : this.playerSkills.entrySet()) {
                if (entry.getValue().getLevel() > 0) {
                    available.add(entry.getKey());
                }
            }
            if (available.isEmpty()) {
                break;
            }
            int skillId = available.get(random.nextInt(available.size()));
            this.setSkillLevel(skillId, this.getSkillLevel(skillId) - 1);
            removed++;
        }
        return removed;
    }

    public enum RareCandyCooldownResult {

        DISABLED,

        ALLOWED,

        ALLOWED_LAST_USE,

        BLOCKED,
    }

    public RareCandyCooldownResult tryConsumeRareCandyUse() {
        if (!ConfigInit.CONFIG.rareCandyCooldownEnabled) {
            return RareCandyCooldownResult.DISABLED;
        }

        int maxUses = Math.max(1, ConfigInit.CONFIG.rareCandyCooldownMaxUses);
        long now = System.currentTimeMillis();

        if (this.rareCandyUsesRemaining < 0) {
            this.rareCandyUsesRemaining = maxUses;
            this.rareCandyCooldownEndTime = 0L;
        }

        if (this.rareCandyUsesRemaining <= 0) {
            if (now >= this.rareCandyCooldownEndTime) {

                this.rareCandyUsesRemaining = maxUses;
                this.rareCandyCooldownEndTime = 0L;
            } else {

                return RareCandyCooldownResult.BLOCKED;
            }
        }

        this.rareCandyUsesRemaining--;

        if (this.rareCandyUsesRemaining <= 0) {

            this.rareCandyCooldownEndTime = now + ConfigInit.CONFIG.rareCandyCooldownSeconds * 1000L;
            return RareCandyCooldownResult.ALLOWED_LAST_USE;
        }

        return RareCandyCooldownResult.ALLOWED;
    }

    public boolean canEatRareCandyNow() {
        if (!ConfigInit.CONFIG.rareCandyCooldownEnabled) return true;
        if (this.rareCandyUsesRemaining < 0) return true;
        if (this.rareCandyUsesRemaining > 0) return true;
        return System.currentTimeMillis() >= this.rareCandyCooldownEndTime;
    }

    public long getRareCandyCooldownRemainingSeconds() {
        if (this.rareCandyUsesRemaining > 0) return 0L;
        long remainingMs = this.rareCandyCooldownEndTime - System.currentTimeMillis();
        return remainingMs > 0 ? (remainingMs + 999) / 1000 : 0L;
    }

    public void resetRareCandyCooldown() {
        this.rareCandyUsesRemaining = -1;
        this.rareCandyCooldownEndTime = 0L;
    }

    public void setSkillLevel(int skillId, int level) {
        PlayerSkill playerSkill = this.playerSkills.get(skillId);
        if (playerSkill == null) {
            playerSkill = new PlayerSkill(skillId, level);
            this.playerSkills.put(skillId, playerSkill);
        } else {
            playerSkill.setLevel(level);
        }
    }

    public static final ThreadLocal<ServerPlayer> CURRENT_ATTACKER = new ThreadLocal<>();

    public static final ThreadLocal<ServerPlayer> CURRENT_MINER = new ThreadLocal<>();

    public int getSkillLevel(int skillId) {
        PlayerSkill playerSkill = this.playerSkills.get(skillId);
        return playerSkill == null ? 0 : playerSkill.getLevel();
    }

    public void addExperienceLevels(int levels) {
        this.overallLevel += levels;
        this.skillPoints += ConfigInit.CONFIG.pointsPerLevel;
        if (this.overallLevel < 0) {
            this.overallLevel = 0;
            this.levelProgress = 0.0F;
            this.totalLevelExperience = 0;
        }
    }

    public boolean isMaxLevel() {
        if (ConfigInit.CONFIG.overallMaxLevel > 0) {
            return this.overallLevel >= ConfigInit.CONFIG.overallMaxLevel;
        } else {
            int maxLevel = 0;
            for (Skill skill : SKILLS.values()) {
                maxLevel += skill.getMaxLevel();
            }
            return this.overallLevel >= maxLevel;
        }
    }

    public boolean hasAvailableLevel() {
        return this.skillPoints > 0;
    }

    public int getNextLevelExperience() {
        if (isMaxLevel()) {
            return 0;
        }
        return getExperienceCostForLevel(this.overallLevel);
    }

    public static PlayerRestriction findBlockRestriction(Map<Integer, PlayerRestriction> restrictions, Block block) {
        if (restrictions.isEmpty() || block == null) {
            return null;
        }
        PlayerRestriction restriction = restrictions.get(BuiltInRegistries.BLOCK.getId(block));
        if (restriction != null) {
            return restriction;
        }
        Item item = block.asItem();
        if (item == Items.AIR) {
            return null;
        }
        int itemId = BuiltInRegistries.ITEM.getId(item);
        for (Map.Entry<Integer, PlayerRestriction> entry : restrictions.entrySet()) {
            Block restrictedBlock = BuiltInRegistries.BLOCK.byId(entry.getKey());
            if (restrictedBlock == null) {
                continue;
            }
            Item restrictedItem = restrictedBlock.asItem();
            if (restrictedItem != Items.AIR && BuiltInRegistries.ITEM.getId(restrictedItem) == itemId) {
                return entry.getValue();
            }
        }
        return null;
    }

    public static PlayerRestriction findBlockRestriction(Block block) {
        return findBlockRestriction(BLOCK_RESTRICTIONS, block);
    }

    public static Identifier resolveRestrictionBlockId(Block block) {
        if (block != null) {
            Item item = block.asItem();
            if (item != Items.AIR) {
                Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
                if (BuiltInRegistries.BLOCK.containsKey(itemId)) {
                    return itemId;
                }
            }
        }
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    public boolean hasRequiredBlockLevel(Block block) {
        PlayerRestriction playerRestriction = findBlockRestriction(block);
        if (playerRestriction != null) {
            if (playerRestriction.getRequiredOverallLevel() > 0 && this.getOverallLevel() < playerRestriction.getRequiredOverallLevel()) {
                return false;
            }
            for (Map.Entry<Integer, Integer> entry : playerRestriction.getSkillLevelRestrictions().entrySet()) {
                if (this.getSkillLevel(entry.getKey()) < entry.getValue()) {
                    return false;
                }
            }
        }
        return true;
    }

    public Map<Integer, Integer> getRequiredBlockLevel(Block block) {
        PlayerRestriction playerRestriction = findBlockRestriction(block);
        if (playerRestriction != null) {
            return playerRestriction.getSkillLevelRestrictions();
        }
        return Map.of(0, 0);
    }

    public boolean hasRequiredCraftingLevel(Item item) {
        int itemId = BuiltInRegistries.ITEM.getId(item);
        if (CRAFTING_RESTRICTIONS.containsKey(itemId)) {
            PlayerRestriction playerRestriction = CRAFTING_RESTRICTIONS.get(itemId);
            if (playerRestriction.getRequiredOverallLevel() > 0 && this.getOverallLevel() < playerRestriction.getRequiredOverallLevel()) {
                return false;
            }
            for (Map.Entry<Integer, Integer> entry : playerRestriction.getSkillLevelRestrictions().entrySet()) {
                if (this.getSkillLevel(entry.getKey()) < entry.getValue()) {
                    return false;
                }
            }
        }
        return true;
    }

    public Map<Integer, Integer> getRequiredCraftingLevel(Item item) {
        int itemId = BuiltInRegistries.ITEM.getId(item);
        if (CRAFTING_RESTRICTIONS.containsKey(itemId)) {
            PlayerRestriction playerRestriction = CRAFTING_RESTRICTIONS.get(itemId);
            return playerRestriction.getSkillLevelRestrictions();
        }
        return Map.of(0, 0);
    }

    public boolean hasRequiredEntityLevel(EntityType<?> entityType) {
        int entityId = BuiltInRegistries.ENTITY_TYPE.getId(entityType);
        if (ENTITY_RESTRICTIONS.containsKey(entityId)) {
            PlayerRestriction playerRestriction = ENTITY_RESTRICTIONS.get(entityId);
            if (playerRestriction.getRequiredOverallLevel() > 0 && this.getOverallLevel() < playerRestriction.getRequiredOverallLevel()) {
                return false;
            }
            for (Map.Entry<Integer, Integer> entry : playerRestriction.getSkillLevelRestrictions().entrySet()) {
                if (this.getSkillLevel(entry.getKey()) < entry.getValue()) {
                    return false;
                }
            }
        }
        return true;
    }

    public Map<Integer, Integer> getRequiredEntityLevel(EntityType<?> entityType) {
        int entityId = BuiltInRegistries.ENTITY_TYPE.getId(entityType);
        if (ENTITY_RESTRICTIONS.containsKey(entityId)) {
            PlayerRestriction playerRestriction = ENTITY_RESTRICTIONS.get(entityId);
            return playerRestriction.getSkillLevelRestrictions();
        }
        return Map.of(0, 0);
    }

    public boolean hasRequiredItemLevel(Item item) {
        int itemId = BuiltInRegistries.ITEM.getId(item);
        if (ITEM_RESTRICTIONS.containsKey(itemId)) {
            PlayerRestriction playerRestriction = ITEM_RESTRICTIONS.get(itemId);
            if (playerRestriction.getRequiredOverallLevel() > 0 && this.getOverallLevel() < playerRestriction.getRequiredOverallLevel()) {
                return false;
            }
            for (Map.Entry<Integer, Integer> entry : playerRestriction.getSkillLevelRestrictions().entrySet()) {
                if (this.getSkillLevel(entry.getKey()) < entry.getValue()) {
                    return false;
                }
            }
        }
        return true;
    }
    public boolean hasRequiredPotionLevel(ItemStack stack) {
        var contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (contents != null && contents.potion().isPresent()) {
            int potionRawId = net.minecraft.core.registries.BuiltInRegistries.POTION.getId(contents.potion().get().value());

            if (POTION_RESTRICTIONS.containsKey(potionRawId)) {
                PlayerRestriction res = POTION_RESTRICTIONS.get(potionRawId);
                for (var entry : res.getSkillLevelRestrictions().entrySet()) {
                    if (this.getSkillLevel(entry.getKey()) < entry.getValue()) return false;
                }
            }
        }
        return true;
    }

    public Map<Integer, Integer> getRequiredItemLevel(Item item) {
        int itemId = BuiltInRegistries.ITEM.getId(item);
        if (ITEM_RESTRICTIONS.containsKey(itemId)) {
            PlayerRestriction playerRestriction = ITEM_RESTRICTIONS.get(itemId);
            return playerRestriction.getSkillLevelRestrictions();
        }
        return Map.of(0, 0);
    }

    public boolean hasRequiredMiningLevel(Block block) {
        PlayerRestriction playerRestriction = findBlockRestriction(MINING_RESTRICTIONS, block);
        if (playerRestriction != null) {
            if (playerRestriction.getRequiredOverallLevel() > 0 && this.getOverallLevel() < playerRestriction.getRequiredOverallLevel()) {
                return false;
            }
            for (Map.Entry<Integer, Integer> entry : playerRestriction.getSkillLevelRestrictions().entrySet()) {
                if (this.getSkillLevel(entry.getKey()) < entry.getValue()) {
                    return false;
                }
            }
        }
        return true;
    }

    public Map<Integer, Integer> getRequiredMiningLevel(Block block) {
        PlayerRestriction playerRestriction = findBlockRestriction(MINING_RESTRICTIONS, block);
        if (playerRestriction != null) {
            return playerRestriction.getSkillLevelRestrictions();
        }
        return Map.of(0, 0);
    }

    public boolean isBlockBreakingLocked(BlockState state) {
        if (this.playerEntity == null || this.playerEntity.isCreative()) {
            return false;
        }
        if (!this.hasRequiredMiningLevel(state.getBlock())) {
            return true;
        }
        return !this.hasRequiredItemLevel(this.playerEntity.getMainHandItem().getItem());
    }

    public boolean hasRequiredEnchantmentLevel(Holder<Enchantment> enchantment, int level) {
        int enchantmentId = EnchantmentRegistry.getId(enchantment, level);
        if (ENCHANTMENT_RESTRICTIONS.containsKey(enchantmentId)) {
            PlayerRestriction playerRestriction = ENCHANTMENT_RESTRICTIONS.get(enchantmentId);
            for (Map.Entry<Integer, Integer> entry : playerRestriction.getSkillLevelRestrictions().entrySet()) {
                if (this.getSkillLevel(entry.getKey()) < entry.getValue()) {
                    return false;
                }
            }
        }
        return true;
    }

    public Map<Integer, Integer> getRequiredEnchantmentLevel(Holder<Enchantment> enchantment, int level) {
        int enchantmentId = EnchantmentRegistry.getId(enchantment, level);
        if (ENCHANTMENT_RESTRICTIONS.containsKey(enchantmentId)) {
            PlayerRestriction playerRestriction = ENCHANTMENT_RESTRICTIONS.get(enchantmentId);
            return playerRestriction.getSkillLevelRestrictions();
        }
        return Map.of(0, 0);
    }

    public boolean resetSkill(int skillId) {
        int level = this.getSkillLevel(skillId);
        if (level > 0) {
            this.setSkillPoints(this.getSkillPoints() + level);
            this.setSkillLevel(skillId, 0);
            PacketHelper.updatePlayerSkills((ServerPlayer) this.playerEntity, null);
            LevelHelper.updateSkill((ServerPlayer) this.playerEntity, SKILLS.get(skillId));

            ((ServerPlayer) this.playerEntity).setHealth(((ServerPlayer) this.playerEntity).getHealth());
            ((ServerPlayer) this.playerEntity).connection.send(new ClientboundUpdateAttributesPacket(
                    ((ServerPlayer) this.playerEntity).getId(),
                    new ArrayList<>(((ServerPlayer) this.playerEntity).getAttributes().getSyncableAttributes())
            ));
            PacketHelper.updateLevels((ServerPlayer) this.playerEntity);
            this.syncFlightAbility();
            return true;
        } else {
            return false;
        }
    }

    public void syncFlightAbility() {
        if (this.playerEntity instanceof ServerPlayer player) {
            if (player.isCreative() || player.isSpectator()) return;

            boolean hasMaestria = this.hasAllSkillsMaxed();
            boolean isAllowFlying = player.getAbilities().mayfly;

            if (hasMaestria && !isAllowFlying) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
                player.sendOverlayMessage(Component.translatable("skill.mastery.flight_enabled").withStyle(ChatFormatting.GOLD));
            } else if (!hasMaestria && isAllowFlying) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                player.sendOverlayMessage(Component.translatable("skill.mastery.flight_disabled").withStyle(ChatFormatting.RED));
            }
        }
    }

    public boolean hasAllSkillsMaxed() {
        for (Skill skill : SKILLS.values()) {
            int playerLevel = this.getSkillLevel(skill.getId());
            if (playerLevel < skill.getMaxLevel()) {
                return false;
            }
        }
        return true;
    }

}
