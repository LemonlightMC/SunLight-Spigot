package su.nightexpress.sunlight.module;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.function.Consumer;

import org.bukkit.command.CommandSender;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.locale.message.LangMessage;
import su.nightexpress.nightcore.manager.AbstractManager;
import su.nightexpress.nightcore.ui.dialog.wrap.DialogRegistry;
import su.nightexpress.nightcore.util.placeholder.PlaceholderContext;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.command.CommandRegistry;
import su.nightexpress.sunlight.config.Config;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.exception.ModuleLoadException;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.user.UserManager;

public abstract class Module extends AbstractManager<SunLightPlugin> {

    private final String id;
    protected final Path path;
    protected final ModuleDefinition<?> definition;

    protected final DataHandler dataHandler;
    protected final UserManager userManager;
    protected final CommandRegistry commandRegistry;
    protected final DialogRegistry dialogRegistry;

    private final String logPrefix;

    protected Module(final ModuleDefinition<?> definition, final SunLightPlugin plugin) {
        super(plugin);
        this.id = definition.id();
        this.path = definition.path(plugin);
        this.definition = definition;

        this.dataHandler = plugin.dataHandler();
        this.userManager = plugin.userManager();
        this.commandRegistry = plugin.commandRegistry();
        this.dialogRegistry = plugin.dialogRegistry();

        this.logPrefix = "[" + this.definition.name() + "] ";
    }

    public void init() {
        this.initModule();
    }

    @Override
    protected final void onLoad() throws ModuleLoadException {
        final FileConfig config = this.getConfig();

        this.loadModule(config);

        config.saveChanges();
    }

    @Override
    protected final void onShutdown() {
        this.unloadModule();
    }

    protected void initModule() {

    }

    protected abstract void loadModule(FileConfig config) throws ModuleLoadException;

    protected abstract void unloadModule();

    public abstract void registerPlaceholders(PlaceholderRegistry registry);

    public final FileConfig getConfig() {
        return FileConfig.load(this.path.toString(), "settings.yml");
    }

    public final String getId() {
        return this.id;
    }

    public String getPermissionNamespace() {
        return this.id;
    }

    public final UserManager userManager() {
        return this.userManager;
    }

    public final DataHandler dataHandler() {
        return this.dataHandler;
    }

    public final SunLightPlugin plugin() {
        return this.plugin;
    }

    public final String getName() {
        return this.definition.name();
    }

    public final String getSystemPath() {
        return this.path.toString();
    }

    public final String getLocalUIPath() {
        return Paths.get(this.path.toString(), Config.DIR_MENU).toString();
    }

    public final void debug(final String msg) {
        this.plugin.debug(this.logPrefix + msg);
    }

    public final void info(final String msg) {
        this.plugin.info(this.logPrefix + msg);
    }

    public final void warn(final String msg) {
        this.plugin.warn(this.logPrefix + msg);
    }

    public final void warn(final String msg, final Throwable throwable) {
        this.plugin.warn(this.logPrefix + msg, throwable);
    }

    public final void error(final String msg) {
        this.plugin.error(this.logPrefix + msg);
    }

    public final void error(final String msg, final Throwable throwable) {
        this.plugin.error(this.logPrefix + msg, throwable);
    }

    public LangMessage getPrefixed(final MessageLocale locale) {
        return locale.withPrefix(this.definition.prefix());
    }

    public void sendPrefixed(final MessageLocale locale, final CommandSender sender) {
        this.getPrefixed(locale).send(sender);
    }

    public void sendPrefixed(final MessageLocale locale, final CommandSender sender,
            final Consumer<PlaceholderContext.Builder> consumer) {
        this.getPrefixed(locale).sendWith(sender, consumer);
    }

    public void sendPrefixed(final MessageLocale locale, final CommandSender sender, final PlaceholderContext context) {
        this.getPrefixed(locale).sendWith(sender, context);
    }

    public void sendPrefixed(final MessageLocale locale, final Collection<? extends CommandSender> receivers) {
        this.getPrefixed(locale).send(receivers);
    }

    public void sendPrefixed(final MessageLocale locale, final Collection<? extends CommandSender> receivers,
            final Consumer<PlaceholderContext.Builder> consumer) {
        this.getPrefixed(locale).sendWith(receivers, consumer);
    }

    public void sendPrefixed(final MessageLocale locale, final Collection<? extends CommandSender> receivers,
            final PlaceholderContext context) {
        this.getPrefixed(locale).sendWith(receivers, context);
    }

    public void broadcastPrefixed(final MessageLocale locale) {
        this.getPrefixed(locale).broadcast();
    }

    public void broadcastPrefixed(final MessageLocale locale, final Consumer<PlaceholderContext.Builder> consumer) {
        this.getPrefixed(locale).broadcastWith(consumer);
    }

    public void broadcastPrefixed(final MessageLocale locale, final PlaceholderContext context) {
        this.getPrefixed(locale).broadcastWith(context);
    }
}
