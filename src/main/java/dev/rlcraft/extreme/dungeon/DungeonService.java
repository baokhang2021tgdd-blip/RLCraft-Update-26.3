package dev.rlcraft.extreme.dungeon;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.List;
import java.util.Optional;

/** Forward service contract published by DungeonModule (implemented in Phase 6). */
public interface DungeonService {

    List<String> templateIds();

    /** Attempts to place a dungeon near {@code hint}; returns an instance id on success. */
    Optional<String> tryPlaceNear(World world, Location hint);

    int totalCount();
}
