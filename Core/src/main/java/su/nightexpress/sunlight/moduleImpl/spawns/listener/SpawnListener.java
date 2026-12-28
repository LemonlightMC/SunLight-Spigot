package su.nightexpress.sunlight.moduleImpl.spawns.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import su.nightexpress.nightcore.manager.AbstractListener;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.spawns.model.Spawn;
import su.nightexpress.sunlight.moduleImpl.spawns.SpawnsModule;
import su.nightexpress.sunlight.user.SunUser;

public class SpawnListener extends AbstractListener<SunLightPlugin> {

    private final SpawnsModule module;

    public SpawnListener(SunLightPlugin plugin, SpawnsModule module) {
        super(plugin);
        this.module = module;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onSpawnJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        this.plugin.userManager().getOrFetch(player).thenAccept(user -> this.plugin.runTask(() -> {
            if (!player.isOnline()) {
                return;
            }

            Spawn spawn;
            if (!user.hasPlayedBefore()) {
                if (!this.module.settings.isNewPlayersSpawnEnabled()) {
                    return;
                }

                spawn = this.module.getNewbieSpawn(player);
            } else {
                spawn = this.module.getLoginSpawn(player);
            }

            if (spawn == null || !spawn.isActive()) {
                return;
            }

            this.module.teleport(spawn, player, true, true);
        })).whenComplete(su.nightexpress.sunlight.utils.Utils::printStacktrace);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSpawnRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (player.getRespawnLocation() != null && !this.module.settings.isOverridePlayerRespawnLocation())
            return;

        Spawn spawn = this.module.getDeathSpawn(player);
        if (spawn == null || !spawn.isActive())
            return;

        event.setRespawnLocation(spawn.getLocation());
    }
}
