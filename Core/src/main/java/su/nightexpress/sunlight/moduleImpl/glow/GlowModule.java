package su.nightexpress.sunlight.moduleImpl.glow;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.util.bukkit.NightTask;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.api.provider.GlowProvider;
import su.nightexpress.sunlight.exception.ModuleLoadException;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.module.ModuleDefinition;
import su.nightexpress.sunlight.moduleImpl.glow.command.GlowCommandProvider;
import su.nightexpress.sunlight.moduleImpl.glow.config.GlowLang;
import su.nightexpress.sunlight.moduleImpl.glow.config.GlowSettings;
import su.nightexpress.sunlight.moduleImpl.glow.data.GlowDataManager;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowHandler;
import su.nightexpress.sunlight.moduleImpl.glow.menu.GlowMenu;
import su.nightexpress.sunlight.user.property.UserPropertyRegistry;

public class GlowModule extends Module implements GlowProvider {

    private final GlowSettings settings;
    private final GlowDataManager dataManager;
    private final GlowHandler handler;

    private GlowMenu menu;

    public GlowModule(@NotNull ModuleDefinition<GlowModule> definition, @NotNull SunLightPlugin plugin) {
        super(definition, plugin);
        this.settings = new GlowSettings();
        this.dataManager = new GlowDataManager(dataHandler);
        this.handler = new GlowHandler(this, this.dataManager);
    }

    @Override
    protected void loadModule(@NotNull FileConfig config) throws ModuleLoadException {
        this.settings.load(config);
        this.plugin.injectLang(GlowLang.class);

        UserPropertyRegistry.register(GlowHandler.PROPERTY_GLOW_ENABLED);
        UserPropertyRegistry.register(GlowHandler.PROPERTY_GLOW_SELECTED);

        this.dataManager.init();

        this.addListener(new GlowListener(this.plugin, this));

        this.menu = new GlowMenu(this.plugin, this);
        this.menu.load(this.plugin, FileConfig.load(this.getLocalUIPath(), "glow.yml"));

        this.commandRegistry.addProvider(new GlowCommandProvider(this));

        this.addTask(NightTask.create(this.plugin, this.handler::tick, this.settings.getUpdateInterval()));
    }

    @Override
    protected void unloadModule() {
        this.handler.shutdown();
        this.menu = null;
    }

    @Override
    public void registerPlaceholders(@NotNull PlaceholderRegistry registry) {
        GlowPlaceholders.register(this, registry);
    }

    @Override
    public @Nullable String getGlowColor(@NotNull Player player) {
        return this.handler.getCurrentColorName(player);
    }

    @Override
    public boolean isGlowEnabled(@NotNull Player player) {
        return this.handler.isEnabled(player);
    }

    @NotNull
    public GlowSettings settings() {
        return this.settings;
    }

    @NotNull
    public GlowHandler handler() {
        return this.handler;
    }

    @NotNull
    public GlowDataManager dataManager() {
        return this.dataManager;
    }

    public void openGlowMenu(@NotNull Player player) {
        if (this.menu == null) {
            return;
        }
        this.menu.open(player);
    }

    public void refresh(@NotNull Player player) {
        this.handler.applyGlow(player);
    }
}
