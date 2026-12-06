package su.nightexpress.sunlight.command;

import su.nightexpress.nightcore.configuration.AbstractConfig;
import su.nightexpress.nightcore.configuration.ConfigProperty;
import su.nightexpress.nightcore.configuration.ConfigTypes;

public class CommandSettings extends AbstractConfig {

    private final ConfigProperty<Boolean> cooldownsEnabled = this.addProperty(ConfigTypes.BOOLEAN,
            "Commands.Cooldowns.Enabled",
            true,
            "When enabled, allows to set cooldown on any of SunLight's commands.");

    private final ConfigProperty<Boolean> costsEnabled = this.addProperty(ConfigTypes.BOOLEAN, "Commands.Costs.Enabled",
            true,
            "When enabled, allows to set money costs on any of SunLight's commands.");

    public boolean isCooldownsEnabled() {
        return this.cooldownsEnabled.get();
    }

    public boolean isCostsEnabled() {
        return this.costsEnabled.get();
    }
}
