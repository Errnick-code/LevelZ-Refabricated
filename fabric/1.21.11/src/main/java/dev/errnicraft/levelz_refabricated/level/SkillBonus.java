package dev.errnicraft.levelz_refabricated.level;

import java.util.List;

public class SkillBonus {

    public static final List<String> BONUS_KEYS =
            List.of("bowDamage", "bowDoubleDamageChance", "crossbowDamage", "crossbowDoubleDamageChance", "itemDamageChance", "potionEffectChance", "breedTwinChance",
                    "fallDamageReduction", "deathGraceChance", "tntStrength", "priceDiscount", "tradeXp", "merchantImmune", "miningDropChance", "plantDropChance",
                    "anvilXpCap", "anvilXpDiscount", "anvilXpChance", "healthRegen", "healthAbsorption", "exhaustionReduction", "meleeKockbackAttackChance", "meleeCriticalAttackChance",
                    "meleeCriticalAttackDamage", "meleeDoubleAttackDamageChance", "foodIncreasion", "damageReflection", "damageReflectionChance", "evadingDamageChance");

    private final String key;
    private final int id;
    private final int level;

    public SkillBonus(String key, int id, int level) {
        this.id = id;
        this.level = level;
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    public int getId() {
        return id;
    }

    public int getLevel() {
        return level;
    }

}
