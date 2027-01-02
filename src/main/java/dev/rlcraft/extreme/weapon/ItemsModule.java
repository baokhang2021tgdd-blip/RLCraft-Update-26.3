package dev.rlcraft.extreme.weapon;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.util.EffectUtil;
import dev.rlcraft.extreme.core.util.Keys;
import dev.rlcraft.extreme.item.CustomItem;
import dev.rlcraft.extreme.item.ItemFactory;
import dev.rlcraft.extreme.progression.ProgressionService;
import dev.rlcraft.extreme.progression.SkillType;
import dev.rlcraft.extreme.survival.condition.BodyCondition;
import dev.rlcraft.extreme.survival.condition.ConditionService;
import dev.rlcraft.extreme.survival.sleep.SleepService;
import dev.rlcraft.extreme.survival.temperature.TemperatureService;
import dev.rlcraft.extreme.survival.thirst.ThirstService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles custom item active abilities, consumable survival/medical actions, cooldowns,
 * dagger backstab bonus and custom crafting recipes declared in {@code items.yml}.
 */
public final class ItemsModule extends AbstractModule implements Listener {

    private final List<NamespacedKey> recipeKeys = new ArrayList<>();
    private final Map<UUID, Map<String, Long>> cooldowns = new ConcurrentHashMap<>();

    public ItemsModule(RLCraftPlugin plugin) {
        super(plugin, "items", "Vũ khí, Vật phẩm & Công thức");
    }

    @Override
    protected void onEnable() {
        listen(this);
        registerRecipes();
    }

    @Override
    protected void onReload() {
        clearRecipes();
        registerRecipes();
    }

    @Override
    protected void onDisable() {
        clearRecipes();
        cooldowns.clear();
    }

    private void clearRecipes() {
        for (NamespacedKey key : recipeKeys) {
            Bukkit.removeRecipe(key);
        }
        recipeKeys.clear();
    }

    @SuppressWarnings("unchecked")
    private void registerRecipes() {
        for (CustomItem def : plugin.items().all()) {
            Map<String, Object> rec = def.recipe();
            if (rec == null || rec.isEmpty()) {
                continue;
            }
            String type = String.valueOf(rec.getOrDefault("type", "shaped")).toLowerCase(Locale.ROOT);
            NamespacedKey key = Keys.key("recipe_" + def.id());
            Bukkit.removeRecipe(key);
            int outAmount = 1;
            Object amtObj = rec.get("amount");
            if (amtObj instanceof Number n) {
                outAmount = Math.max(1, Math.min(64, n.intValue()));
            }
            ItemStack result = ItemFactory.build(plugin, def, outAmount);

            try {
                if (type.equals("shapeless")) {
                    ShapelessRecipe recipe = new ShapelessRecipe(key, result);
                    Object ingObj = rec.get("ingredients");
                    if (ingObj instanceof List<?> list) {
                        for (Object o : list) {
                            org.bukkit.inventory.RecipeChoice choice = resolveIngredientChoice(String.valueOf(o));
                            if (choice != null) {
                                recipe.addIngredient(choice);
                            }
                        }
                    }
                    if (!recipe.getChoiceList().isEmpty()) {
                        Bukkit.addRecipe(recipe);
                        recipeKeys.add(key);
                    }
                } else {
                    Object shapeObj = rec.get("shape");
                    if (!(shapeObj instanceof List<?> shapeList) || shapeList.isEmpty()) {
                        continue;
                    }
                    ShapedRecipe recipe = new ShapedRecipe(key, result);
                    String[] rows = shapeList.stream().map(String::valueOf).toArray(String[]::new);
                    recipe.shape(rows);
                    boolean ok = false;
                    for (Map.Entry<String, Object> e : rec.entrySet()) {
                        if (!e.getKey().startsWith("keys.")) {
                            continue;
                        }
                        String ch = e.getKey().substring("keys.".length());
                        if (ch.length() != 1) continue;
                        org.bukkit.inventory.RecipeChoice choice = resolveIngredientChoice(String.valueOf(e.getValue()));
                        if (choice != null) {
                            recipe.setIngredient(ch.charAt(0), choice);
                            ok = true;
                        }
                    }
                    if (ok) {
                        Bukkit.addRecipe(recipe);
                        recipeKeys.add(key);
                    }
                }
            } catch (Exception e) {
                plugin.getLogger().warning("[items.yml] Lỗi công thức '" + def.id() + "': " + e.getMessage());
            }
        }
        plugin.getLogger().info("Đã đăng ký " + recipeKeys.size() + " công thức chế tạo tuỳ chỉnh.");
    }

