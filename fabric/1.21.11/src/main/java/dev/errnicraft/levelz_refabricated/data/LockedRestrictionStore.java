package dev.errnicraft.levelz_refabricated.data;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class LockedRestrictionStore {

    private static final Logger LOGGER = LogManager.getLogger("LevelZ");
    public static final String FILE_NAME = "locked.json";

    private static final List<String> ARRAY_CATEGORIES = List.of("blocks", "crafting", "entities", "items", "potions", "mining");

    private static Path getFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("levelz").resolve("restriction").resolve(FILE_NAME);
    }

    private static Path getPerItemFile(String type) {
        String name = switch (type) {
            case "block" -> "block.json";
            case "mine", "mining" -> "mining.json";
            case "craft", "crafting" -> "crafting.json";
            case "entity" -> "entity.json";
            case "use", "item", "items" -> "item.json";
            case "potion", "potions" -> "potion.json";
            case "enchant", "enchantment", "enchantments" -> "enchantment.json";
            default -> "item.json";
        };
        return FabricLoader.getInstance().getConfigDir().resolve("levelz").resolve("restriction").resolve(name);
    }

    private static boolean isPerItemMode() {
        try {
            return dev.errnicraft.levelz_refabricated.init.ConfigInit.CONFIG.dataMode == dev.errnicraft.levelz_refabricated.config.LevelZRefabricatedConfig.DataMode.CUSTOM && dev.errnicraft.levelz_refabricated.init.ConfigInit.CONFIG.perItemRestrictions;
        } catch (Exception e) {
            return false;
        }
    }

    private static JsonObject loadPerItem(String type) {
        Path file = getPerItemFile(type);
        if (Files.exists(file)) {
            try (InputStream stream = Files.newInputStream(file)) {
                return JsonParser.parseReader(new InputStreamReader(stream)).getAsJsonObject();
            } catch (Exception e) {
                LOGGER.error("Error occurred while loading {}. {}", file, e.toString());
            }
        }
        return new JsonObject();
    }

    private static boolean savePerItem(String type, JsonObject data) {
        Path file = getPerItemFile(type);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(data), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            LOGGER.error("Error occurred while saving {}. {}", file, e.toString());
            return false;
        }
    }

    public static JsonObject load() {
        Path file = getFile();
        if (Files.exists(file)) {
            try (InputStream stream = Files.newInputStream(file)) {
                return JsonParser.parseReader(new InputStreamReader(stream)).getAsJsonObject();
            } catch (Exception e) {
                LOGGER.error("Error occurred while loading {}. {}", file, e.toString());
            }
        }
        return new JsonObject();
    }

    public static boolean save(JsonObject data) {
        Path file = getFile();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(data), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            LOGGER.error("Error occurred while saving {}. {}", file, e.toString());
            return false;
        }
    }

    public static String categoryFor(String type) {
        return switch (type) {
            case "block" -> "blocks";
            case "mine" -> "mining";
            case "use" -> "items";
            case "craft" -> "crafting";
            case "enchant" -> "enchantments";
            case "entity" -> "entities";
            default -> "items";
        };
    }

    private static Optional<String> findEntry(JsonObject data, String targetId) {
        for (String entryName : data.keySet()) {
            JsonObject entry = data.getAsJsonObject(entryName);
            for (String category : ARRAY_CATEGORIES) {
                if (entry.has(category)) {
                    for (JsonElement element : entry.getAsJsonArray(category)) {
                        if (element.getAsString().equals(targetId)) {
                            return Optional.of(entryName);
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<String> findEnchantmentEntry(JsonObject data, String enchantId, int enchantLevel) {
        for (String entryName : data.keySet()) {
            JsonObject entry = data.getAsJsonObject(entryName);
            if (entry.has("enchantments")) {
                JsonObject enchantments = entry.getAsJsonObject("enchantments");
                if (enchantments.has(enchantId) && enchantments.get(enchantId).getAsInt() == enchantLevel) {
                    return Optional.of(entryName);
                }
            }
        }
        return Optional.empty();
    }

    public enum LockResult {
        ADDED,
        UPDATED,
        GROUPED,
        EXISTING
    }

    public static LockResult lock(String targetId, String type, String skillKey, int level, Map<String, Integer> enchantLevels) {
        if (isPerItemMode()) {
            if (type.equals("enchant") && enchantLevels != null) {
                boolean added = false;
                boolean updated = false;
                boolean grouped = false;
                for (Map.Entry<String, Integer> e : enchantLevels.entrySet()) {
                    LockResult r = lockPerItem(e.getKey() + ":" + e.getValue(), type, skillKey, level);
                    if (r == LockResult.ADDED) added = true;
                    else if (r == LockResult.UPDATED) updated = true;
                    else if (r == LockResult.GROUPED) grouped = true;
                }
                return added ? LockResult.ADDED : updated ? LockResult.UPDATED : grouped ? LockResult.GROUPED : LockResult.EXISTING;
            }
            return lockPerItem(targetId, type, skillKey, level);
        }
        JsonObject data = load();
        LockResult result;
        if (type.equals("enchant")) {
            boolean added = false;
            boolean updated = false;
            boolean grouped = false;
            for (Map.Entry<String, Integer> entry : enchantLevels.entrySet()) {
                LockResult r = lockEnchantment(data, entry.getKey(), entry.getValue(), skillKey, level);
                if (r == LockResult.ADDED) {
                    added = true;
                } else if (r == LockResult.UPDATED) {
                    updated = true;
                } else if (r == LockResult.GROUPED) {
                    grouped = true;
                }
            }
            result = added ? LockResult.ADDED : updated ? LockResult.UPDATED : grouped ? LockResult.GROUPED : LockResult.EXISTING;
        } else {
            result = lockEntry(data, categoryFor(type), targetId, skillKey, level);
        }
        save(data);
        return result;
    }

    private static LockResult lockPerItem(String targetId, String type, String skillKey, int level) {
        JsonObject data = loadPerItem(type);
        JsonObject entry = data.has(targetId) ? data.getAsJsonObject(targetId) : new JsonObject();
        LockResult result;
        if (skillKey.equals("level")) {
            if (entry.has("level") && entry.get("level").getAsInt() == level) {
                result = LockResult.EXISTING;
            } else if (entry.has("level")) {
                entry.addProperty("level", level);
                result = LockResult.UPDATED;
            } else {
                entry.addProperty("level", level);
                result = data.has(targetId) ? LockResult.GROUPED : LockResult.ADDED;
                if (!data.has(targetId)) result = LockResult.ADDED;
                else result = LockResult.GROUPED;
            }
        } else {
            JsonObject skills = entry.has("skills") ? entry.getAsJsonObject("skills") : new JsonObject();
            if (skills.has(skillKey) && skills.get(skillKey).getAsInt() == level) {
                result = LockResult.EXISTING;
            } else if (skills.has(skillKey)) {
                skills.addProperty(skillKey, level);
                result = LockResult.UPDATED;
            } else {
                skills.addProperty(skillKey, level);
                result = data.has(targetId) ? LockResult.GROUPED : LockResult.ADDED;
                if (!data.has(targetId)) result = LockResult.ADDED;
            }
            entry.add("skills", skills);
        }
        data.add(targetId, entry);
        savePerItem(type, data);
        return result;
    }

    private static LockResult lockEntry(JsonObject data, String category, String targetId, String skillKey, int level) {
        Optional<String> found = findEntry(data, targetId);
        if (found.isPresent()) {
            JsonObject entry = data.getAsJsonObject(found.get());
            LockResult result;
            if (skillKey.equals("level")) {
                result = setLevelRequirement(entry, level);
            } else {
                JsonObject skills = entry.has("skills") ? entry.getAsJsonObject("skills") : new JsonObject();
                result = setSkillRequirement(skills, skillKey, level);
                entry.add("skills", skills);
            }
            JsonArray array = entry.has(category) ? entry.getAsJsonArray(category) : new JsonArray();
            if (!contains(array, targetId)) {
                array.add(targetId);
            }
            entry.add(category, array);
            return result;
        }
        JsonObject entry = new JsonObject();
        entry.addProperty("replace", false);
        if (skillKey.equals("level")) {
            entry.addProperty("level", level);
        } else {
            JsonObject skills = new JsonObject();
            skills.addProperty(skillKey, level);
            entry.add("skills", skills);
        }
        JsonArray array = new JsonArray();
        array.add(targetId);
        entry.add(category, array);
        data.add("locked_" + targetId.replace(':', '_'), entry);
        return LockResult.ADDED;
    }

    private static LockResult lockEnchantment(JsonObject data, String enchantId, int enchantLevel, String skillKey, int level) {
        Optional<String> found = findEnchantmentEntry(data, enchantId, enchantLevel);
        if (found.isPresent()) {
            JsonObject entry = data.getAsJsonObject(found.get());
            LockResult result;
            if (skillKey.equals("level")) {
                result = setLevelRequirement(entry, level);
            } else {
                JsonObject skills = entry.has("skills") ? entry.getAsJsonObject("skills") : new JsonObject();
                result = setSkillRequirement(skills, skillKey, level);
                entry.add("skills", skills);
            }
            return result;
        }
        JsonObject entry = new JsonObject();
        entry.addProperty("replace", false);
        if (skillKey.equals("level")) {
            entry.addProperty("level", level);
        } else {
            JsonObject skills = new JsonObject();
            skills.addProperty(skillKey, level);
            entry.add("skills", skills);
        }
        JsonObject enchantments = new JsonObject();
        enchantments.addProperty(enchantId, enchantLevel);
        entry.add("enchantments", enchantments);
        data.add("locked_" + enchantId.replace(':', '_') + "_" + enchantLevel, entry);
        return LockResult.ADDED;
    }

    private static LockResult setSkillRequirement(JsonObject skills, String skillKey, int level) {
        if (skills.has(skillKey)) {
            if (skills.get(skillKey).getAsInt() == level) {
                return LockResult.EXISTING;
            } else {
                skills.addProperty(skillKey, level);
                return LockResult.UPDATED;
            }
        } else {
            skills.addProperty(skillKey, level);
            return LockResult.GROUPED;
        }
    }

    private static LockResult setLevelRequirement(JsonObject entry, int level) {
        if (entry.has("level")) {
            if (entry.get("level").getAsInt() == level) {
                return LockResult.EXISTING;
            } else {
                entry.addProperty("level", level);
                return LockResult.UPDATED;
            }
        } else {
            entry.addProperty("level", level);
            return LockResult.GROUPED;
        }
    }

    public static boolean unlock(String targetId, String type, int enchantLevel) {
        if (isPerItemMode()) {
            return unlockPerItem(targetId, type, enchantLevel);
        }
        JsonObject data = load();
        Optional<String> found = type.equals("enchant") ? findEnchantmentEntry(data, targetId, enchantLevel) : findEntry(data, targetId);
        if (found.isEmpty()) {
            return false;
        }
        JsonObject entry = data.getAsJsonObject(found.get());
        if (type.equals("enchant")) {
            JsonObject enchantments = entry.getAsJsonObject("enchantments");
            enchantments.remove(targetId);
            if (enchantments.size() == 0) {
                entry.remove("enchantments");
            }
        } else {
            String category = categoryFor(type);
            JsonArray array = entry.getAsJsonArray(category);
            for (int i = 0; i < array.size(); i++) {
                if (array.get(i).getAsString().equals(targetId)) {
                    array.remove(i);
                    break;
                }
            }
            if (array.size() == 0) {
                entry.remove(category);
            }
        }
        if (isEntryEmpty(entry)) {
            data.remove(found.get());
        }
        return save(data);
    }

    private static boolean unlockPerItem(String targetId, String type, int enchantLevel) {
        String key = type.equals("enchant") ? targetId + ":" + enchantLevel : targetId;
        if (type.equals("enchant") && targetId.contains(":")) {
            key = targetId;
        }
        JsonObject data = loadPerItem(type);
        if (!data.has(key) && !data.has(targetId)) {
            return false;
        }
        String actual = data.has(key) ? key : targetId;
        data.remove(actual);
        return savePerItem(type, data);
    }

    private static boolean isEntryEmpty(JsonObject entry) {
        for (String category : ARRAY_CATEGORIES) {
            if (entry.has(category) && entry.getAsJsonArray(category).size() > 0) {
                return false;
            }
        }
        if (entry.has("enchantments") && entry.getAsJsonObject("enchantments").size() > 0) {
            return false;
        }
        return true;
    }

    private static boolean contains(JsonArray array, String value) {
        for (JsonElement element : array) {
            if (element.getAsString().equals(value)) {
                return true;
            }
        }
        return false;
    }
}
