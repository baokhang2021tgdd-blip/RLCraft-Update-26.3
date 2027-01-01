package dev.rlcraft.extreme.api;

import org.bukkit.World;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Fired before a random world event begins so other plugins can inspect or cancel it. */
public final class WorldEventStartEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final String eventId;
    private final World world;
    private final int durationSeconds;
    private boolean cancelled;

    public WorldEventStartEvent(String eventId, World world, int durationSeconds) {
        this.eventId = eventId;
        this.world = world;
        this.durationSeconds = durationSeconds;
    }

    public String getEventId() {
        return eventId;
    }

    public World getWorld() {
        return world;
    }

    public int getDurationSeconds() {
        return durationSeconds;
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
