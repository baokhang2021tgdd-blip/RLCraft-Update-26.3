package dev.rlcraft.extreme.command;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.Module;
import dev.rlcraft.extreme.core.message.MessageService;
import dev.rlcraft.extreme.core.util.Numbers;
import dev.rlcraft.extreme.data.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Dispatcher for {@code /rlcraft}. Always checks permissions cleanly and tab-completes only what the
 * sender is allowed to run. Sub-features call optional services so disabled modules report a clear message.
 */
public final class RLCraftCommand implements CommandExecutor, TabCompleter {

    private final RLCraftPlugin plugin;

    public RLCraftCommand(RLCraftPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "reload" -> handleReload(sender);
            case "debug" -> handleDebug(sender, args);
            case "stats" -> handleStats(sender, args);
            case "profile" -> handleProfile(sender, args);
            case "give" -> handleGive(sender, args);
            case "spawn" -> handleSpawn(sender, args);
            case "event" -> handleEvent(sender, args);
            case "dungeon" -> handleDungeon(sender, args);
            case "body" -> handleBody(sender);
            case "season" -> handleSeason(sender);
            case "liner" -> handleLiner(sender, args);
            case "levelup" -> handleLevelUp(sender, args);
            default -> {
                sendHelp(sender);
                yield true;
            }
        };
    }

    private void sendHelp(CommandSender sender) {
        plugin.messages().send(sender, "command.help-header");
        if (sender.hasPermission("rlcraft.player")) {
            plugin.messages().send(sender, "command.help-profile");
            plugin.messages().send(sender, "command.help-stats");
        }
        if (sender.hasPermission("rlcraft.reload")) {
            plugin.messages().send(sender, "command.help-reload");
        }
        if (sender.hasPermission("rlcraft.give")) {
            plugin.messages().send(sender, "command.help-give");
        }
        if (sender.hasPermission("rlcraft.spawn")) {
            plugin.messages().send(sender, "command.help-spawn");
        }
        if (sender.hasPermission("rlcraft.event")) {
            plugin.messages().send(sender, "command.help-event");
        }
        if (sender.hasPermission("rlcraft.admin")) {
            plugin.messages().send(sender, "command.help-dungeon");
        }
        if (sender.hasPermission("rlcraft.debug")) {
            plugin.messages().send(sender, "command.help-debug");
        }
    }

    private boolean deny(CommandSender sender, String perm) {
        if (sender.hasPermission(perm)) {
            return false;
        }
        plugin.messages().send(sender, "command.no-permission", MessageService.ph("permission", perm));
        return true;
    }

    private boolean handleReload(CommandSender sender) {
        if (deny(sender, "rlcraft.reload")) {
            return true;
        }
        long start = System.nanoTime();
        String error = plugin.reloadEverything();
        if (error != null) {
            plugin.messages().send(sender, "command.reload-fail", MessageService.ph("error", error));
            return true;
        }
        long ms = (System.nanoTime() - start) / 1_000_000L;
        plugin.messages().send(sender, "command.reload-ok",
                MessageService.ph("ms", ms),
                MessageService.ph("modules", plugin.modules().enabledSummary()));
        return true;
    }

    private boolean handleDebug(CommandSender sender, String[] args) {
        if (deny(sender, "rlcraft.debug")) {
            return true;
        }
        if (args.length == 1) {
            sender.sendMessage(plugin.messages().parse("<gold><bold>RLCraft Debug</bold></gold> <dark_gray>|</dark_gray> <gray>v"
                    + plugin.getPluginMeta().getVersion() + "</gray>"));
            sender.sendMessage(plugin.messages().parse("<gray>Lưu trữ: <white>" + plugin.data().storageDescription() + "</white></gray>"));
            if (plugin.data().lastError() != null) {
                sender.sendMessage(plugin.messages().parse("<red>Lỗi DB gần nhất: " + plugin.data().lastError() + "</red>"));
            }
            sender.sendMessage(plugin.messages().parse("<gray>Profile cache: <white>" + plugin.data().cachedProfiles().size()
                    + "</white> | Tickers: <white>" + plugin.playerTicks().tickerCount()
                    + "</white> (<white>" + Numbers.oneDecimal(plugin.playerTicks().lastRunMillis())
                    + " ms</white>) | Tasks: <white>" + plugin.tasks().totalCount() + "</white></gray>"));
            sender.sendMessage(plugin.messages().parse("<gray>Debug đang bật: <yellow>"
                    + (plugin.debug().categories().isEmpty() ? "(không)" : String.join(", ", plugin.debug().categories()))
                    + "</yellow></gray>"));
            sender.sendMessage(plugin.messages().parse("<gray>Modules:</gray>"));
            for (Module module : plugin.modules().all()) {
                String state = module.isEnabled() ? "<green>BẬT</green>" : "<red>TẮT</red>";
                String fail = plugin.modules().failures().get(module.id());
                sender.sendMessage(plugin.messages().parse("  <dark_gray>-</dark_gray> <white>" + module.id()
                        + "</white> [" + state + "] <gray>" + module.displayName() + "</gray>"
                        + (fail != null ? " <red>(lỗi: " + fail + ")</red>" : "")));
            }
            return true;
        }
        if (args[1].equalsIgnoreCase("player")) {
            Player target = args.length >= 3 ? Bukkit.getPlayerExact(args[2]) : (sender instanceof Player p ? p : null);
            if (target == null) {
                plugin.messages().send(sender, "command.player-not-found",
                        MessageService.ph("player", args.length >= 3 ? args[2] : "?"));
                return true;
            }
            PlayerProfile p = plugin.data().get(target.getUniqueId());
            if (p == null) {
                sender.sendMessage(plugin.messages().parse("<red>Chưa có profile cache cho " + target.getName() + ".</red>"));
                return true;
            }
            sender.sendMessage(plugin.messages().parse("<gold>Debug " + target.getName() + ":</gold> "
                    + "<gray>Nhiệt <white>" + Numbers.oneDecimal(p.temperature())
                    + "</white> (mục tiêu <white>" + Numbers.oneDecimal(p.targetTemperature())
                    + "</white> " + p.temperatureSummary() + ") | Khát <white>" + Numbers.oneDecimal(p.thirst())
                    + "</white>/20 | Mệt <white>" + Numbers.oneDecimal(p.fatigue()) + "</white>%</gray>"));
            String conds = p.conditions().isEmpty() ? "(không)" : p.conditions().entrySet().stream()
                    .map(e -> e.getKey() + " L" + e.getValue().level() + "(" + e.getValue().remainingSeconds() + "s)")
                    .collect(Collectors.joining(", "));
            sender.sendMessage(plugin.messages().parse("<gray>Trạng thái: <white>" + conds + "</white></gray>"));
            String xp = p.skillXp().isEmpty() ? "(chưa có)" : p.skillXp().entrySet().stream()
                    .map(e -> e.getKey() + "=" + Numbers.integer(e.getValue()))
                    .collect(Collectors.joining(", "));
            sender.sendMessage(plugin.messages().parse("<gray>XP: <white>" + xp + "</white></gray>"));
            return true;
        }
        String moduleId = args[1].toLowerCase(Locale.ROOT);
        Module module = plugin.modules().get(moduleId).orElse(null);
        boolean enabled = plugin.debug().toggle(moduleId, sender instanceof Player p ? p : null);
        sender.sendMessage(plugin.messages().parse("<gray>Debug <white>" + moduleId + "</white>: "
                + (enabled ? "<green>BẬT</green>" : "<red>TẮT</red>") + "</gray>"));
        if (module != null) {
            for (String line : module.debugInfo()) {
                sender.sendMessage(plugin.messages().parse("  <dark_gray>·</dark_gray> <gray>" + line + "</gray>"));
            }
        }
        return true;
    }

    private boolean handleStats(CommandSender sender, String[] args) {
        if (deny(sender, "rlcraft.player")) {
            return true;
        }
        Player target;
        if (args.length >= 2) {
            if (deny(sender, "rlcraft.admin")) {
                return true;
            }
            target = Bukkit.getPlayerExact(args[1]);
        } else if (sender instanceof Player p) {
            target = p;
        } else {
            plugin.messages().send(sender, "command.player-only");
            return true;
        }
        if (target == null) {
            plugin.messages().send(sender, "command.player-not-found", MessageService.ph("player", args[1]));
            return true;
        }
        PlayerProfile p = plugin.data().getOrCreate(target);
        plugin.messages().send(sender, "command.stats-header", MessageService.ph("player", target.getName()));
        plugin.messages().send(sender, "command.stats-survival",
                MessageService.ph("temp", Numbers.oneDecimal(p.temperature())),
                MessageService.ph("thirst", Numbers.oneDecimal(p.thirst())),
                MessageService.ph("fatigue", Numbers.oneDecimal(p.fatigue())));
        return true;
    }

    private boolean handleProfile(CommandSender sender, String[] args) {
        if (deny(sender, "rlcraft.player")) {
            return true;
        }
        if (!(sender instanceof Player viewer)) {
            plugin.messages().send(sender, "command.player-only");
            return true;
        }
        Player target = viewer;
        if (args.length >= 2) {
            if (deny(sender, "rlcraft.admin")) {
                return true;
            }
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                plugin.messages().send(sender, "command.player-not-found", MessageService.ph("player", args[1]));
                return true;
            }
        }
        final Player finalTarget = target;
        return plugin.services().get(CommandHooks.ProfileGuiHook.class)
                .map(hook -> {
                    hook.open(viewer, finalTarget);
                    return true;
                })
                .orElseGet(() -> {
                    plugin.messages().send(sender, "command.module-disabled", MessageService.ph("module", "ui"));
                    return true;
                });
    }

    private boolean handleGive(CommandSender sender, String[] args) {
        if (deny(sender, "rlcraft.give")) {
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage(plugin.messages().parse("<red>Dùng: /rlcraft give <người chơi> <vật phẩm> [số lượng]</red>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.messages().send(sender, "command.player-not-found", MessageService.ph("player", args[1]));
            return true;
        }
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
            } catch (NumberFormatException e) {
                sender.sendMessage(plugin.messages().parse("<red>Số lượng không hợp lệ: " + args[3] + "</red>"));
                return true;
            }
        }
        ItemStack stack = plugin.items().create(args[2], amount);
        if (stack == null) {
            plugin.messages().send(sender, "command.unknown-item", MessageService.ph("item", args[2]));
            return true;
        }
        Map<Integer, ItemStack> overflow = target.getInventory().addItem(stack);
        overflow.values().forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));
        plugin.messages().send(sender, "command.give-ok",
                MessageService.ph("amount", amount),
                MessageService.ph("item", args[2]),
                MessageService.ph("player", target.getName()));
        return true;
    }

    private boolean handleSpawn(CommandSender sender, String[] args) {
        if (deny(sender, "rlcraft.spawn")) {
            return true;
        }
        CommandHooks.MobHook hook = plugin.services().get(CommandHooks.MobHook.class).orElse(null);
        if (hook == null) {
            plugin.messages().send(sender, "command.module-disabled", MessageService.ph("module", "mobs"));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(plugin.messages().parse("<red>Dùng: /rlcraft spawn <mob> [người chơi | world x y z]</red>"));
            return true;
        }
        String mobId = args[1];
        Location loc;
        if (args.length >= 6) {
            World world = Bukkit.getWorld(args[2]);
            if (world == null) {
                sender.sendMessage(plugin.messages().parse("<red>Không tìm thấy thế giới: " + args[2] + "</red>"));
                return true;
            }
            try {
                loc = new Location(world, Double.parseDouble(args[3]), Double.parseDouble(args[4]), Double.parseDouble(args[5]));
            } catch (NumberFormatException e) {
                sender.sendMessage(plugin.messages().parse("<red>Toạ độ không hợp lệ.</red>"));
                return true;
            }
        } else if (args.length >= 3) {
            Player target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                plugin.messages().send(sender, "command.player-not-found", MessageService.ph("player", args[2]));
                return true;
            }
            loc = target.getLocation();
        } else if (sender instanceof Player p) {
            loc = p.getLocation();
        } else {
            sender.sendMessage(plugin.messages().parse("<red>Console phải truyền: /rlcraft spawn <mob> <world> <x> <y> <z></red>"));
            return true;
        }
        String result = hook.spawn(mobId, loc);
        if (result != null) {
            sender.sendMessage(plugin.messages().parse("<red>" + result + "</red>"));
        } else {
            plugin.messages().send(sender, "command.spawn-ok",
                    MessageService.ph("mob", mobId),
                    MessageService.ph("world", loc.getWorld().getName()));
        }
        return true;
    }

    private boolean handleEvent(CommandSender sender, String[] args) {
        if (deny(sender, "rlcraft.event")) {
            return true;
        }
        CommandHooks.EventHook hook = plugin.services().get(CommandHooks.EventHook.class).orElse(null);
        if (hook == null) {
            plugin.messages().send(sender, "command.module-disabled", MessageService.ph("module", "events"));
            return true;
        }
        return hook.handle(sender, args);
    }

    private boolean handleDungeon(CommandSender sender, String[] args) {
        if (deny(sender, "rlcraft.admin")) {
            return true;
        }
        CommandHooks.DungeonHook hook = plugin.services().get(CommandHooks.DungeonHook.class).orElse(null);
        if (hook == null) {
            plugin.messages().send(sender, "command.module-disabled", MessageService.ph("module", "dungeons"));
            return true;
        }
        return hook.handle(sender, args);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            out.add("help");
            if (sender.hasPermission("rlcraft.player")) {
                out.add("profile");
                out.add("stats");
                out.add("levelup");
            }
            if (sender.hasPermission("rlcraft.reload")) out.add("reload");
            if (sender.hasPermission("rlcraft.give")) out.add("give");
            if (sender.hasPermission("rlcraft.spawn")) out.add("spawn");
            if (sender.hasPermission("rlcraft.event")) out.add("event");
            if (sender.hasPermission("rlcraft.admin")) out.add("dungeon");
            if (sender.hasPermission("rlcraft.debug")) out.add("debug");
            return filter(out, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("levelup") && sender.hasPermission("rlcraft.player") && args.length == 2) {
            return filter(java.util.Arrays.stream(dev.rlcraft.extreme.progression.SkillType.values())
                    .map(s -> s.name().toLowerCase(Locale.ROOT)).toList(), args[1]);
        }
        if (sub.equals("give") && sender.hasPermission("rlcraft.give")) {
            if (args.length == 2) return filter(onlineNames(), args[1]);
            if (args.length == 3) return filter(plugin.items().ids(), args[2]);
            if (args.length == 4) return List.of("1", "4", "16");
        }
        if (sub.equals("spawn") && sender.hasPermission("rlcraft.spawn")) {
            CommandHooks.MobHook hook = plugin.services().get(CommandHooks.MobHook.class).orElse(null);
            if (args.length == 2 && hook != null) return filter(hook.ids(), args[1]);
            if (args.length == 3) {
                List<String> list = new ArrayList<>(onlineNames());
                Bukkit.getWorlds().forEach(w -> list.add(w.getName()));
                return filter(list, args[2]);
            }
        }
        if (sub.equals("debug") && sender.hasPermission("rlcraft.debug")) {
            if (args.length == 2) {
                List<String> list = new ArrayList<>();
                list.add("all");
                list.add("player");
                plugin.modules().all().forEach(m -> list.add(m.id()));
                return filter(list, args[1]);
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("player")) {
                return filter(onlineNames(), args[2]);
            }
        }
        if (sub.equals("event") && sender.hasPermission("rlcraft.event")) {
            CommandHooks.EventHook hook = plugin.services().get(CommandHooks.EventHook.class).orElse(null);
            if (hook != null) return filter(hook.complete(args), args[args.length - 1]);
        }
        if (sub.equals("dungeon") && sender.hasPermission("rlcraft.admin")) {
            CommandHooks.DungeonHook hook = plugin.services().get(CommandHooks.DungeonHook.class).orElse(null);
            if (hook != null) return filter(hook.complete(args), args[args.length - 1]);
        }
        if (sub.equals("liner") && sender.hasPermission("rlcraft.admin") && args.length == 2) {
            return filter(List.of("warm", "cool", "ozzy"), args[1]);
        }
        return List.of();
    }

    private boolean handleBody(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.messages().parse("<red>Chỉ người chơi mới mở được giao diện cơ thể."));
            return true;
        }
        if (deny(sender, "rlcraft.player")) {
            return true;
        }
        dev.rlcraft.extreme.survival.firstaid.FirstAidService fa =
                plugin.services().get(dev.rlcraft.extreme.survival.firstaid.FirstAidService.class).orElse(null);
        if (fa == null) {
            sender.sendMessage(plugin.messages().parse("<red>Module First Aid đang tắt."));
            return true;
        }
        fa.openGui(player);
        return true;
    }

    private boolean handleSeason(CommandSender sender) {
        if (deny(sender, "rlcraft.player")) {
            return true;
        }
        org.bukkit.World world = sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().getFirst();
        int days = plugin.configs().bundle().main().getInt("temperature.season.days-per-season",
                dev.rlcraft.extreme.survival.temperature.Season.DEFAULT_DAYS_PER_SEASON);
        dev.rlcraft.extreme.survival.temperature.Season s =
                dev.rlcraft.extreme.survival.temperature.Season.ofWorld(world, days);
        dev.rlcraft.extreme.survival.temperature.Season.SubSeason sub =
                dev.rlcraft.extreme.survival.temperature.Season.subSeasonOfWorld(world, days);
        double offset = s.tempOffset(sub);
        int day = dev.rlcraft.extreme.survival.temperature.Season.dayInSeason(world, days);
        sender.sendMessage(plugin.messages().parse("<gray>Mùa hiện tại: " + s.colorTag() + "<bold>"
                + sub.displayName() + " " + s.displayName() + "</bold><reset> <dark_gray>|</dark_gray> <gray>Ngày <white>"
                + day + "/" + days + "</white> <dark_gray>|</dark_gray> Ảnh hưởng nhiệt: <white>"
                + (offset >= 0 ? "+" : "") + offset + "°</white>"));
        return true;
    }

    private boolean handleLiner(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.messages().parse("<red>Chỉ người chơi mới dùng được lệnh này."));
            return true;
        }
        if (deny(sender, "rlcraft.admin")) {
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(plugin.messages().parse("<yellow>Dùng: /rlc liner <warm|cool|ozzy> (khi cầm giáp trên tay)."));
            return true;
        }
        dev.rlcraft.extreme.survival.temperature.ArmorLiner liner =
                dev.rlcraft.extreme.survival.temperature.ArmorLiner.parse(args[1]);
        if (liner == null) {
            sender.sendMessage(plugin.messages().parse("<red>Loại lót không hợp lệ. Chọn: warm, cool, ozzy."));
            return true;
        }
        org.bukkit.inventory.ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            sender.sendMessage(plugin.messages().parse("<red>Hãy cầm một mảnh giáp trên tay chính."));
            return true;
        }
        dev.rlcraft.extreme.survival.temperature.ArmorLiner.apply(hand, liner);
        sender.sendMessage(plugin.messages().parse("<green>Đã gắn " + liner.colorTag() + liner.displayName()
                + "<reset> <green>vào mảnh giáp đang cầm."));
        return true;
    }

    private boolean handleLevelUp(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.messages().parse("<red>Chỉ người chơi mới dùng được lệnh này."));
            return true;
        }
        if (deny(sender, "rlcraft.player")) {
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(plugin.messages().parse("<yellow>Dùng: /rlcraft levelup <attack|defense|mining|gathering|farming|building|agility|magic>"));
            return true;
        }
        dev.rlcraft.extreme.progression.SkillType skill = dev.rlcraft.extreme.progression.SkillType.parse(args[1]);
        if (skill == null || "COMBAT".equalsIgnoreCase(args[1])) {
            sender.sendMessage(plugin.messages().parse("<red>Kỹ năng không hợp lệ. Chọn 1 trong 8 kỹ năng: attack, defense, mining, gathering, farming, building, agility, magic."));
            return true;
        }
        var progOpt = plugin.services().get(dev.rlcraft.extreme.progression.ProgressionService.class);
        if (progOpt.isEmpty()) {
            sender.sendMessage(plugin.messages().parse("<red>Hệ thống kỹ năng đang tắt."));
            return true;
        }
        var prog = progOpt.get();
        int beforeLv = prog.getLevel(player, skill);
        int cost = prog.getLevelUpCost(player, skill);
        var result = prog.purchaseLevelUp(player, skill);
        switch (result) {
            case SUCCESS -> {
                int afterLv = prog.getLevel(player, skill);
                int rank = prog.getSkillRank(player, skill);
                int pts = prog.getSkillPoints(player, skill);
                sender.sendMessage(plugin.messages().parse("<green>✔ Đã nâng <white>" + skill.displayName()
                        + "</white> từ cấp <white>" + beforeLv + "</white> → <gold>" + afterLv
                        + "</gold> (tốn <aqua>" + cost + " cấp XP</aqua>, bậc <yellow>" + rank
                        + "</yellow>, điểm kỹ năng <light_purple>" + pts + "</light_purple>)."));
            }
            case ALREADY_CAPPED -> sender.sendMessage(plugin.messages().parse(
                    "<yellow>Kỹ năng <white>" + skill.displayName() + "</white> đã đạt cấp tối đa (" + beforeLv + ")."));
            case INSUFFICIENT_XP -> sender.sendMessage(plugin.messages().parse(
                    "<red>Không đủ XP! Cần <white>" + cost + "</white> cấp XP (hiện có <white>"
                            + player.getLevel() + "</white>) để nâng <white>" + skill.displayName() + "</white>."));
            case INVALID_SKILL -> sender.sendMessage(plugin.messages().parse("<red>Kỹ năng không hợp lệ."));
        }
        return true;
    }

    private static List<String> onlineNames() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
