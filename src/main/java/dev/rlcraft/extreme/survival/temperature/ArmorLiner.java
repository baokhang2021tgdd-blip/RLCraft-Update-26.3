package dev.rlcraft.extreme.survival.temperature;

import dev.rlcraft.extreme.core.util.Keys;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;

/**
 * Armor Underwear liners (Warm, Cool, Ozzy) stored in each armor piece's PersistentDataContainer.
 * Ozzy liner automatically shifts temperature toward the comfortable 50.0 midpoint.
 */
public enum ArmorLiner {
    WARM("Lót Ấm", "<gold>", 6.0),
    COOL("Lót Mát", "<aqua>", -6.0),
    OZZY("Lót Ozzy (Tự cân bằng)", "<light_purple>", 0.0);

    public static final NamespacedKey KEY = Keys.key("armor_liner");

    private final String displayName;
    private final String colorTag;
    private final double staticOffset;

    ArmorLiner(String displayName, String colorTag, double staticOffset) {
        this.displayName = displayName;
        this.colorTag = colorTag;
        this.staticOffset = staticOffset;
    }

    public String displayName() {
        return displayName;
    }

    public String colorTag() {
        return colorTag;
    }

    public static ArmorLiner parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static ArmorLiner read(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        String raw = stack.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        return parse(raw);
    }

    public static void apply(ItemStack stack, ArmorLiner liner) {
        if (stack == null || liner == null) {
            return;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, liner.name());
        stack.setItemMeta(meta);
    }

    /** Computes the combined temperature offset contributed by all worn lined armor pieces. */
    public static double totalOffset(Player player, double currentTemp) {
        double offset = 0.0;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            ArmorLiner liner = read(armor);
            if (liner == null) {
                continue;
            }
            if (liner == OZZY) {
                double diff = 50.0 - currentTemp;
                offset += Math.max(-10.0, Math.min(10.0, diff * 0.45));
            } else {
                offset += liner.staticOffset;
            }
        }
        return offset;
    }
}
