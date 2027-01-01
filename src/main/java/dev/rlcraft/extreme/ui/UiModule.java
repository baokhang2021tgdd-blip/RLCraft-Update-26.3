package dev.rlcraft.extreme.ui;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.command.CommandHooks;
import dev.rlcraft.extreme.core.AbstractModule;
import dev.rlcraft.extreme.core.util.Numbers;
import dev.rlcraft.extreme.data.PlayerProfile;
import dev.rlcraft.extreme.event.EventService;
import dev.rlcraft.extreme.survival.condition.BodyCondition;
import dev.rlcraft.extreme.survival.temperature.TemperatureService;
import dev.rlcraft.extreme.survival.thirst.ThirstService;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * UI module: ActionBar (minimal survival HUD), optional Scoreboard (OFF by default, respects other
 * scoreboard plugins), and Profile Inventory GUI.
 */
public final class UiModule extends AbstractModule implements CommandHooks.ProfileGuiHook, Listener {

    private final Map<UUID, Scoreboard> boards = new ConcurrentHashMap<>();
    private boolean actionBarEnabled = true;
    private boolean scoreboardEnabled = false;
    private boolean respectOtherBoards = true;
    private boolean packIcons = false;
    /** Resolved pack request, or null when resource pack delivery is disabled / misconfigured. */
    private ResourcePackRequest packRequest;
    private String scoreboardTitle = "<gradient:#ff4d4d:#8b0000><bold>⚔ RLCRAFT ⚔</bold></gradient>";

    public UiModule(RLCraftPlugin plugin) {
        super(plugin, "ui", "Giao diện (ActionBar, Scoreboard, GUI)");
    }

    @Override
    protected void onEnable() {
        loadConfig();
        provide(CommandHooks.ProfileGuiHook.class, this);
        listen(this);
        repeat(20L, 20L * Math.max(1, section().getInt("actionbar.interval-seconds", 1)), this::tickActionBars);
        repeat(40L, 20L * Math.max(1, section().getInt("scoreboard.interval-seconds", 2)), this::tickScoreboards);
    }

    @Override
    protected void onReload() {
        boolean wasSb = scoreboardEnabled;
        loadConfig();
        if (wasSb && !scoreboardEnabled) {
            clearAllBoards();
        }
    }

    @Override
    protected void onDisable() {
        clearAllBoards();
    }

    private void loadConfig() {
        var cfg = section();
        actionBarEnabled = cfg.getBoolean("actionbar.enabled", true);
        scoreboardEnabled = cfg.getBoolean("scoreboard.enabled", false);
        respectOtherBoards = cfg.getBoolean("scoreboard.respect-other-scoreboards", true);
        scoreboardTitle = cfg.getString("scoreboard.title", scoreboardTitle);
        packIcons = cfg.getBoolean("actionbar.resource-pack-icons", false);
        packRequest = buildPackRequest(cfg);
    }