    /** Resolves either a custom item id (ExactChoice) or a vanilla Material (MaterialChoice). */
    private org.bukkit.inventory.RecipeChoice resolveIngredientChoice(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String trimmed = token.trim();
        ItemStack custom = plugin.items().create(trimmed.toLowerCase(Locale.ROOT), 1);
        if (custom != null) {
            return new org.bukkit.inventory.RecipeChoice.ExactChoice(List.of(custom));
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if ("WOOL".equals(upper) || "#WOOL".equals(upper) || "TAG:WOOL".equals(upper)) {
            return new org.bukkit.inventory.RecipeChoice.MaterialChoice(org.bukkit.Tag.WOOL);
        }
        Material mat = Material.matchMaterial(upper);
        return mat != null ? new org.bukkit.inventory.RecipeChoice.MaterialChoice(mat) : null;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.worlds().allowed(player.getWorld())) {
            return;
        }
        ItemStack stack = event.getItem();
        if (stack == null || stack.getType().isAir()) {
            return;
        }
        CustomItem def = plugin.items().resolve(stack).orElse(null);
        if (def == null) {
            return;
        }

        // Check level requirement before firing action or ability
        ProgressionService prog = plugin.services().get(ProgressionService.class).orElse(null);
        if (prog != null) {
            String missing = prog.checkRequirements(player, stack);
            if (missing != null) {
                event.setCancelled(true);
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
                plugin.messages().sendThrottled(player, "progression.equipment-locked", 2_000L,
                        MessageService.ph("requirements", missing));
                return;
            }
        }

        if (def.isConsumable()) {
            event.setCancelled(true);
            handleConsumable(player, stack, def);
            return;
        }

        if (def.hasAbility()) {
            if (onCooldown(player, def)) {
                return;
            }
            if (executeAbility(player, def)) {
                setCooldown(player, def);
                event.setCancelled(true);
                if (prog != null && def.category().equals("STAFF")) {
                    prog.addXp(player, SkillType.MAGIC, 10.0);
                }
            }
        }
    }

