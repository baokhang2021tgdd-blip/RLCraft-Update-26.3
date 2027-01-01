package dev.rlcraft.extreme.event;

import org.bukkit.World;

import java.util.Optional;

/** Public service published by EventModule. */
public interface EventService {

    Optional<String> activeEventId(World world);

    boolean isActive(World world, String eventId);
}
