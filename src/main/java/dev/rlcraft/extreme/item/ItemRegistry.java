package dev.rlcraft.extreme.item;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.util.Keys;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Always-on registry of custom items defined in {@code items.yml}. Gameplay modules (survival,
 * progression, mobs, dungeons, weapons) look up items here by id.
 */
public final class ItemRegistry {

    private final RLCraftPlugin plugin;
    private final Map<String, CustomItem> items = new LinkedHashMap<>();

    public ItemRegistry(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration yaml) {
        items.clear();
        ConfigurationSection root = yaml.getConfigurationSection("items");
        if (root == null) {
            plugin.getLogger().info("items.yml không có mục 'items:'.");
            return;
        }
        int invalid = 0;
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            CustomItem item = parse(id.toLowerCase(Locale.ROOT), s);
            if (item == null) {
                invalid++;
                continue;
            }
            items.put(item.id(), item);
        }
        plugin.getLogger().info("Đã tải " + items.size() + " vật phẩm tuỳ chỉnh"
                + (invalid > 0 ? " (" + invalid + " mục lỗi đã bỏ qua)" : "") + ".");
    }

    private CustomItem parse(String id, ConfigurationSection s) {
        String materialName = s.getString("material", "PAPER").toUpperCase(Locale.ROOT);
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            plugin.getLogger().warning("[items.yml] Vật phẩm '" + id + "' có material không hợp lệ: " + materialName);
            return null;
        }

        ConfigurationSection attrs = s.getConfigurationSection("attributes");
        double damage = attrs != null ? attrs.getDouble("attack-damage", 0.0) : 0.0;
        double speed = attrs != null ? attrs.getDouble("attack-speed", 0.0) : 0.0;
        double armor = attrs != null ? attrs.getDouble("armor", 0.0) : 0.0;
        double toughness = attrs != null ? attrs.getDouble("armor-toughness", 0.0) : 0.0;
        double insulation = attrs != null ? attrs.getDouble("insulation", 0.0) : 0.0;
        double cooling = attrs != null ? attrs.getDouble("cooling", 0.0) : 0.0;

        Map<String, Integer> reqs = new LinkedHashMap<>();
        ConfigurationSection reqSection = s.getConfigurationSection("requirements");
        if (reqSection != null) {
            for (String skill : reqSection.getKeys(false)) {
                int level = reqSection.getInt(skill, 0);
                if (level > 0) {
                    reqs.put(skill.toUpperCase(Locale.ROOT), level);
                }
            }
        }

        ConfigurationSection ab = s.getConfigurationSection("ability");
        String abilityId = ab != null ? ab.getString("id", "") : "";
        double abilityPower = ab != null ? ab.getDouble("power", 1.0) : 1.0;
        int cooldown = ab != null ? ab.getInt("cooldown-seconds", s.getInt("cooldown-seconds", 0)) : s.getInt("cooldown-seconds", 0);

        ConfigurationSection act = s.getConfigurationSection("action");
        String actionId = act != null ? act.getString("type", "") : "";
        double actionVal = act != null ? act.getDouble("value", 0.0) : 0.0;
        int actionDur = act != null ? act.getInt("duration-seconds", 0) : 0;

        Map<String, Object> recipe = null;
        ConfigurationSection rec = s.getConfigurationSection("recipe");
        if (rec != null) {
            recipe = rec.getValues(true);
        }

        return new CustomItem(
                id,
                s.getString("category", "MISC").toUpperCase(Locale.ROOT),
                material,
                s.getString("name", id),
                new ArrayList<>(s.getStringList("lore")),
                Rarity.parse(s.getString("rarity", "COMMON")),
                s.getInt("custom-model-data", 0),
                s.getBoolean("glint", false),
                s.getBoolean("unbreakable", false),
                s.getInt("max-stack-size", 0),
                s.getInt("max-uses", 0),
                damage,
                speed,
                armor,
                toughness,
                insulation,
                cooling,
                Collections.unmodifiableMap(reqs),
                abilityId,
                abilityPower,
                cooldown,
                actionId,
                actionVal,
                actionDur,
                recipe
        );
    }

    public Optional<CustomItem> get(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(items.get(id.toLowerCase(Locale.ROOT)));
    }

    public Collection<CustomItem> all() {
        return Collections.unmodifiableCollection(items.values());
    }

    public List<String> ids() {
        return List.copyOf(items.keySet());
    }

    public String idOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        return meta.getPersistentDataContainer().get(Keys.ITEM_ID, PersistentDataType.STRING);
    }

    public Optional<CustomItem> resolve(ItemStack stack) {
        return get(idOf(stack));
    }

    public ItemStack create(String id, int amount) {
        CustomItem def = items.get(id.toLowerCase(Locale.ROOT));
        if (def == null) {
            return null;
        }
        return ItemFactory.build(plugin, def, amount);
    }

    public int size() {
        return items.size();
    }
}
