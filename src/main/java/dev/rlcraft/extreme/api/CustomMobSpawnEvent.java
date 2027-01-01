package dev.rlcraft.extreme.api;

import org.bukkit.Location;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Fired before RLCraft spawns a custom mob so protection/mob plugins can veto it. */
public final class CustomMobSpawnEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final String mobId;
    private final String tier;
    private final Location location;
    private boolean cancelled;

    public CustomMobSpawnEvent(String mobId, String tier, Location location) {
        this.mobId = mobId;
        this.tier = tier;
        this.location = location;
    }

    public String getMobId() {
        return mobId;
    }

    public String getTier() {
        return tier;
    }

    public Location getLocation() {
        return location;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