    /** Builds the resource pack request from {@code ui.resource-pack}; invalid settings are logged, never thrown. */
    private ResourcePackRequest buildPackRequest(org.bukkit.configuration.ConfigurationSection cfg) {
        if (!cfg.getBoolean("resource-pack.enabled", false)) {
            return null;
        }
        String url = cfg.getString("resource-pack.url", "").trim();
        String sha1 = cfg.getString("resource-pack.sha1", "").trim().toLowerCase(Locale.ROOT);
        if (url.isEmpty()) {
            plugin.getLogger().warning("[ui] resource-pack.enabled=true nhưng resource-pack.url trống - bỏ qua gửi pack.");
            return null;
        }
        if (!sha1.isEmpty() && !sha1.matches("[0-9a-f]{40}")) {
            plugin.getLogger().warning("[ui] resource-pack.sha1 không hợp lệ (cần 40 ký tự hex) - gửi pack không kèm hash.");
            sha1 = "";
        }
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
                plugin.getLogger().warning("[ui] resource-pack.url phải là http(s) tải trực tiếp: " + url);
                return null;
            }
            UUID id = UUID.nameUUIDFromBytes(("rlcraft-pack:" + url).getBytes(StandardCharsets.UTF_8));
            ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(id, uri, sha1);
            return ResourcePackRequest.resourcePackRequest()
                    .packs(info)
                    .required(cfg.getBoolean("resource-pack.required", false))
                    .replace(false)
                    .prompt(plugin.messages().parse(cfg.getString("resource-pack.prompt",
                            "<gray>Máy chủ dùng resource pack <red>RLCraft</red> cho vật phẩm & HUD.")))
                    .build();
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("[ui] Cấu hình resource-pack không hợp lệ: " + ex.getMessage());
            return null;
        }
    }

    /** Wraps a HUD glyph in the pack font when enabled; the pack maps the same code points to icons. */
    private String icon(String glyph) {
        return packIcons ? "<font:rlcraft:hud><white>" + glyph + "</white></font>" : glyph;
    }

    private void tickActionBars() {
        if (!actionBarEnabled) {
            return;
        }
        TemperatureService tempSvc = plugin.services().get(TemperatureService.class).orElse(null);
        ThirstService thirstSvc = plugin.services().get(ThirstService.class).orElse(null);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!plugin.worlds().allowed(player.getWorld())
                    || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            PlayerProfile p = plugin.data().get(player.getUniqueId());
            if (p == null || !p.actionBarEnabled()) {
                continue;
            }
            StringBuilder sb = new StringBuilder();
            if (tempSvc != null) {
                sb.append(tempSvc.colorTag(p.temperature())).append(icon("🌡")).append(' ').append(Numbers.integer(p.temperature())).append("°");
            }
            if (thirstSvc != null) {
                if (!sb.isEmpty()) sb.append(" <dark_gray>|</dark_gray> ");
                sb.append(thirstSvc.colorTag(p.thirst())).append(icon("💧")).append(' ').append(Numbers.integer(p.thirst())).append("/20");
            }
            if (plugin.modules().isEnabled("sleep")) {
                if (!sb.isEmpty()) sb.append(" <dark_gray>|</dark_gray> ");
                String fColor = p.fatigue() >= 85 ? "<red>" : p.fatigue() >= 65 ? "<gold>" : "<gray>";
                sb.append(fColor).append(icon("☾")).append(' ').append(Numbers.integer(p.fatigue())).append("%");
            }
            dev.rlcraft.extreme.survival.firstaid.FirstAidService faSvc =
                    plugin.services().get(dev.rlcraft.extreme.survival.firstaid.FirstAidService.class).orElse(null);
            if (faSvc != null) {
                double ratio = faSvc.worstHealthRatio(player);
                if (ratio < 0.99) {
                    if (!sb.isEmpty()) sb.append(" <dark_gray>|</dark_gray> ");
                    String c = ratio < 0.35 ? "<red>" : ratio < 0.70 ? "<gold>" : "<yellow>";
                    sb.append(c).append("✚ ").append((int) Math.round(ratio * 100)).append("%");
                }
            }
            if (!p.conditions().isEmpty()) {
                sb.append(" <dark_gray>|</dark_gray> ");
                for (String key : p.conditions().keySet()) {
                    BodyCondition bc = BodyCondition.parse(key);
                    if (bc != null) {
                        sb.append(bc.colorTag()).append(icon(bc.icon())).append(' ');
                    }
                }
            }
            if (!sb.isEmpty()) {
                player.sendActionBar(plugin.messages().parse(sb.toString().trim()));
            }
        }
    }

    private void tickScoreboards() {
        if (!scoreboardEnabled) {
            return;
        }
        Scoreboard mainBoard = Bukkit.getScoreboardManager().getMainScoreboard();
        EventService events = plugin.services().get(EventService.class).orElse(null);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!plugin.worlds().allowed(player.getWorld())) {
                continue;
            }
            PlayerProfile p = plugin.data().get(player.getUniqueId());
            if (p == null || !p.scoreboardEnabled()) {
                removeBoard(player);
                continue;
            }
            Scoreboard own = boards.get(player.getUniqueId());
            if (respectOtherBoards && own == null && player.getScoreboard() != mainBoard) {
                continue; // Another scoreboard plugin owns this player.
            }
            if (own == null) {
                own = Bukkit.getScoreboardManager().getNewScoreboard();
                Objective obj = own.registerNewObjective("rlcraft", Criteria.DUMMY,
                        plugin.messages().parse(scoreboardTitle));
                obj.setDisplaySlot(DisplaySlot.SIDEBAR);
                obj.numberFormat(NumberFormat.blank());
                boards.put(player.getUniqueId(), own);
                player.setScoreboard(own);
            }
            Objective obj = own.getObjective("rlcraft");
            if (obj == null) continue;
            for (String entry : new ArrayList<>(own.getEntries())) {
                own.resetScores(entry);
            }
            List<String> lines = List.of(
                    "<dark_gray>───────────────",
                    "<gray>Nhiệt: <white>" + Numbers.oneDecimal(p.temperature()) + "°",
                    "<gray>Khát: <aqua>" + Numbers.oneDecimal(p.thirst()) + "/20",
                    "<gray>Mệt mỏi: <yellow>" + Numbers.oneDecimal(p.fatigue()) + "%",
                    "<gray>Trạng thái: <white>" + p.conditions().size(),
                    "<gray>Sự kiện: <red>" + (events != null ? events.activeEventId(player.getWorld()).orElse("Không") : "Không"),
                    "<dark_gray>───────────────"
            );
            int scoreVal = lines.size();
            for (int i = 0; i < lines.size(); i++) {
                String entry = "rlc_" + i;
                Score score = obj.getScore(entry);
                score.setScore(scoreVal--);
                score.customName(plugin.messages().parse(lines.get(i)));
            }
        }
    }

    private void removeBoard(Player player) {
        Scoreboard own = boards.remove(player.getUniqueId());
        if (own != null && player.getScoreboard() == own) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    private void clearAllBoards() {
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Map.Entry<UUID, Scoreboard> e : boards.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null && p.getScoreboard() == e.getValue()) {
                p.setScoreboard(main);
            }
        }
        boards.clear();
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ProfileGui)) {
            return;
        }
        event.setCancelled(true);
        if (event.getRawSlot() == 22 && event.getWhoClicked() instanceof Player p) {
            p.closeInventory();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ResourcePackRequest request = packRequest;
        if (request == null) {
            return;
        }
        Player player = event.getPlayer();
        // Small delay so the client has finished the login/configuration phase.
        later(40L, () -> {
            if (player.isOnline()) {
                player.sendResourcePacks(request);
            }
        });
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        debug("resource-pack " + event.getPlayer().getName() + " -> " + event.getStatus());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        boards.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public void open(Player viewer, Player target) {
        ProfileGui.open(plugin, viewer, target);
    }

    @Override
    public List<String> debugInfo() {
        return List.of("actionbar=" + actionBarEnabled, "scoreboard=" + scoreboardEnabled,
                "activeBoards=" + boards.size());
    }
}
