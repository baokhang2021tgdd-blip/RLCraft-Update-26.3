package dev.rlcraft.extreme.api;

import org.bukkit.Location;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Fired before RLCraft places a {@code .nbt} dungeon structure so region plugins can cancel it. */
public final class DungeonPlaceEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final String templateId;
    private final Location origin;
    private boolean cancelled;

    public DungeonPlaceEvent(String templateId, Location origin) {
        this.templateId = templateId;
        this.origin = origin;
    }

    public String getTemplateId() {
        return templateId;
    }

    public Location getOrigin() {
        return origin;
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
