package dev.rlcraft.extreme.command;

import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/** Small optional interfaces that let gameplay modules plug into {@link RLCraftCommand}. */
public final class CommandHooks {

    private CommandHooks() {
    }

    public interface ProfileGuiHook {
        void open(Player viewer, Player target);
    }

    public interface MobHook {
        List<String> ids();

        /** @return null on success, or an error message */
        String spawn(String mobId, Location location);
    }

    public interface EventHook {
        boolean handle(CommandSender sender, String[] args);

        List<String> complete(String[] args);
    }

    public interface DungeonHook {
        boolean handle(CommandSender sender, String[] args);

        List<String> complete(String[] args);
    }
}