    private void handleConsumable(Player player, ItemStack stack, CustomItem def) {
        String action = def.action().toUpperCase(Locale.ROOT);
        if (action.equals("CANTEEN_DRINK")) {
            int uses = ItemFactory.getUses(stack, def);
            if (uses <= 0) {
                plugin.messages().sendThrottled(player, "item.canteen-empty", 2_000L);
                return;
            }
            ItemFactory.setUses(plugin, stack, def, uses - 1);
            plugin.services().get(ThirstService.class).ifPresent(t -> t.restore(player, def.actionValue()));
            player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_DRINK, 0.8f, 1.0f);
            return;
        }
        if (onCooldown(player, def)) {
            return;
        }
        boolean consumed = true;
        switch (action) {
            case "BANDAGE" -> {
                plugin.services().get(ConditionService.class).ifPresent(c -> c.cure(player, BodyCondition.BLEEDING));
                var faOpt = plugin.services().get(dev.rlcraft.extreme.survival.firstaid.FirstAidService.class);
                if (faOpt.isPresent()) {
                    faOpt.get().queueBandageHeal(player);
                } else {
                    heal(player, def.actionValue());
                }
                player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.8f, 1.2f);
            }
            case "PLASTER" -> {
                var faOpt = plugin.services().get(dev.rlcraft.extreme.survival.firstaid.FirstAidService.class);
                if (faOpt.isPresent()) {
                    faOpt.get().queuePlasterHeal(player);
                } else {
                    heal(player, def.actionValue());
                }
                player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.7f, 1.4f);
            }
            case "ANTIBIOTIC" -> {
                plugin.services().get(ConditionService.class).ifPresent(c -> c.cure(player, BodyCondition.INFECTION));
                player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_DRINK, 0.8f, 1.1f);
            }
            case "ANTIDOTE" -> {
                plugin.services().get(ConditionService.class).ifPresent(c -> c.cure(player, BodyCondition.POISONING));
                player.removePotionEffect(PotionEffectType.POISON);
                player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_DRINK, 0.8f, 1.2f);
            }
            case "ENERGY_TONIC" -> {
                plugin.services().get(ConditionService.class).ifPresent(c -> c.cure(player, BodyCondition.EXHAUSTION));
                plugin.services().get(SleepService.class).ifPresent(s -> s.reduceFatigue(player, 45.0));
                EffectUtil.applyVisible(player, PotionEffectType.SPEED, 200, 0);
                player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_DRINK, 0.8f, 1.3f);
            }
            case "WARM_TEA" -> {
                plugin.services().get(TemperatureService.class)
                        .ifPresent(t -> t.applyTempBuff(player, def.actionValue(), def.actionDurationSeconds()));
                plugin.services().get(ThirstService.class).ifPresent(t -> t.restore(player, 4.0));
                player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_DRINK, 0.8f, 0.9f);
            }
            case "COOLING_SALVE" -> {
                plugin.services().get(TemperatureService.class)
                        .ifPresent(t -> t.applyTempBuff(player, -Math.abs(def.actionValue()), def.actionDurationSeconds()));
                player.playSound(player.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 0.6f, 1.4f);
            }
            case "SLEEPING_BAG" -> {
                consumed = false; // Reusable sleeping bag
                long time = player.getWorld().getTime();
                boolean monsterNearby = player.getNearbyEntities(8.0, 5.0, 8.0).stream()
                        .anyMatch(e -> e instanceof org.bukkit.entity.Monster);
                boolean cooldownActive = onCooldown(player, def);
                // Multiplayer safety: do not skip night unilaterally while other survival players are awake.
                long awakeOthers = player.getWorld().getPlayers().stream()
                        .filter(other -> !other.getUniqueId().equals(player.getUniqueId()))
                        .filter(other -> other.getGameMode() == org.bukkit.GameMode.SURVIVAL
                                || other.getGameMode() == org.bukkit.GameMode.ADVENTURE)
                        .filter(other -> !other.isSleeping())
                        .count();
                SleepBagOutcome outcome = evaluateSleepingBagEligibility(time, monsterNearby, cooldownActive, awakeOthers);
                switch (outcome) {
                    case FAIL_DAYTIME -> {
                        player.sendMessage(plugin.messages().parse("<gray>Túi ngủ chỉ dùng được vào ban đêm."));
                        return;
                    }
                    case FAIL_MONSTERS -> {
                        player.sendMessage(plugin.messages().parse("<red>Không thể nghỉ ngơi khi đang có quái vật ở gần!"));
                        return;
                    }
                    case FAIL_COOLDOWN -> {
                        return;
                    }
                    case FAIL_OTHERS_AWAKE -> {
                        player.sendMessage(plugin.messages().parse(
                                "<yellow>☾ Chưa thể ngủ: còn <white>" + awakeOthers
                                        + "</white> người chơi khác chưa ngủ nên chưa thể qua đêm hoặc hồi phục."));
                        return;
                    }
                    case SUCCESS_SKIP_NIGHT -> {
                        plugin.services().get(SleepService.class).ifPresent(s -> s.reduceFatigue(player, 100.0));
                        plugin.services().get(dev.rlcraft.extreme.survival.firstaid.FirstAidService.class)
                                .ifPresent(fa -> fa.applySleepHeal(player));
                        player.getWorld().setTime(1000L);
                        player.getWorld().setStorm(false);
                        player.getWorld().setThundering(false);
                        player.sendMessage(plugin.messages().parse("<green>☾ Bạn đã ngủ ngon trong túi ngủ (không đổi điểm hồi sinh)."));
                        setCooldown(player, def);
                        return;
                    }
                }
            }
            default -> consumed = false;
        }
        if (consumed) {
            setCooldown(player, def);
            stack.setAmount(stack.getAmount() - 1);
            plugin.messages().send(player, "item.used", MessageService.comp("item",
                    plugin.messages().parse(def.displayName())));
        }
    }

    public enum SleepBagOutcome {
        SUCCESS_SKIP_NIGHT,
        FAIL_DAYTIME,
        FAIL_MONSTERS,
        FAIL_COOLDOWN,
        FAIL_OTHERS_AWAKE
    }

    /**
     * Pure validation helper for A14-04: validates all sleeping bag eligibility conditions
     * in strict order so no healing or fatigue reduction occurs on any failure outcome.
     */
    public static SleepBagOutcome evaluateSleepingBagEligibility(
            long worldTime, boolean monsterNearby, boolean onCooldown, long awakeOthers) {
        if (worldTime < 12541L || worldTime > 23458L) {
            return SleepBagOutcome.FAIL_DAYTIME;
        }
        if (monsterNearby) {
            return SleepBagOutcome.FAIL_MONSTERS;
        }
        if (onCooldown) {
            return SleepBagOutcome.FAIL_COOLDOWN;
        }
        if (awakeOthers > 0) {
            return SleepBagOutcome.FAIL_OTHERS_AWAKE;
        }
        return SleepBagOutcome.SUCCESS_SKIP_NIGHT;
    }

    private boolean executeAbility(Player player, CustomItem def) {
        String id = def.ability().toUpperCase(Locale.ROOT);
        double power = def.abilityPower();
        Location loc = player.getLocation();
        switch (id) {
            case "DASH" -> {
                Vector dir = loc.getDirection().normalize().multiply(1.35 * power);
                dir.setY(Math.max(0.2, Math.min(0.55, dir.getY())));
                player.setVelocity(dir);
                player.getWorld().spawnParticle(Particle.CLOUD, loc, 12, 0.3, 0.2, 0.3, 0.05);
                player.getWorld().playSound(loc, Sound.ENTITY_PHANTOM_FLAP, 0.8f, 1.4f);
                return true;
            }
            case "CLEAVE" -> {
                player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, loc.clone().add(loc.getDirection().multiply(2.0)).add(0, 1.0, 0), 4, 1.2, 0.3, 1.2, 0);
                player.getWorld().playSound(loc, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
                for (Entity e : player.getWorld().getNearbyEntities(loc, 4.5, 2.5, 4.5)) {
                    if (e instanceof LivingEntity target && target != player) {
                        target.damage(7.0 * power, DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player).build());
                    }
                }
                return true;
            }
            case "SPEAR_THRUST" -> {
                Vector dir = loc.getDirection().normalize();
                player.setVelocity(dir.clone().multiply(0.9).setY(0.18));
                player.getWorld().playSound(loc, Sound.ITEM_TRIDENT_THROW, 0.9f, 1.1f);
                Location tip = player.getEyeLocation().add(dir.multiply(2.8));
                for (Entity e : player.getWorld().getNearbyEntities(tip, 1.8, 1.8, 1.8)) {
                    if (e instanceof LivingEntity target && target != player) {
                        target.damage(6.0 * power, DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(player).build());
                    }
                }
                return true;
            }
            case "FIREBOLT" -> {
                Vector dir = player.getEyeLocation().getDirection().normalize().multiply(1.6);
                SmallFireball fb = player.launchProjectile(SmallFireball.class, dir);
                fb.setIsIncendiary(false);
                player.getWorld().playSound(loc, Sound.ENTITY_BLAZE_SHOOT, 0.9f, 1.1f);
                return true;
            }
            case "FROST_NOVA" -> {
                player.getWorld().spawnParticle(Particle.SNOWFLAKE, loc.clone().add(0, 1, 0), 35, 3.0, 0.5, 3.0, 0.05);
                player.getWorld().playSound(loc, Sound.BLOCK_GLASS_BREAK, 0.9f, 1.6f);
                for (Entity e : player.getWorld().getNearbyEntities(loc, 5.5, 2.5, 5.5)) {
                    if (e instanceof LivingEntity target && target != player) {
                        EffectUtil.applyVisible(target, PotionEffectType.SLOWNESS, 100, 2);
                        target.setFreezeTicks(Math.min(target.getMaxFreezeTicks(), target.getFreezeTicks() + 100));
                        target.damage(4.0 * power, DamageSource.builder(DamageType.FREEZE).withCausingEntity(player).build());
                    }
                }
                return true;
            }
            case "HEAL_PULSE" -> {
                heal(player, 6.0 * power);
                player.getWorld().spawnParticle(Particle.HEART, loc.clone().add(0, 1.5, 0), 10, 0.6, 0.4, 0.6, 0.05);
                player.getWorld().playSound(loc, Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.6f);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        ItemStack hand = attacker.getInventory().getItemInMainHand();
        CustomItem def = plugin.items().resolve(hand).orElse(null);
        if (def == null) {
            return;
        }
        // Dagger backstab bonus when hitting from behind
        if (def.category().equals("DAGGER")) {
            Vector aDir = attacker.getLocation().getDirection().setY(0).normalize();
            Vector tDir = target.getLocation().getDirection().setY(0).normalize();
            if (aDir.dot(tDir) > 0.5) {
                event.setDamage(event.getDamage() * 1.45);
                attacker.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.9f, 1.4f);
            }
        }
        // Abyss blade lifesteal
        if (def.ability().equalsIgnoreCase("LIFESTEAL")) {
            heal(attacker, Math.min(4.0, event.getFinalDamage() * 0.25));
        }
    }

    private void heal(Player player, double amount) {
        if (amount <= 0) return;
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        double cap = max != null ? max.getValue() : 20.0;
        player.setHealth(Math.min(cap, player.getHealth() + amount));
    }

    private boolean onCooldown(Player player, CustomItem def) {
        if (def.cooldownSeconds() <= 0) {
            return false;
        }
        Map<String, Long> map = cooldowns.get(player.getUniqueId());
        if (map == null) {
            return false;
        }
        Long ready = map.get(def.id());
        if (ready == null) {
            return false;
        }
        long leftMs = ready - System.currentTimeMillis();
        if (leftMs <= 0) {
            return false;
        }
        plugin.messages().sendThrottled(player, "item.on-cooldown", 1_000L,
                MessageService.ph("seconds", (int) Math.ceil(leftMs / 1000.0)));
        return true;
    }

    private void setCooldown(Player player, CustomItem def) {
        if (def.cooldownSeconds() <= 0) return;
        cooldowns.computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>())
                .put(def.id(), System.currentTimeMillis() + def.cooldownSeconds() * 1000L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cooldowns.remove(event.getPlayer().getUniqueId());
    }

    /** Refreshes custom_model_data of custom items carried by the player (one pass per join, no task). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoinSyncModels(org.bukkit.event.player.PlayerJoinEvent event) {
        if (!section().getBoolean("sync-model-data-on-join", true)) {
            return;
        }
        ItemStack[] contents = event.getPlayer().getInventory().getContents();
        boolean changed = false;
        for (ItemStack stack : contents) {
            if (stack == null || stack.isEmpty()) continue;
            CustomItem def = plugin.items().resolve(stack).orElse(null);
            if (def != null && ItemFactory.syncModelData(stack, def)) {
                changed = true;
            }
        }
        if (changed) {
            event.getPlayer().getInventory().setContents(contents);
        }
    }

    @Override
    public List<String> debugInfo() {
        return List.of("items=" + plugin.items().size(), "recipes=" + recipeKeys.size());
    }
}
