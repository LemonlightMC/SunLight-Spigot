package su.nightexpress.sunlight.moduleImpl.spawns.model;

import org.bukkit.entity.Player;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.config.Writeable;
import su.nightexpress.nightcore.util.LowerCase;
import su.nightexpress.nightcore.util.Players;
import su.nightexpress.sunlight.SLPlaceholders;

import java.util.Set;

public class SpawnRule implements Writeable {

    private boolean enabled;
    private Set<String> ranks;

    public SpawnRule(boolean enabled, Set<String> ranks) {
        this.enabled = enabled;
        this.ranks = ranks;
    }

    public static SpawnRule read(FileConfig config, String path) {
        boolean enabled = config.getBoolean(path + ".Enabled");
        Set<String> ranks = Set.of(config.getStringSet(path + ".Ranks").stream().map(LowerCase.INTERNAL::apply)
                .toArray(String[]::new));

        return new SpawnRule(enabled, ranks);
    }

    @Override
    public void write(FileConfig config, String path) {
        config.set(path + ".Enabled", this.enabled);
        config.set(path + ".Ranks", this.ranks);
    }

    public boolean isApplicable(Player player) {
        if (!this.enabled)
            return false;
        if (this.ranks.contains(SLPlaceholders.WILDCARD))
            return true;

        Set<String> playerRanks = Players.getInheritanceGroups(player);
        return playerRanks.stream().anyMatch(this.ranks::contains);
    }

    public boolean enabled() {
        return this.enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Set<String> ranks() {
        return this.ranks;
    }

    public void setRanks(Set<String> ranks) {
        this.ranks = ranks;
    }
}
