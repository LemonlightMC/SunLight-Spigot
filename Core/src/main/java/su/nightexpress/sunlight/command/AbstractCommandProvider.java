package su.nightexpress.sunlight.command;

import java.util.ArrayList;
import java.util.List;

import dev.jorel.commandapi.CommandAPICommand;
import su.nightexpress.nightcore.locale.LangContainer;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.user.UserManager;
import su.nightexpress.sunlight.utils.Utils;

public abstract class AbstractCommandProvider implements LangContainer {
    protected final SunLightPlugin plugin;
    protected String id;
    private final List<CommandAPICommand> commands;

    protected AbstractCommandProvider(final SunLightPlugin plugin, final String id) {
        if (plugin == null) {
            throw new IllegalArgumentException("Command Provider needs a plugin");
        }
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Command Provider id cant be empty");
        }
        this.plugin = plugin;
        this.id = Utils.lowercase(id.trim());
        this.commands = new ArrayList<>();
    }

    public abstract void setup();

    public void register(CommandAPICommand cmd) {
        commands.add(cmd);
    }

    public List<CommandAPICommand> commands() {
        return this.commands;
    }

    public String id() {
        return this.id;
    }

    public SunLightPlugin plugin() {
        return this.plugin;
    }

    public UserManager userManager() {
        return this.plugin.userManager();
    }

    public String permissionNamespace() {
        return null;
    }
}
