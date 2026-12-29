package su.nightexpress.sunlight.user;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import su.nightexpress.nightcore.manager.AbstractListener;
import su.nightexpress.sunlight.SLUtils;
import su.nightexpress.sunlight.SunLightPlugin;

import java.util.concurrent.CompletableFuture;

public class UserListener extends AbstractListener<SunLightPlugin> {

    private final UserManager manager;

    public UserListener(final SunLightPlugin plugin, final UserManager manager) {
        super(plugin);
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(final PlayerQuitEvent event) {
        final Player player = event.getPlayer();
        this.manager.getOrFetch(player).thenCompose(user -> {
            user.setLastOnline(System.currentTimeMillis());
            SLUtils.getInetAddress(player).ifPresent(user::setLatestAddress);

            final boolean dirty = user.isDirty();
            if (dirty) {
                user.markClean();
            }

            final CompletableFuture<Void> saveFuture = dirty ? this.manager.update(user) : this.manager.tinyUpdate(user);
            return saveFuture.whenComplete((ignored, throwable) -> {
                if (throwable != null) {
                    user.markDirty(); // Retry later (full update) if either save path fails.
                    this.plugin.error("[Users] Failed to save user on quit: " + player.getName() + " (" + player.getUniqueId() + ")");
                    throwable.printStackTrace();
                }
                // Cache temporary so user data is still accessible for a while.
                this.manager.cacheTemporary(user);
            });
        }).exceptionally(throwable -> {
            this.plugin.error("[Users] Failed to handle quit for " + player.getName() + " (" + player.getUniqueId() + "): " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPreJoin(final AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }

        try {
            this.manager.createIfNotExist(event.getUniqueId(), event.getName(), event.getAddress()).join();
        } catch (final Exception exception) {
            this.plugin.error("[Users] Failed to prepare user record for " + event.getName() + " (" + event.getUniqueId() + "): " + exception.getMessage());
            exception.printStackTrace();
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onJoin(final PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        this.manager.getOrFetch(player).thenAccept(user -> {
            SLUtils.getInetAddress(player).ifPresent(address -> {
                user.setLatestAddress(address);
                user.markDirty();
            });
            this.manager.cachePermanent(user);
        }).exceptionally(throwable -> {
            this.plugin.error("[Users] Failed to handle join for " + player.getName() + " (" + player.getUniqueId() + "): " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }
}
