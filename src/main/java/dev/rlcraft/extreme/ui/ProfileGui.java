package dev.rlcraft.extreme.ui;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.util.Numbers;
import dev.rlcraft.extreme.data.PlayerProfile;
import dev.rlcraft.extreme.progression.ProgressionService;
import dev.rlcraft.extreme.progression.SkillType;
import dev.rlcraft.extreme.survival.condition.BodyCondition;
import dev.rlcraft.extreme.survival.temperature.TemperatureService;
import dev.rlcraft.extreme.survival.thirst.ThirstService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Minimal fantasy-dark 27-slot profile & RPG skills GUI. */
final class ProfileGui implements InventoryHolder {

    private Inventory inventory;

    private ProfileGui() {
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    static void open(RLCraftPlugin plugin, Player viewer, Player target) {
        MessageService msg = plugin.messages();
        Component title = msg.parse("<dark_gray>⚔ <gradient:#d63031:#800000><bold>Hồ Sơ: " + target.getName() + "</bold></gradient>");
        ProfileGui holder = new ProfileGui();
        Inventory inv = Bukkit.createInventory(holder, 27, title);
        holder.inventory = inv;
        holder.fill(plugin, inv, target);
        viewer.openInventory(inv);
    }

    private void fill(RLCraftPlugin plugin, Inventory inv, Player target) {
        MessageService msg = plugin.messages();
        ItemStack pane = item(msg, Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, pane);
        }

        PlayerProfile profile = plugin.data().getOrCreate(target);
        String tempColor = plugin.services().get(TemperatureService.class)
                .map(t -> t.colorTag(profile.temperature())).orElse("<white>");
        String tempLabel = plugin.services().get(TemperatureService.class)
                .map(t -> t.statusLabel(profile.temperature())).orElse("Bình thường");
        String thirstColor = plugin.services().get(ThirstService.class)
                .map(t -> t.colorTag(profile.thirst())).orElse("<aqua>");

        List<String> headLore = new ArrayList<>();
        headLore.add("<dark_gray>─────────────────");
        headLore.add("<gray>Nhiệt độ: " + tempColor + Numbers.oneDecimal(profile.temperature()) + "° <dark_gray>(" + tempLabel + ")");
        headLore.add("<gray>Khát nước: " + thirstColor + Numbers.oneDecimal(profile.thirst()) + "/20");
        headLore.add("<gray>Mệt mỏi: <yellow>" + Numbers.oneDecimal(profile.fatigue()) + "%");
        if (profile.conditions().isEmpty()) {
            headLore.add("<gray>Trạng thái: <green>Khỏe mạnh");
        } else {
            headLore.add("<gray>Trạng thái:");
            for (Map.Entry<String, PlayerProfile.ConditionState> e : profile.conditions().entrySet()) {
                BodyCondition bc = BodyCondition.parse(e.getKey());
                if (bc != null) {
                    headLore.add("  " + bc.colorTag() + bc.icon() + " " + bc.displayName()
                            + " <gray>Cấp " + e.getValue().level() + " (" + e.getValue().remainingSeconds() + "s)");
                }
            }
        }
        headLore.add("<dark_gray>─────────────────");

        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) skull.getItemMeta();
        if (sm != null) {
            sm.setOwningPlayer(target);
            sm.displayName(msg.parseItemText("<gold><bold>" + target.getName() + "</bold>"));
            sm.lore(headLore.stream().map(msg::parseItemText).toList());
            skull.setItemMeta(sm);
        }
        inv.setItem(4, skull);

        ProgressionService prog = plugin.services().get(ProgressionService.class).orElse(null);
        SkillType[] skills = SkillType.values();
        int[] slots = {11, 12, 13, 14, 15};
        Material[] icons = {Material.IRON_SWORD, Material.IRON_PICKAXE, Material.OAK_SAPLING, Material.SHIELD, Material.BLAZE_POWDER};

        for (int i = 0; i < skills.length; i++) {
            SkillType skill = skills[i];
            int lv = prog != null ? prog.getLevel(target, skill) : 1;
            double xp = prog != null ? prog.getXp(target, skill) : 0.0;
            double pct = prog != null ? prog.getProgress(target, skill) : 0.0;
            List<String> lore = List.of(
                    "<dark_gray>─────────────────",
                    "<gray>Cấp độ: <white><bold>" + lv + "</bold>",
                    "<gray>Tổng XP: <yellow>" + Numbers.integer(xp),
                    "<gray>Tiến độ: " + progressBar(pct) + " <white>" + (int) Math.round(pct * 100) + "%",
                    "<dark_gray>─────────────────"
            );
            inv.setItem(slots[i], item(msg, icons[i], skill.colorTag() + skill.icon() + " <bold>" + skill.displayName() + "</bold>", lore));
        }

        inv.setItem(22, item(msg, Material.BARRIER, "<red>Đóng", List.of("<gray>Nhấp để đóng giao diện.")));
    }

    private static String progressBar(double fraction) {
        int total = 10;
        int filled = (int) Math.round(Math.max(0.0, Math.min(1.0, fraction)) * total);
        return "<green>" + "▌".repeat(filled) + "<dark_gray>" + "▌".repeat(total - filled);
    }

    private static ItemStack item(MessageService msg, Material mat, String name, List<String> lore) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(msg.parseItemText(name));
            if (!lore.isEmpty()) {
                meta.lore(lore.stream().map(msg::parseItemText).toList());
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
