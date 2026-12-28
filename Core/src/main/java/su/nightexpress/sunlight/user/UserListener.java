package su.nightexpress.sunlight.user;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import su.nightexpress.nightcore.manager.AbstractListener;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.SLUtils;

public class UserListener extends AbstractListener<SunLightPlugin> {

    private final UserManager manager;

    public UserListener(final SunLightPlugin plugin, final UserManager manager) {
        super(plugin);
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(final PlayerQuitEvent event) {
        final Player player = event.getPlayer();
        this.manager.getOrFetch(player).thenAccept(user -> {
            user.setLastOnline(System.currentTimeMillis());
            SLUtils.getInetAddress(player).ifPresent(address -> {
                user.setLatestAddress(address);
            });
            if (user.isDirty()) {
                user.markClean();
                manager.update(user);
            } else {
                manager.tinyUpdate(user);
            }

            manager.cacheTemporary(user); // Cache temporary so user data is still accessible for a while.
        }).exceptionally(throwable -> {
            throwable.printStackTrace();
            return null;
        });
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPreJoin(final AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }

        manager.createIfNotExist(event.getUniqueId(), event.getName(), event.getAddress());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onJoin(final PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        this.manager.getOrFetch(player).thenAccept(user -> {
            SLUtils.getInetAddress(player).ifPresent(address -> {
                user.setLatestAddress(address);
                user.markDirty();
            });
        }).exceptionally(throwable -> {
            throwable.printStackTrace();
            return null;
        });
    }
}
