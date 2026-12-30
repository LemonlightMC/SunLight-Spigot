package su.nightexpress.sunlight.moduleImpl.glow.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowEffect;

public class PlayerGlowChangeEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final GlowEffect effect;
    private boolean cancelled;

    public PlayerGlowChangeEvent(Player player, GlowEffect effect) {
        super(player);
        this.effect = effect;
    }

    public GlowEffect getEffect() {
        return this.effect;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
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
