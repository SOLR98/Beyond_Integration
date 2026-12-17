package com.solr98.beyondintegration.feature.enchant.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 合并方案的客户端存储：{@code config/beyond_integration/merge_presets.json}。
 *
 * <p>纯客户端文件（不上服务器、不进存档），支持导出/导入同格式 JSON。
 * 文件结构：
 * <pre>{"version":1,"presets":[{"name":"挖矿","rarity":"none","entries":[{"enchant":"minecraft:fortune","level":3}]}]}</pre>
 */
public final class MergePresetStore {

    private static final Logger LOGGER = LoggerFactory.getLogger("BeyondIntegration/MergePreset");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "merge_presets.json";
    private static final int FORMAT_VERSION = 1;

    /** name → preset，保留插入顺序。 */
    private static final Map<String, MergePreset> PRESETS = new LinkedHashMap<>();
    private static boolean loaded;

    private MergePresetStore() {
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("beyond_integration").resolve(FILE_NAME);
    }

    public static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        PRESETS.clear();
        Path path = file();
        if (!Files.isRegularFile(path)) {
            return;
        }
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            readInto(JsonParser.parseString(json).getAsJsonObject(), PRESETS);
        } catch (Throwable t) {
            LOGGER.warn("读取合并方案失败：{}", path, t);
        }
    }

    /** 当前全部方案（按保存顺序）。 */
    public static synchronized List<MergePreset> all() {
        ensureLoaded();
        return new ArrayList<>(PRESETS.values());
    }

    public static synchronized MergePreset byName(String name) {
        ensureLoaded();
        return PRESETS.get(name);
    }

    /** 新增/同名覆盖。 */
    public static synchronized void put(MergePreset preset) {
        ensureLoaded();
        if (preset == null || preset.name().isBlank()) {
            return;
        }
        PRESETS.put(preset.name(), preset);
        save();
    }

    public static synchronized boolean remove(String name) {
        ensureLoaded();
        boolean removed = PRESETS.remove(name) != null;
        if (removed) {
            save();
        }
        return removed;
    }

    public static synchronized void save() {
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("version", FORMAT_VERSION);
            JsonArray array = new JsonArray();
            for (MergePreset preset : PRESETS.values()) {
                array.add(toJson(preset));
            }
            root.add("presets", array);
            Files.writeString(path, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("保存合并方案失败：{}", path, e);
        }
    }

    /** 导出到指定文件（同格式 JSON）。 */
    public static synchronized boolean exportTo(Path target) {
        ensureLoaded();
        try {
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            JsonObject root = new JsonObject();
            root.addProperty("version", FORMAT_VERSION);
            JsonArray array = new JsonArray();
            for (MergePreset preset : PRESETS.values()) {
                array.add(toJson(preset));
            }
            root.add("presets", array);
            Files.writeString(target, GSON.toJson(root), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            LOGGER.warn("导出合并方案失败：{}", target, e);
            return false;
        }
    }

    /**
     * 从文件导入（同名覆盖）。
     *
     * @return 实际导入（或覆盖）的方案数；读不到返回 -1
     */
    public static synchronized int importFrom(Path source) {
        ensureLoaded();
        if (!Files.isRegularFile(source)) {
            return -1;
        }
        try {
            String json = Files.readString(source, StandardCharsets.UTF_8);
            Map<String, MergePreset> incoming = new LinkedHashMap<>();
            readInto(JsonParser.parseString(json).getAsJsonObject(), incoming);
            if (incoming.isEmpty()) {
                return 0;
            }
            PRESETS.putAll(incoming);
            save();
            return incoming.size();
        } catch (Throwable t) {
            LOGGER.warn("导入合并方案失败：{}", source, t);
            return -1;
        }
    }

    // ------------------------------------------------------------------

    private static JsonObject toJson(MergePreset preset) {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", preset.name());
        obj.addProperty("rarity", preset.rarity());
        JsonArray entries = new JsonArray();
        for (PresetEntry entry : preset.entries()) {
            JsonObject e = new JsonObject();
            e.addProperty("kind", entry.kind().name());
            e.addProperty("enchant", entry.id().toString());
            e.addProperty("level", entry.level());
            entries.add(e);
        }
        obj.add("entries", entries);
        return obj;
    }

    private static void readInto(JsonObject root, Map<String, MergePreset> out) {
        JsonElement presetsEl = root.get("presets");
        if (presetsEl == null || !presetsEl.isJsonArray()) {
            return;
        }
        for (JsonElement el : presetsEl.getAsJsonArray()) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject obj = el.getAsJsonObject();
            String name = obj.has("name") ? obj.get("name").getAsString() : "";
            if (name.isBlank()) {
                continue;
            }
            String rarity = MergePreset.normalizeRarity(obj.has("rarity") ? obj.get("rarity").getAsString() : null);
            List<PresetEntry> entries = new ArrayList<>();
            JsonElement entriesEl = obj.get("entries");
            if (entriesEl != null && entriesEl.isJsonArray()) {
                for (JsonElement entryEl : entriesEl.getAsJsonArray()) {
                    if (!entryEl.isJsonObject()) {
                        continue;
                    }
                    JsonObject e = entryEl.getAsJsonObject();
                    String enchant = e.has("enchant") ? e.get("enchant").getAsString() : "";
                    ResourceLocation id = ResourceLocation.tryParse(enchant);
                    if (id == null) {
                        continue;
                    }
                    int level = e.has("level") ? e.get("level").getAsInt() : 0;
                    EntryKind kind = EntryKind.parse(e.has("kind") ? e.get("kind").getAsString() : null);
                    entries.add(new PresetEntry(kind, id, level));
                }
            }
            out.put(name, new MergePreset(name, entries, rarity));
        }
    }
}
