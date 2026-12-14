package dev.errnicraft.levelz_refabricated.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.errnicraft.levelz_refabricated.level.restriction.PlayerRestriction;
import dev.errnicraft.levelz_refabricated.registry.EnchantmentRegistry;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import dev.errnicraft.levelz_refabricated.LevelZRefabricated;
import dev.errnicraft.levelz_refabricated.init.ConfigInit;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import dev.errnicraft.levelz_refabricated.level.Skill;
import dev.errnicraft.levelz_refabricated.level.SkillAttribute;
import dev.errnicraft.levelz_refabricated.level.SkillBonus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import dev.errnicraft.levelz_refabricated.config.LevelZRefabricatedConfig;
import dev.errnicraft.levelz_refabricated.editor.RestrictionEntry;
import dev.errnicraft.levelz_refabricated.editor.RestrictionOverrides;
import dev.errnicraft.levelz_refabricated.util.PacketHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public record LevelDataLoader(HolderLookup.Provider wrapperLookup) implements SimpleSynchronousResourceReloadListener {

    public static final Identifier ID = LevelZRefabricated.identifierOf("rest");
    private static final Logger LOGGER = LogManager.getLogger("LevelZ");

    private static final List<Integer> skillList = new ArrayList<>();
    private static final List<Integer> blockList = new ArrayList<>();
    private static final List<Integer> craftingList = new ArrayList<>();
    private static final List<Integer> entityList = new ArrayList<>();
    private static final List<Integer> itemList = new ArrayList<>();
    private static final List<Integer> potionList = new ArrayList<>();
    private static final List<Integer> miningList = new ArrayList<>();
    private static final List<Integer> enchantmentList = new ArrayList<>();

    public static final List<RestrictionEntry> ENTRIES = new ArrayList<>();

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        load(manager, this.wrapperLookup());
    }

    public static void reloadNow(MinecraftServer server) {
        new LevelDataLoader(server.registryAccess()).load(server.getResourceManager(), server.registryAccess());
    }

    public void load(ResourceManager manager, HolderLookup.Provider wrapperLookup) {

        DatapackErrors.clear();
        ENTRIES.clear();
        LevelManager.SKILLS.clear();

        LevelManager.BONUSES.clear();
        skillList.clear();
        blockList.clear();
        craftingList.clear();
        entityList.clear();
        itemList.clear();
        potionList.clear();
        miningList.clear();
        enchantmentList.clear();

        LevelManager.BLOCK_RESTRICTIONS.clear();
        LevelManager.CRAFTING_RESTRICTIONS.clear();
        LevelManager.ENTITY_RESTRICTIONS.clear();
        LevelManager.ITEM_RESTRICTIONS.clear();
        LevelManager.POTION_RESTRICTIONS.clear();
        LevelManager.MINING_RESTRICTIONS.clear();
        LevelManager.ENCHANTMENT_RESTRICTIONS.clear();

        AtomicInteger skillCount = new AtomicInteger();
        List<Integer> attributeIds = new ArrayList<>();

        List<Map.Entry<String, JsonObject>> skillFiles = loadJsonFiles(manager, "skill");
        if (ConfigInit.CONFIG.dataMode == LevelZRefabricatedConfig.DataMode.CUSTOM
                && skillFiles.isEmpty() && ConfigInit.CONFIG.defaultSkills) {
            skillFiles = loadJsonFilesFromDatapack(manager, "skill");
            LOGGER.info("No skill files found in config/levelz/skill, using datapack defaults.");
        }

        for (Map.Entry<String, JsonObject> fileEntry : skillFiles) {
            String id = fileEntry.getKey();
            try {
                if (ConfigInit.CONFIG.dataMode != LevelZRefabricatedConfig.DataMode.CUSTOM
                        && !ConfigInit.CONFIG.defaultSkills && isDefaultFile(id)) {
                    continue;
                }
                JsonObject data = fileEntry.getValue();

                for (String mapKey : data.keySet()) {
                    JsonObject skillJsonObject = data.getAsJsonObject(mapKey);

                    int identification = skillJsonObject.get("id").getAsInt();

                    if (skillJsonObject.has("replace") && skillJsonObject.get("replace").getAsBoolean()) {
                        skillList.add(identification);
                        if (LevelManager.SKILLS.containsKey(identification)) {
                            LevelManager.SKILLS.get(identification).getAttributes().forEach(attribute -> {
                                if (attribute.getId() != -1 && attributeIds.contains(attribute.getId())) {
                                    attributeIds.remove(Integer.valueOf(attribute.getId()));
                                }
                            });
                            LevelManager.SKILLS.remove(identification);
                            skillCount.getAndDecrement();
                        }
                    } else if (skillList.contains(identification)) {
                        continue;
                    }

                    String key = skillJsonObject.get("key").getAsString();
                    int maxLevel = skillJsonObject.get("level").getAsInt();
                    List<SkillAttribute> attributes = new ArrayList<>();

                    for (JsonElement attributeElement : skillJsonObject.getAsJsonArray("attributes")) {
                        JsonObject attributeJsonObject = attributeElement.getAsJsonObject();

                        String rawAttributeType = attributeJsonObject.get("type").getAsString();
                        String normalizedAttributeType = rawAttributeType
                                .replace("generic.", "")
                                .replace("player.", "");
                        Optional<Holder.Reference<Attribute>> entityAttribute = BuiltInRegistries.ATTRIBUTE.get(Identifier.parse(normalizedAttributeType));
                        if (entityAttribute.isPresent()) {
                            int attributeId = -1;
                            if (attributeJsonObject.has("id")) {
                                attributeId = attributeJsonObject.get("id").getAsInt();
                            }
                            Holder<Attribute> attibute = entityAttribute.get();
                            float baseValue = -10000.0f;
                            if (attributeJsonObject.has("base")) {
                                baseValue = attributeJsonObject.get("base").getAsFloat();
                            }
                            float levelValue = attributeJsonObject.get("value").getAsFloat();
                            AttributeModifier.Operation operation = AttributeModifier.Operation.valueOf(attributeJsonObject.get("operation").getAsString().toUpperCase());
                            attributes.add(new SkillAttribute(attributeId, attibute, baseValue, levelValue, operation));
                            if (attributeId != -1) {
                                attributeIds.add(attributeId);
                            }
                        } else {
                            LOGGER.warn("Attribute {} (normalized: {}) is not a usable attribute in skill {}.", rawAttributeType, normalizedAttributeType, skillJsonObject.get("id").getAsString());
                            continue;
                        }
                    }

                    if (skillJsonObject.has("bonus")) {
                        for (JsonElement attributeElement : skillJsonObject.getAsJsonArray("bonus")) {
                            JsonObject bonusJsonObject = attributeElement.getAsJsonObject();
                            String bonusKey = bonusJsonObject.get("key").getAsString();
                            int bonusLevel = bonusJsonObject.get("level").getAsInt();

                            if (!SkillBonus.BONUS_KEYS.contains(bonusKey)) {
                                LOGGER.warn("Bonus type {} is not a valid bonus type.", bonusKey);
                                continue;
                            }

                            LevelManager.BONUSES.put(bonusKey, new SkillBonus(bonusKey, identification, bonusLevel));
                        }
                    }

                    LevelManager.SKILLS.put(identification, new Skill(identification, key, maxLevel, attributes));

                    skillCount.getAndIncrement();
                }
            } catch (Exception e) {
                LOGGER.error("Error occurred while loading resource {}. {}", id, e.toString());
            }
        }

        for (int i = 0; i < skillCount.get(); i++) {
            if (!LevelManager.SKILLS.containsKey(i)) {
                throw new MissingResourceException("Missing skill with id " + i + "! Please add a skill with this id.", this.getClass().getName(), "LevelZ");
            }
        }
        for (int i = 0; i < attributeIds.size(); i++) {
            if (!attributeIds.contains(i)) {
                throw new MissingResourceException("Missing attribute with id " + i + "! Please add an attribute with this id.", this.getClass().getName(), "LevelZ");
            }
        }
        Map<Integer, Skill> sortedMap = new TreeMap<>(LevelManager.SKILLS);
        LevelManager.SKILLS.clear();
        LevelManager.SKILLS.putAll(sortedMap);

        LOGGER.debug("Loading skills...");
        LOGGER.debug("Skills loaded size = {}", LevelManager.SKILLS.size());

        DatapackErrors.markSkillErrors();

        if (!ConfigInit.CONFIG.restrictions) {
            LOGGER.debug("Restriction loading disabled by config.");
            return;
        }

        EnchantmentRegistry.updateEnchantments(wrapperLookup);

        for (Map.Entry<String, JsonObject> fileEntry : loadJsonFiles(manager, "restriction")) {
            String id = fileEntry.getKey();
            try {
                if (ConfigInit.CONFIG.dataMode != LevelZRefabricatedConfig.DataMode.CUSTOM
                        && !ConfigInit.CONFIG.defaultRestrictions && isDefaultFile(id)) {
                    LOGGER.debug("Skipping default restriction file: {}", id);
                    continue;
                }

                LOGGER.debug("Reading restriction file: {}", id);

                JsonObject data = fileEntry.getValue();

                for (String entryKey : data.keySet()) {
                    ENTRIES.add(new RestrictionEntry(id, entryKey, data.get(entryKey).toString()));
                }

                if (ConfigInit.CONFIG.dataMode == LevelZRefabricatedConfig.DataMode.CUSTOM && ConfigInit.CONFIG.perItemRestrictions && isPerItemFile(id)) {
                    handlePerItemFile(id, data);
                    continue;
                }

                Map<String, Integer> skillKeyIdMap = new HashMap<>();
                    for (Skill skill : LevelManager.SKILLS.values()) {
                        skillKeyIdMap.put(skill.getKey(), skill.getId());
                    }

                    for (String mapKey : data.keySet()) {
                        JsonObject restrictionJsonObject = data.getAsJsonObject(mapKey);
                        Map<Integer, Integer> skillLevelRestrictions = new HashMap<>();
                        boolean replace = restrictionJsonObject.has("replace") && restrictionJsonObject.get("replace").getAsBoolean();

                        LOGGER.debug("Processing restriction entry: {} | replace={}", mapKey, replace);

                        if (!restrictionJsonObject.has("skills") || !restrictionJsonObject.get("skills").isJsonObject()) {
                            if (!restrictionJsonObject.has("level")) {
                                LOGGER.warn("Restriction {} does not contain a valid skills object or level.", mapKey);
                                continue;
                            }
                        }

                        if (restrictionJsonObject.has("skills") && restrictionJsonObject.get("skills").isJsonObject()) {
                            JsonObject skillRestrictions = restrictionJsonObject.getAsJsonObject("skills");
                            for (String skillKey : skillRestrictions.keySet()) {
                                if (skillKeyIdMap.containsKey(skillKey)) {
                                    int skillId = skillKeyIdMap.get(skillKey);
                                    int requiredLevel = skillRestrictions.get(skillKey).getAsInt();
                                    skillLevelRestrictions.put(skillId, requiredLevel);

                                    LOGGER.debug(" - skill '{}' resolved to id={} with requiredLevel={}", skillKey, skillId, requiredLevel);
                                } else {
                                    LOGGER.warn("Restriction {} contains an unrecognized skill called {}", mapKey, skillKey);
                                }
                            }
                        }

                        int requiredOverallLevel = 0;
                        if (restrictionJsonObject.has("level")) {
                            requiredOverallLevel = restrictionJsonObject.get("level").getAsInt();
                            LOGGER.debug(" - overall level requirement: {}", requiredOverallLevel);
                        }

                        if (skillLevelRestrictions.isEmpty() && requiredOverallLevel == 0) {
                            LOGGER.warn("Restriction {} does not contain any valid skills or level requirement.", mapKey);
                            continue;
                        }

                        LOGGER.debug("Restriction {} accepted with {} skill requirement(s).", mapKey, skillLevelRestrictions.size());

                        if (restrictionJsonObject.has("blocks")) {
                            for (JsonElement blockElement : restrictionJsonObject.getAsJsonArray("blocks")) {
                                Identifier blockIdentifier = Identifier.parse(blockElement.getAsString());
                                if (BuiltInRegistries.BLOCK.containsKey(blockIdentifier)) {
                                    int blockRawId = BuiltInRegistries.BLOCK.getId(BuiltInRegistries.BLOCK.getValue(blockIdentifier));

                                    if (blockList.contains(blockRawId)) {
                                        continue;
                                    }
                                    if (replace) {
                                        blockList.add(blockRawId);
                                    }
                                    LevelManager.BLOCK_RESTRICTIONS.put(blockRawId, new PlayerRestriction(blockRawId, skillLevelRestrictions, requiredOverallLevel));

                                    LOGGER.debug(" - block restriction added: {} -> rawId={}", blockIdentifier, blockRawId);
                                } else {
                                    LOGGER.warn("Restriction {} contains an unrecognized block id called {}", mapKey, blockIdentifier);
                                }
                            }
                        }

                        if (restrictionJsonObject.has("crafting")) {
                            for (JsonElement craftingElement : restrictionJsonObject.getAsJsonArray("crafting")) {
                                Identifier craftingIdentifier = Identifier.parse(craftingElement.getAsString());
                                if (BuiltInRegistries.ITEM.containsKey(craftingIdentifier)) {
                                    int craftingRawId = BuiltInRegistries.ITEM.getId(BuiltInRegistries.ITEM.getValue(craftingIdentifier));

                                    if (craftingList.contains(craftingRawId)) {
                                        continue;
                                    }
                                    if (replace) {
                                        craftingList.add(craftingRawId);
                                    }
                                    LevelManager.CRAFTING_RESTRICTIONS.put(craftingRawId, new PlayerRestriction(craftingRawId, skillLevelRestrictions, requiredOverallLevel));

                                    LOGGER.debug(" - crafting restriction added: {} -> rawId={}", craftingIdentifier, craftingRawId);
                                } else {
                                    LOGGER.warn("Restriction {} contains an unrecognized crafting id called {}", mapKey, craftingIdentifier);
                                }
                            }
                        }

                        if (restrictionJsonObject.has("entities")) {
                            for (JsonElement entityElement : restrictionJsonObject.getAsJsonArray("entities")) {
                                Identifier entityIdentifier = Identifier.parse(entityElement.getAsString());
                                if (BuiltInRegistries.ENTITY_TYPE.containsKey(entityIdentifier)) {
                                    int entityRawId = BuiltInRegistries.ENTITY_TYPE.getId(BuiltInRegistries.ENTITY_TYPE.getValue(entityIdentifier));

                                    if (entityList.contains(entityRawId)) {
                                        continue;
                                    }
                                    if (replace) {
                                        entityList.add(entityRawId);
                                    }
                                    LevelManager.ENTITY_RESTRICTIONS.put(entityRawId, new PlayerRestriction(entityRawId, skillLevelRestrictions, requiredOverallLevel));

                                    LOGGER.debug(" - entity restriction added: {} -> rawId={}", entityIdentifier, entityRawId);
                                } else {
                                    LOGGER.warn("Restriction {} contains an unrecognized entity id called {}", mapKey, entityIdentifier);
                                }
                            }
                        }

                        if (restrictionJsonObject.has("items")) {
                            for (JsonElement itemElement : restrictionJsonObject.getAsJsonArray("items")) {
                                Identifier itemIdentifier = Identifier.parse(itemElement.getAsString());
                                if (BuiltInRegistries.ITEM.containsKey(itemIdentifier)) {
                                    int itemRawId = BuiltInRegistries.ITEM.getId(BuiltInRegistries.ITEM.getValue(itemIdentifier));

                                    if (itemList.contains(itemRawId)) {
                                        continue;
                                    }
                                    if (replace) {
                                        itemList.add(itemRawId);
                                    }
                                    LevelManager.ITEM_RESTRICTIONS.put(itemRawId, new PlayerRestriction(itemRawId, skillLevelRestrictions, requiredOverallLevel));

                                    LOGGER.debug(" - item restriction added: {} -> rawId={}", itemIdentifier, itemRawId);
                                } else {
                                    LOGGER.warn("Restriction {} contains an unrecognized item id called {}", mapKey, itemIdentifier);
                                }
                            }
                        }

                        if (restrictionJsonObject.has("potions")) {
                            for (JsonElement itemElement : restrictionJsonObject.getAsJsonArray("potions")) {

                                Identifier itemIdentifier = Identifier.parse(itemElement.getAsString());

                                if (BuiltInRegistries.POTION.containsKey(itemIdentifier)) {
                                    int itemRawId = BuiltInRegistries.POTION.getId(BuiltInRegistries.POTION.getValue(itemIdentifier));

                                    if (potionList.contains(itemRawId)) {
                                        continue;
                                    }
                                    if (replace) {
                                        potionList.add(itemRawId);
                                    }

                                    LevelManager.POTION_RESTRICTIONS.put(itemRawId, new PlayerRestriction(itemRawId, skillLevelRestrictions, requiredOverallLevel));

                                    LOGGER.debug(" - [SUCCESS] potion restriction added: {} -> rawId={}", itemIdentifier, itemRawId);
                                } else {

                                    LOGGER.warn("Restriction {} contains an unrecognized potion id called {}", mapKey, itemIdentifier);
                                }
                            }
                        }

                        if (restrictionJsonObject.has("mining")) {
                            for (JsonElement miningElement : restrictionJsonObject.getAsJsonArray("mining")) {
                                Identifier miningIdentifier = Identifier.parse(miningElement.getAsString());
                                if (BuiltInRegistries.BLOCK.containsKey(miningIdentifier)) {
                                    int miningRawId = BuiltInRegistries.BLOCK.getId(BuiltInRegistries.BLOCK.getValue(miningIdentifier));

                                    if (miningList.contains(miningRawId)) {
                                        continue;
                                    }
                                    if (replace) {
                                        miningList.add(miningRawId);
                                    }
                                    LevelManager.MINING_RESTRICTIONS.put(miningRawId, new PlayerRestriction(miningRawId, skillLevelRestrictions, requiredOverallLevel));

                                    LOGGER.debug(" - mining restriction added: {} -> rawId={}", miningIdentifier, miningRawId);
                                } else {
                                    LOGGER.warn("Restriction {} contains an unrecognized mining id called {}", mapKey, miningIdentifier);
                                }
                            }
                        }

                        if (restrictionJsonObject.has("enchantments")) {
                            JsonObject enchantmentObject = restrictionJsonObject.getAsJsonObject("enchantments");
                            for (String enchantment : enchantmentObject.keySet()) {
                                Identifier enchantmentIdentifier = Identifier.parse(enchantment);
                                int level = enchantmentObject.get(enchantment).getAsInt();

                                if (EnchantmentRegistry.containsId(enchantmentIdentifier, level)) {
                                    int enchantmentRawId = EnchantmentRegistry.getId(enchantmentIdentifier, level);

                                    if (enchantmentList.contains(enchantmentRawId)) {
                                        continue;
                                    }
                                    if (replace) {
                                        enchantmentList.add(enchantmentRawId);
                                    }
                                    LevelManager.ENCHANTMENT_RESTRICTIONS.put(enchantmentRawId, new PlayerRestriction(enchantmentRawId, skillLevelRestrictions, requiredOverallLevel));

                                    LOGGER.debug(" - enchantment restriction added: {} level={} -> rawId={}", enchantmentIdentifier, level, enchantmentRawId);
                                    for (Map.Entry<Integer, Integer> entry : skillLevelRestrictions.entrySet()) {
                                        Skill skill = LevelManager.SKILLS.get(entry.getKey());
                                        String skillName = skill != null ? skill.getKey() : "unknown";
                                        LOGGER.debug("   * skill={} (id={}) requiredLevel={}", skillName, entry.getKey(), entry.getValue());
                                    }
                                } else {
                                    LOGGER.warn("Restriction {} contains an unrecognized enchantment id called {}", mapKey, enchantmentIdentifier);
                                }
                            }
                        }
                    }
            } catch (Exception e) {
                LOGGER.error("Error occurred while loading resource {}. {}", id, e);
            }
        }

        LOGGER.info("Restrictions loaded: blocks={} crafting={} entities={} items={} potions={} mining={} enchantments={}",
                LevelManager.BLOCK_RESTRICTIONS.size(), LevelManager.CRAFTING_RESTRICTIONS.size(),
                LevelManager.ENTITY_RESTRICTIONS.size(), LevelManager.ITEM_RESTRICTIONS.size(),
                LevelManager.POTION_RESTRICTIONS.size(), LevelManager.MINING_RESTRICTIONS.size(),
                LevelManager.ENCHANTMENT_RESTRICTIONS.size());
        applyEditorOverrides();
    }

    private void applyEditorOverrides() {
        if (ConfigInit.CONFIG.dataMode == LevelZRefabricatedConfig.DataMode.CUSTOM && ConfigInit.CONFIG.perItemRestrictions) {
            LOGGER.warn("Editor overrides are not applied in per-item restriction mode.");
            return;
        }
        JsonObject overrides = RestrictionOverrides.read(null);
        if (overrides == null) {
            return;
        }
        Map<String, Integer> skillKeyIdMap = new HashMap<>();
        for (Skill skill : LevelManager.SKILLS.values()) {
            skillKeyIdMap.put(skill.getKey(), skill.getId());
        }
        for (String mapKey : overrides.keySet()) {
            JsonElement element = overrides.get(mapKey);
            ENTRIES.add(new RestrictionEntry(RestrictionOverrides.SOURCE, mapKey, element.toString()));
            applyOverride(mapKey, element, skillKeyIdMap);
        }
    }

    private void applyOverride(String mapKey, JsonElement element, Map<String, Integer> skillKeyIdMap) {
        String source = getOverrideSource(mapKey);
        if (!element.isJsonObject()) {
            DatapackErrors.report("Restriction {} has to be a json object.", source);
            return;
        }
        JsonObject restrictionJsonObject = element.getAsJsonObject();
        boolean remove = restrictionJsonObject.has("remove") && restrictionJsonObject.get("remove").getAsBoolean();
        Map<Integer, Integer> skillLevelRestrictions = new HashMap<>();
        if (!remove) {
            if (!restrictionJsonObject.has("skills") || !restrictionJsonObject.get("skills").isJsonObject()) {
                DatapackErrors.report("Restriction {} is missing the \"skills\" object.", source);
                return;
            }
            JsonObject skillRestrictions = restrictionJsonObject.getAsJsonObject("skills");
            for (String skillKey : skillRestrictions.keySet()) {
                if (skillKeyIdMap.containsKey(skillKey)) {
                    skillLevelRestrictions.put(skillKeyIdMap.get(skillKey), skillRestrictions.get(skillKey).getAsInt());
                } else {
                    DatapackErrors.report("Restriction {} contains the unknown skill {}.", source, skillKey);
                }
            }
            if (skillLevelRestrictions.isEmpty()) {
                DatapackErrors.report("Restriction {} does not contain any valid skills.", source);
                return;
            }
        }

        applyOverrideEntries(restrictionJsonObject, "blocks", BuiltInRegistries.BLOCK, LevelManager.BLOCK_RESTRICTIONS, remove, skillLevelRestrictions, source);
        applyOverrideEntries(restrictionJsonObject, "crafting", BuiltInRegistries.ITEM, LevelManager.CRAFTING_RESTRICTIONS, remove, skillLevelRestrictions, source);
        applyOverrideEntries(restrictionJsonObject, "entities", BuiltInRegistries.ENTITY_TYPE, LevelManager.ENTITY_RESTRICTIONS, remove, skillLevelRestrictions, source);
        applyOverrideEntries(restrictionJsonObject, "items", BuiltInRegistries.ITEM, LevelManager.ITEM_RESTRICTIONS, remove, skillLevelRestrictions, source);
        applyOverrideEntries(restrictionJsonObject, "potions", BuiltInRegistries.POTION, LevelManager.POTION_RESTRICTIONS, remove, skillLevelRestrictions, source);
        applyOverrideEntries(restrictionJsonObject, "mining", BuiltInRegistries.BLOCK, LevelManager.MINING_RESTRICTIONS, remove, skillLevelRestrictions, source);
        applyOverrideEnchantments(restrictionJsonObject, LevelManager.ENCHANTMENT_RESTRICTIONS, remove, skillLevelRestrictions, source);
    }

    private <T> void applyOverrideEntries(JsonObject restrictionJsonObject, String type, net.minecraft.core.Registry<T> registry, Map<Integer, PlayerRestriction> restrictions, boolean remove,
                                          Map<Integer, Integer> skillLevelRestrictions, String source) {
        if (!restrictionJsonObject.has(type)) {
            return;
        }
        if (!restrictionJsonObject.get(type).isJsonArray()) {
            DatapackErrors.report("\"{}\" of restriction {} has to be a list.", type, source);
            return;
        }
        for (JsonElement entryElement : restrictionJsonObject.getAsJsonArray(type)) {
            String entry = entryElement.getAsString();
            if (entry.startsWith("#")) {
                DatapackErrors.report("Restriction {} contains the tag {} in \"{}\", tags are not supported by the editor overrides.", source, entry, type);
                continue;
            }
            Identifier identifier = Identifier.tryParse(entry);
            if (identifier == null || !registry.containsKey(identifier)) {
                DatapackErrors.report("Restriction {} contains the unknown id {} in \"{}\".", source, entry, type);
                continue;
            }
            int rawId = registry.getId(registry.getValue(identifier));
            if (remove) {
                restrictions.remove(rawId);
            } else {
                restrictions.put(rawId, new PlayerRestriction(rawId, skillLevelRestrictions));
            }
        }
    }

    private void applyOverrideEnchantments(JsonObject restrictionJsonObject, Map<Integer, PlayerRestriction> restrictions, boolean remove, Map<Integer, Integer> skillLevelRestrictions, String source) {
        if (!restrictionJsonObject.has("enchantments")) {
            return;
        }
        if (!restrictionJsonObject.get("enchantments").isJsonObject()) {
            DatapackErrors.report("\"enchantments\" of restriction {} has to be an object like {\"minecraft:sharpness\": 1}.", source);
            return;
        }
        JsonObject enchantmentObject = restrictionJsonObject.getAsJsonObject("enchantments");
        for (String enchantment : enchantmentObject.keySet()) {
            int level = enchantmentObject.get(enchantment).getAsInt();
            Identifier enchantmentIdentifier = Identifier.tryParse(enchantment);
            if (enchantmentIdentifier != null && EnchantmentRegistry.containsId(enchantmentIdentifier, level)) {
                int rawId = EnchantmentRegistry.getId(enchantmentIdentifier, level);
                if (remove) {
                    restrictions.remove(rawId);
                } else {
                    restrictions.put(rawId, new PlayerRestriction(rawId, skillLevelRestrictions));
                }
            } else {
                DatapackErrors.report("Restriction {} contains the unknown enchantment {} or level {} is above its max level.", source, enchantment, level);
            }
        }
    }

    public static String getOverrideSource(String mapKey) {
        return mapKey + " in " + RestrictionOverrides.SOURCE;
    }

    public static void reloadRestrictions(MinecraftServer server) {
        reloadNow(server);
        for (ServerPlayer serverPlayer : server.getPlayerList().getPlayers()) {
            PacketHelper.syncEnchantments(serverPlayer);
            PacketHelper.updateRestrictions(serverPlayer);
        }
    }

    private boolean isDefaultFile(String id) {
        return id.equals("default.json") || id.endsWith("/default.json") || id.endsWith("\\default.json");
    }

    private List<Map.Entry<String, JsonObject>> loadJsonFiles(ResourceManager manager, String folder) {
        List<Map.Entry<String, JsonObject>> result = new ArrayList<>();
        boolean custom = ConfigInit.CONFIG.dataMode == LevelZRefabricatedConfig.DataMode.CUSTOM;

        if (!custom) {
            manager.listResources(folder, id -> id.getPath().endsWith(".json")).forEach((id, resourceRef) -> {
                try (InputStream stream = resourceRef.open()) {
                    JsonObject data = JsonParser.parseReader(new InputStreamReader(stream)).getAsJsonObject();
                    result.add(Map.entry(id.getPath(), data));
                } catch (Exception e) {
                    LOGGER.error("Error occurred while loading resource {}. {}", id, e.toString());
                }
            });
            return result;
        }

        Path configDir = FabricLoader.getInstance().getConfigDir().resolve("levelz").resolve(folder);
        try {
            Files.createDirectories(configDir);
            try (Stream<Path> files = Files.list(configDir)) {
                files.sorted().forEach(path -> {
                    String fileName = path.getFileName().toString();
                    if (!fileName.endsWith(".json")) {
                        return;
                    }

                    if (folder.equals("restriction")
                            && ConfigInit.CONFIG.perItemRestrictions != isPerItemFile(fileName)) {
                        LOGGER.debug("Skipping restriction file {} (format does not match perItemRestrictions={})",
                                fileName, ConfigInit.CONFIG.perItemRestrictions);
                        return;
                    }
                    try (InputStream stream = Files.newInputStream(path)) {
                        JsonObject data = JsonParser.parseReader(new InputStreamReader(stream)).getAsJsonObject();
                        result.add(Map.entry(fileName, data));
                    } catch (Exception e) {
                        LOGGER.error("Error occurred while loading config file {}. {}", path, e.toString());
                    }
                });
            }
        } catch (IOException e) {
            LOGGER.error("Error occurred while accessing config folder {}. {}", configDir, e.toString());
        }

        return result;
    }

    private List<Map.Entry<String, JsonObject>> loadJsonFilesFromDatapack(ResourceManager manager, String folder) {
        List<Map.Entry<String, JsonObject>> result = new ArrayList<>();
        manager.listResources(folder, id -> id.getPath().endsWith(".json")).forEach((id, resourceRef) -> {
            try (InputStream stream = resourceRef.open()) {
                JsonObject data = JsonParser.parseReader(new InputStreamReader(stream)).getAsJsonObject();
                result.add(Map.entry(id.getPath(), data));
            } catch (Exception e) {
                LOGGER.error("Error occurred while loading resource {}. {}", id, e.toString());
            }
        });
        return result;
    }

    private static boolean isPerItemFile(String id) {
        String n = id.toLowerCase();
        return n.endsWith("item.json") || n.endsWith("block.json") || n.endsWith("crafting.json") || n.endsWith("entity.json") || n.endsWith("potion.json") || n.endsWith("mining.json") || n.endsWith("enchantment.json") || n.endsWith("enchantments.json");
    }

    private void handlePerItemFile(String fileName, JsonObject data) {
        Map<String, Integer> skillKeyIdMap = new HashMap<>();
        for (Skill skill : LevelManager.SKILLS.values()) {
            skillKeyIdMap.put(skill.getKey(), skill.getId());
        }
        String lower = fileName.toLowerCase();
        for (String itemKey : data.keySet()) {
            JsonObject obj = data.getAsJsonObject(itemKey);
            Map<Integer, Integer> skillLevels = new HashMap<>();
            int overall = 0;
            if (obj.has("level")) {
                overall = obj.get("level").getAsInt();
            }
            if (obj.has("skills") && obj.get("skills").isJsonObject()) {
                JsonObject sk = obj.getAsJsonObject("skills");
                for (String skKey : sk.keySet()) {
                    Integer sid = skillKeyIdMap.get(skKey);
                    if (sid != null) {
                        skillLevels.put(sid, sk.get(skKey).getAsInt());
                    }
                }
            }
            if (skillLevels.isEmpty() && overall == 0) {
                continue;
            }
            PlayerRestriction pr = new PlayerRestriction(0, skillLevels, overall);
            try {
                if (lower.endsWith("block.json")) {
                    Identifier id = Identifier.parse(itemKey);
                    if (BuiltInRegistries.BLOCK.containsKey(id)) {
                        int raw = BuiltInRegistries.BLOCK.getId(BuiltInRegistries.BLOCK.getValue(id));
                        LevelManager.BLOCK_RESTRICTIONS.put(raw, new PlayerRestriction(raw, skillLevels, overall));
                    }
                } else if (lower.endsWith("crafting.json")) {
                    Identifier id = Identifier.parse(itemKey);
                    if (BuiltInRegistries.ITEM.containsKey(id)) {
                        int raw = BuiltInRegistries.ITEM.getId(BuiltInRegistries.ITEM.getValue(id));
                        LevelManager.CRAFTING_RESTRICTIONS.put(raw, new PlayerRestriction(raw, skillLevels, overall));
                    }
                } else if (lower.endsWith("entity.json") || lower.endsWith("entities.json")) {
                    Identifier id = Identifier.parse(itemKey);
                    if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                        int raw = BuiltInRegistries.ENTITY_TYPE.getId(BuiltInRegistries.ENTITY_TYPE.getValue(id));
                        LevelManager.ENTITY_RESTRICTIONS.put(raw, new PlayerRestriction(raw, skillLevels, overall));
                    }
                } else if (lower.endsWith("item.json") || lower.endsWith("items.json")) {
                    Identifier id = Identifier.parse(itemKey);
                    if (BuiltInRegistries.ITEM.containsKey(id)) {
                        int raw = BuiltInRegistries.ITEM.getId(BuiltInRegistries.ITEM.getValue(id));
                        LevelManager.ITEM_RESTRICTIONS.put(raw, new PlayerRestriction(raw, skillLevels, overall));
                    }
                } else if (lower.endsWith("potion.json") || lower.endsWith("potions.json")) {
                    Identifier id = Identifier.parse(itemKey);
                    if (BuiltInRegistries.POTION.containsKey(id)) {
                        int raw = BuiltInRegistries.POTION.getId(BuiltInRegistries.POTION.getValue(id));
                        LevelManager.POTION_RESTRICTIONS.put(raw, new PlayerRestriction(raw, skillLevels, overall));
                    }
                } else if (lower.endsWith("mining.json")) {
                    Identifier id = Identifier.parse(itemKey);
                    if (BuiltInRegistries.BLOCK.containsKey(id)) {
                        int raw = BuiltInRegistries.BLOCK.getId(BuiltInRegistries.BLOCK.getValue(id));
                        LevelManager.MINING_RESTRICTIONS.put(raw, new PlayerRestriction(raw, skillLevels, overall));
                    }
                } else if (lower.endsWith("enchantment.json") || lower.endsWith("enchantments.json") || lower.endsWith("enchantment.json")) {
                    String enchKey = itemKey;
                    int lvl = 1;
                    if (enchKey.contains(":")) {
                        String[] parts = enchKey.split(":");
                        if (parts.length == 3) {
                            try {
                                lvl = Integer.parseInt(parts[2]);
                                enchKey = parts[0] + ":" + parts[1];
                            } catch (Exception ignored) {
                            }
                        }
                    }
                    if (obj.has("max_level")) {
                        lvl = obj.get("max_level").getAsInt();
                    } else if (obj.has("level")) {

                    }
                    Identifier eid = Identifier.parse(enchKey);
                    if (EnchantmentRegistry.containsId(eid, lvl)) {
                        int raw = EnchantmentRegistry.getId(eid, lvl);
                        LevelManager.ENCHANTMENT_RESTRICTIONS.put(raw, new PlayerRestriction(raw, skillLevels, overall));
                    }
                }
            } catch (Exception e) {
                LOGGER.warn("Per-item entry {} in {} failed: {}", itemKey, fileName, e.toString());
            }
        }
    }
}
