package com.solr98.beyondintegration.feature.bounty;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 从 Bountiful 悬赏物品读取需求列表。
 *
 * <p>Bountiful 1.20.1 把整份 {@code BountyData} 序列化成 JSON 字符串塞在
 * 物品 NBT 的 {@code bountiful:bounty_data} 里，形如：
 * <pre>{"objectives":[{"id":"...","logicId":"bountiful:item","content":"minecraft:iron_ingot","amount":8,"current":3}], ...}</pre>
 * 这里只取 {@code objectives}，字段缺失按 0 / 空串处理，解析失败整体放弃（返回空表，
 * 调用方据此退回 Bountiful 原逻辑）。
 */
public final class BountyObjectives {

    private static final Logger LOGGER = LoggerFactory.getLogger("BeyondIntegration/Bounty");

    /** Bountiful 存放 BountyData JSON 的 NBT 键。 */
    public static final String BOUNTY_DATA_KEY = "bountiful:bounty_data";

    private BountyObjectives() {
    }

    public static List<BountyObjective> parse(ItemStack bounty) {
        List<BountyObjective> out = new ArrayList<>();
        if (bounty == null || bounty.isEmpty()) {
            return out;
        }
        CompoundTag tag = bounty.getTag();
        if (tag == null || !tag.contains(BOUNTY_DATA_KEY, Tag.TAG_STRING)) {
            LOGGER.debug("悬赏需求解析：物品 NBT 里没有 {} 字符串标签", BOUNTY_DATA_KEY);
            return out;
        }
        String json = tag.getString(BOUNTY_DATA_KEY);
        if (json.isEmpty()) {
            LOGGER.debug("悬赏需求解析：{} 为空串", BOUNTY_DATA_KEY);
            return out;
        }
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonElement objectivesElement = root.get("objectives");
            if (objectivesElement == null || !objectivesElement.isJsonArray()) {
                LOGGER.debug("悬赏需求解析：JSON 里没有 objectives 数组（{} 字符）", json.length());
                return out;
            }
            JsonArray objectives = objectivesElement.getAsJsonArray();
            for (JsonElement element : objectives) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject obj = element.getAsJsonObject();
                String id = stringOf(obj, "id");
                String logicId = stringOf(obj, "logicId");
                String content = stringOf(obj, "content");
                int amount = intOf(obj, "amount");
                int current = intOf(obj, "current");
                out.add(new BountyObjective(id, BountyObjective.kindOf(logicId), content, amount, current));
            }
            LOGGER.debug("悬赏需求解析：{} 条（JSON {} 字符）", out.size(), json.length());
        } catch (Exception e) {
            LOGGER.warn("解析悬赏需求失败，退回 Bountiful 原逻辑", e);
            out.clear();
        }
        return out;
    }

    private static String stringOf(JsonObject obj, String key) {
        JsonElement element = obj.get(key);
        return element == null || element.isJsonNull() ? "" : element.getAsString();
    }

    private static int intOf(JsonObject obj, String key) {
        JsonElement element = obj.get(key);
        try {
            return element == null || element.isJsonNull() ? 0 : element.getAsInt();
        } catch (Exception e) {
            return 0;
        }
    }
}
