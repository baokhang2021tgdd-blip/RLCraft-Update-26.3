package dev.rlcraft.extreme.core.message;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.core.config.ConfigBundle;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * All player facing text comes from messages.yml (UTF-8, MiniMessage). Supports a {@code <prefix>} tag,
 * list messages (lore), empty strings to silence a message and per-player throttling to avoid chat spam.
 */
public final class MessageService implements Listener {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private final RLCraftPlugin plugin;
    private final Map<UUID, Map<String, Long>> throttle = new ConcurrentHashMap<>();
    private volatile YamlConfiguration messages;
    private volatile Component prefix = Component.empty();

    public MessageService(RLCraftPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void load(ConfigBundle bundle) {
        this.messages = bundle.messages();
        this.prefix = MINI.deserialize(messages.getString("prefix", ""));
    }

    /** Raw MiniMessage string; returns a visible marker when the key is missing so admins notice. */
    public String raw(String key) {
        String value = messages.getString(key);
        if (value == null) {
            return "<red>[thiếu message: " + key + "]</red>";
        }
        return value;
    }

    public boolean has(String key) {
        return messages.contains(key);
    }

    public Component get(String key, TagResolver... resolvers) {
        return parse(raw(key), resolvers);
    }

    public List<Component> list(String key, TagResolver... resolvers) {
        List<String> lines = messages.getStringList(key);
        List<Component> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            result.add(parse(line, resolvers));
        }
        return result;
    }

    public List<String> rawList(String key) {
        return messages.getStringList(key);
    }

    public Component parse(String miniMessage, TagResolver... resolvers) {
        TagResolver all = TagResolver.resolver(TagResolver.resolver(resolvers), Placeholder.component("prefix", prefix));
        return MINI.deserialize(miniMessage, all);
    }

    /** Parses text for item names / lore: non-italic unless the admin explicitly asks for italics. */
    public Component parseItemText(String miniMessage, TagResolver... resolvers) {
        return parse(miniMessage, resolvers).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public void send(CommandSender sender, String key, TagResolver... resolvers) {
        String raw = raw(key);
        if (raw.isEmpty()) {
            return;
        }
        sender.sendMessage(parse(raw, resolvers));
    }

    /** Sends at most once per {@code cooldownMillis} per player and key. */
    public void sendThrottled(Player player, String key, long cooldownMillis, TagResolver... resolvers) {
        long now = System.currentTimeMillis();
        Map<String, Long> perPlayer = throttle.computeIfAbsent(player.getUniqueId(), id -> new ConcurrentHashMap<>());
        Long last = perPlayer.get(key);
        if (last != null && now - last < cooldownMillis) {
            return;
        }
        perPlayer.put(key, now);
        send(player, key, resolvers);
    }

    public void broadcast(String key, TagResolver... resolvers) {
        String raw = raw(key);
        if (raw.isEmpty()) {
            return;
        }
        Component component = parse(raw, resolvers);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(component);
        }
        Bukkit.getConsoleSender().sendMessage(component);
    }

    public static TagResolver ph(String key, Object value) {
        return Placeholder.unparsed(key, String.valueOf(value));
    }

    public static TagResolver comp(String key, Component value) {
        return Placeholder.component(key, value);
    }

    public static String plain(Component component) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(component);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        throttle.remove(event.getPlayer().getUniqueId());
    }

    public void clearRuntimeState() {
        throttle.clear();
    }

    public RLCraftPlugin plugin() {
        return plugin;
    }
}
