package dev.rlcraft.extreme.item;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.util.Keys;
import net.kyori.adventure.text.Component;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builds real {@link ItemStack}s from {@link CustomItem} definitions using Adventure and PDC. */
public final class ItemFactory {

    private ItemFactory() {
    }

    public static ItemStack build(RLCraftPlugin plugin, CustomItem def, int amount) {
        ItemStack stack = new ItemStack(def.material(), Math.max(1, Math.min(amount, 64)));
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        MessageService msg = plugin.messages();
        String nameRaw = def.displayName().contains("<") ? def.displayName() : def.rarity().colorTag() + def.displayName();
        meta.displayName(msg.parseItemText(nameRaw));

        List<Component> lore = new ArrayList<>();
        lore.add(msg.parseItemText("<dark_gray>▪ " + def.rarity().formattedTag()));
        for (String line : def.lore()) {
            lore.add(msg.parseItemText(line));
        }

        if (def.insulation() != 0) {
            lore.add(msg.parseItemText("<gold>❄ Cách nhiệt: +" + (int) def.insulation()));
        }
        if (def.cooling() != 0) {
            lore.add(msg.parseItemText("<aqua>✦ Làm mát: +" + (int) def.cooling()));
        }
        if (!def.requirements().isEmpty()) {
            StringBuilder reqLine = new StringBuilder("<dark_gray>Yêu cầu: <red>");
            boolean first = true;
            for (Map.Entry<String, Integer> e : def.requirements().entrySet()) {
                if (!first) {
                    reqLine.append(", ");
                }
                reqLine.append(skillLabel(e.getKey())).append(" ").append(e.getValue());
                first = false;
            }
            lore.add(msg.parseItemText(reqLine.toString()));
        }
        if (def.maxUses() > 0) {
            lore.add(msg.parseItemText("<gray>Lượt dùng: <aqua>" + def.maxUses() + "</aqua>/<gray>" + def.maxUses()));
        }
        if (def.cooldownSeconds() > 0) {
            lore.add(msg.parseItemText("<gray>Hồi chiêu: <yellow>" + def.cooldownSeconds() + "s"));
        }

        meta.lore(lore);

        if (def.customModelData() > 0) {
            org.bukkit.inventory.meta.components.CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
            cmd.setFloats(List.of((float) def.customModelData()));
            meta.setCustomModelDataComponent(cmd);
        }
        if (def.glint()) {
            meta.setEnchantmentGlintOverride(true);
        }
        if (def.unbreakable()) {
            meta.setUnbreakable(true);
        }
        if (def.maxStackSize() > 0 && def.maxStackSize() <= 99) {
            meta.setMaxStackSize(def.maxStackSize());
        }

        applyAttributes(meta, def);

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(Keys.ITEM_ID, PersistentDataType.STRING, def.id());
        if (def.maxUses() > 0) {
            pdc.set(Keys.ITEM_USES, PersistentDataType.INTEGER, def.maxUses());
        }

        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        stack.setItemMeta(meta);
        return stack;
    }

    private static void applyAttributes(ItemMeta meta, CustomItem def) {
        if (def.attackDamage() > 0) {
            meta.addAttributeModifier(Attribute.ATTACK_DAMAGE,
                    new AttributeModifier(Keys.key("dmg_" + def.id()), def.attackDamage(),
                            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        }
        if (def.attackSpeed() != 0) {
            meta.addAttributeModifier(Attribute.ATTACK_SPEED,
                    new AttributeModifier(Keys.key("spd_" + def.id()), def.attackSpeed(),
                            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        }
        boolean isArmor = def.category().equals("ARMOR");
        EquipmentSlotGroup armorGroup = isArmor ? EquipmentSlotGroup.ARMOR : EquipmentSlotGroup.ANY;
        if (def.armor() > 0) {
            meta.addAttributeModifier(Attribute.ARMOR,
                    new AttributeModifier(Keys.key("arm_" + def.id()), def.armor(),
                            AttributeModifier.Operation.ADD_NUMBER, armorGroup));
        }
        if (def.armorToughness() > 0) {
            meta.addAttributeModifier(Attribute.ARMOR_TOUGHNESS,
                    new AttributeModifier(Keys.key("tgh_" + def.id()), def.armorToughness(),
                            AttributeModifier.Operation.ADD_NUMBER, armorGroup));
        }
    }

    public static String skillLabel(String id) {
        return switch (id.toUpperCase(java.util.Locale.ROOT)) {
            case "ATTACK", "COMBAT" -> "Chiến đấu";
            case "DEFENSE" -> "Phòng thủ";
            case "MINING" -> "Khai khoáng";
            case "GATHERING" -> "Thu thập";
            case "FARMING" -> "Nông nghiệp";
            case "BUILDING" -> "Xây dựng";
            case "AGILITY" -> "Nhanh nhẹn";
            case "MAGIC" -> "Ma pháp";
            default -> id;
        };
    }

    /** Updates remaining uses on a reusable item (e.g. canteen) and refreshes the matching lore line. */
    public static void setUses(RLCraftPlugin plugin, ItemStack stack, CustomItem def, int uses) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return;
        }
        int clamped = Math.max(0, Math.min(uses, def.maxUses()));
        meta.getPersistentDataContainer().set(Keys.ITEM_USES, PersistentDataType.INTEGER, clamped);
        List<Component> lore = meta.lore();
        if (lore != null) {
            List<Component> updated = new ArrayList<>(lore);
            for (int i = 0; i < updated.size(); i++) {
                String plain = MessageService.plain(updated.get(i));
                if (plain.startsWith("Lượt dùng:")) {
                    updated.set(i, plugin.messages().parseItemText(
                            "<gray>Lượt dùng: <aqua>" + clamped + "</aqua>/<gray>" + def.maxUses()));
                    break;
                }
            }
            meta.lore(updated);
        }
        stack.setItemMeta(meta);
    }

    public static int getUses(ItemStack stack, CustomItem def) {
        if (stack == null || !stack.hasItemMeta()) {
            return 0;
        }
        Integer stored = stack.getItemMeta().getPersistentDataContainer().get(Keys.ITEM_USES, PersistentDataType.INTEGER);
        return stored != null ? stored : def.maxUses();
    }

    /**
     * Makes an already-issued item's custom_model_data match the current items.yml definition, so
     * items given before a resource pack / model id was configured pick up the new model.
     *
     * @return true if the stack was modified
     */
    public static boolean syncModelData(ItemStack stack, CustomItem def) {
        if (stack == null || def == null || !stack.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        org.bukkit.inventory.meta.components.CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
        List<Float> current = cmd.getFloats();
        List<Float> wanted = def.customModelData() > 0 ? List.of((float) def.customModelData()) : List.of();
        if (current.equals(wanted)) {
            return false;
        }
        cmd.setFloats(wanted);
        meta.setCustomModelDataComponent(cmd);
        stack.setItemMeta(meta);
        return true;
    }
}
