package su.nightexpress.sunlight.moduleImpl.warmups.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

import su.nightexpress.nightcore.manager.AbstractListener;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.api.event.SunlightPlayerTeleportEvent;
import su.nightexpress.sunlight.moduleImpl.warmups.WarmupsModule;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsConfig;
import su.nightexpress.sunlight.teleport.TeleportContext;
import su.nightexpress.sunlight.teleport.TeleportFlag;

public class WarmupsListener extends AbstractListener<SunLightPlugin> {

    private final WarmupsModule module;

    public WarmupsListener(final SunLightPlugin plugin, final WarmupsModule module) {
        super(plugin);
        this.module = module;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(final SunlightPlayerTeleportEvent event) {
        final TeleportContext context = event.getContext();

        if (event.isIntercepted() || context.hasSender()) {
            return;
        }
        if (context.hasFlag(TeleportFlag.BYPASS_WARMUP)) {
            return;
        }

        final Player player = context.getTarget();
        if (!this.module.shouldHandleTeleport(player, event.getType())) {
            return;
        }

        try {
            this.module.handleTeleport(context, event.getType());
            event.setIntercepted(true);
        }
        catch (Throwable exception) {
            // Do not swallow the original teleport if warmup start fails.
            this.module.error("Failed to start warmup for " + player.getName() + ", teleporting immediately.", exception);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWarmupQuit(final PlayerQuitEvent event) {
        this.module.cancelWarmup(event.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWarmupDeath(final PlayerDeathEvent event) {
        this.module.cancelWarmup(event.getEntity(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWarmupTeleport(final PlayerTeleportEvent event) {
        if (!WarmupsConfig.WARMUP_CANCEL_ON_TELEPORT.get()) {
            return;
        }

        this.module.cancelWarmup(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWarmupInteract(final PlayerInteractEvent event) {
        if (!WarmupsConfig.WARMUP_CANCEL_ON_INTERACT.get()) {
            return;
        }

        final Player player = event.getPlayer();
        if (!this.module.hasWarmup(player)) {
            return;
        }

        if (event.useItemInHand() == Event.Result.DENY && event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }

        if (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK) {
            this.module.cancelWarmup(player);
            return;
        }

        if (event.getClickedBlock() != null && event.getClickedBlock().getType().isInteractable()) {
            this.module.cancelWarmup(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWarmupDamage(final EntityDamageEvent event) {
        if (WarmupsConfig.WARMUP_CANCEL_ON_DAMAGE.get()) {
            if (event.getEntity() instanceof final Player victim && this.module.hasWarmup(victim)) {
                this.module.cancelWarmup(victim);
            }
        }

        if (WarmupsConfig.WARMUP_CANCEL_ON_DEAL_DAMAGE.get()) {
            if (event.getDamageSource().getCausingEntity() instanceof final Player damager
                    && this.module.hasWarmup(damager)) {
                this.module.cancelWarmup(damager);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWarmupSneak(final PlayerToggleSneakEvent event) {
        if (!WarmupsConfig.WARMUP_CANCEL_ON_SNEAK.get()) {
            return;
        }

        final Player player = event.getPlayer();
        if (!this.module.hasWarmup(player)) {
            return;
        }

        this.module.cancelWarmup(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWarmupCommand(final PlayerCommandPreprocessEvent event) {
        if (!WarmupsConfig.WARMUP_CANCEL_ON_COMMAND.get()) {
            return;
        }

        final Player player = event.getPlayer();
        if (!this.module.hasWarmup(player)) {
            return;
        }

        this.module.cancelWarmup(player);
    }
}
