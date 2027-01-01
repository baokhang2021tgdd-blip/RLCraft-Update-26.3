package dev.rlcraft.extreme.survival.firstaid;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.util.Numbers;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * 27-slot anatomical GUI displaying all 8 First Aid body regions.
 * Players holding a healing item (bandage/golden apple) can click a region to heal it directly.
 */
public final class FirstAidGui implements InventoryHolder {

    private final Inventory inventory;

    public FirstAidGui(RLCraftPlugin plugin, FirstAidService service, Player player) {
        MessageService msg = plugin.messages();
        this.inventory = Bukkit.createInventory(this, 27,
                msg.parse("<dark_red><bold>✚ TRẠNG THÁI CƠ THỂ</bold></dark_red>"));

        ItemStack filler = makeFiller();
        for (int i = 0; i < 27; i++) {
            inventory.setItem(i, filler);
        }

        for (BodyPart part : BodyPart.values()) {
            double hp = service.getHp(player, part);
            double max = service.getMaxHp(part);
            double ratio = max > 0 ? hp / max : 0.0;

            Material mat = ratio <= 0.001 ? Material.BLACK_STAINED_GLASS_PANE
                    : ratio < 0.35 ? Material.RED_STAINED_GLASS_PANE
                    : ratio < 0.70 ? Material.ORANGE_STAINED_GLASS_PANE
                    : ratio < 0.99 ? Material.YELLOW_STAINED_GLASS_PANE
                    : Material.LIME_STAINED_GLASS_PANE;

            String color = ratio <= 0.001 ? "<dark_red>"
                    : ratio < 0.35 ? "<red>"
                    : ratio < 0.70 ? "<gold>"
                    : ratio < 0.99 ? "<yellow>"
                    : "<green>";

            ItemStack item = new ItemStack(mat);
            ItemMeta meta = item.getItemMeta();
            meta.displayName(msg.parseItemText(color + "<bold>" + part.displayName() + "</bold>"));
            List<Component> lore = new ArrayList<>();
            lore.add(msg.parseItemText("<gray>Máu: " + color + Numbers.oneDecimal(hp)
                    + "<dark_gray>/<gray>" + Numbers.oneDecimal(max)));
            if (part.critical()) {
                lore.add(msg.parseItemText("<red>⚠ Vùng chí mạng (về 0 = tử vong)"));
            } else if (part.overflowParent() != null) {
                lore.add(msg.parseItemText("<dark_gray>Sát thương tràn → " + part.overflowParent().displayName()));
            }
            lore.add(msg.parseItemText("<gray>Nhấp khi cầm <green>Băng Gạc</green> để chữa vùng này."));
            meta.lore(lore);
            item.setItemMeta(meta);
            inventory.setItem(part.guiSlot(), item);
        }
    }

    private static ItemStack makeFiller() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        meta.displayName(Component.empty());
        pane.setItemMeta(meta);
        return pane;
    }

    public static BodyPart partForSlot(int slot) {
        for (BodyPart p : BodyPart.values()) {
            if (p.guiSlot() == slot) {
                return p;
            }
        }
        return null;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
