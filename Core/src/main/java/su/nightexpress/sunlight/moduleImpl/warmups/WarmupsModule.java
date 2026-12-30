package su.nightexpress.sunlight.moduleImpl.warmups;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.api.provider.WarmupsProvider;
import su.nightexpress.sunlight.api.provider.dto.WarmupKind;
import su.nightexpress.sunlight.api.provider.dto.WarmupView;
import su.nightexpress.sunlight.module.ModuleDefinition;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsConfig;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsLang;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsPerms;
import su.nightexpress.sunlight.moduleImpl.warmups.impl.CallbackWarmup;
import su.nightexpress.sunlight.moduleImpl.warmups.impl.TeleportWarmup;
import su.nightexpress.sunlight.moduleImpl.warmups.impl.Warmup;
import su.nightexpress.sunlight.moduleImpl.warmups.impl.WarmupType;
import su.nightexpress.sunlight.moduleImpl.warmups.listener.WarmupsListener;
import su.nightexpress.sunlight.teleport.TeleportContext;
import su.nightexpress.sunlight.teleport.TeleportManager;
import su.nightexpress.sunlight.teleport.TeleportType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class WarmupsModule extends Module implements WarmupsProvider {

    private final TeleportManager teleportManager;

    private final Map<UUID, Warmup> warmupByIdMap;
    private Set<TeleportType> handledTypes;

    public WarmupsModule(final ModuleDefinition<WarmupsModule> definition, final SunLightPlugin plugin) {
        super(definition, plugin);
        this.teleportManager = plugin.teleportManager();
        this.warmupByIdMap = new ConcurrentHashMap<>();
    }

    @Override
    protected void loadModule(final FileConfig config) {
        config.initializeOptions(WarmupsConfig.class);
        this.plugin.injectLang(WarmupsLang.class);
        handledTypes = WarmupsConfig.TELEPORT_HANDLED_TYPES.get();

        this.addListener(new WarmupsListener(this.plugin, this));
        // Must run on the main thread: tick touches Player#getLocation,
        // BossBar and particles which are not thread-safe.
        this.addTask(this::tickWarmups, Math.max(1L, WarmupsConfig.WARMUP_TICK_INTERVAL.get()));
    }

    @Override
    protected void unloadModule() {
        // Fail-safe: notify + refund is handled by Warmup#onCancel implementations;
        // never silently drop pending teleports here.
        this.cancelAllWarmups(false);
    }

    @Override
    public void registerPlaceholders(final PlaceholderRegistry registry) {

    }

    private void tickWarmups() {
        if (this.warmupByIdMap.isEmpty()) {
            return;
        }

        for (final Warmup warmup : new ArrayList<>(this.warmupByIdMap.values())) {
            final UUID playerId = warmup.getPlayer().getUniqueId();

            if (!this.warmupByIdMap.containsKey(playerId)) {
                continue;
            }

            try {
                if (warmup.isCompleted()) {
                    if (this.warmupByIdMap.remove(playerId, warmup)) {
                        warmup.complete();
                    }
                    continue;
                }

                if (!warmup.onTick()) {
                    if (this.warmupByIdMap.remove(playerId, warmup)) {
                        warmup.cancel(false);
                    }
                    continue;
                }

                if (warmup.isCompleted()) {
                    if (this.warmupByIdMap.remove(playerId, warmup)) {
                        warmup.complete();
                    }
                }
            }
            catch (final Exception exception) {
                exception.printStackTrace();
                if (this.warmupByIdMap.remove(playerId, warmup)) {
                    try {
                        warmup.cancel(true);
                    }
                    catch (Exception cancelException) {
                        cancelException.printStackTrace();
                    }
                }
            }
        }
    }

    public Warmup getWarmup(final Player player) {
        return this.warmupByIdMap.get(player.getUniqueId());
    }

    public Warmup getWarmup(@NotNull final UUID playerId) {
        return this.warmupByIdMap.get(playerId);
    }

    public boolean hasWarmup(final Player player) {
        return this.getWarmup(player) != null;
    }

    public Collection<Warmup> getWarmups() {
        return this.warmupByIdMap.values();
    }

    @Override
    public @Nullable WarmupView getWarmupInfo(@NotNull final Player player) {
        final Warmup warmup = this.getWarmup(player);
        return warmup == null ? null : this.toView(warmup);
    }

    @Override
    public @NotNull List<WarmupView> getActiveWarmups() {
        if (this.warmupByIdMap.isEmpty()) {
            return Collections.emptyList();
        }

        final List<WarmupView> list = new ArrayList<>(this.warmupByIdMap.size());
        for (final Warmup warmup : this.warmupByIdMap.values()) {
            list.add(this.toView(warmup));
        }
        return list;
    }

    public boolean shouldHandleTeleport(final Player player, final TeleportType type) {
        return this.handledTypes != null && !player.hasPermission(WarmupsPerms.BYPASS_TELEPORT) && this.handledTypes.contains(type);
    }

    @Override
    public boolean shouldHandleTeleport(@NotNull final Player player, @NotNull final String teleportTypeName) {
        final TeleportType type = su.nightexpress.nightcore.util.StringUtil.getEnum(teleportTypeName, TeleportType.class).orElse(null);
        return type != null && this.shouldHandleTeleport(player, type);
    }

    private WarmupView toView(@NotNull final Warmup warmup) {
        final WarmupKind kind = warmup.getType() == WarmupType.COMMAND ? WarmupKind.COMMAND : WarmupKind.TELEPORT;
        return new WarmupView(warmup.getPlayer().getUniqueId(), kind, warmup.getValue(), warmup.getRemainingSeconds(), warmup.getFinishTime());
    }

    @Override
    public boolean cancelWarmup(final Player player) {
        return this.cancelWarmup(player, false);
    }

    @Override
    public boolean cancelWarmup(final Player player, final boolean silent) {
        return this.cancelWarmup(player.getUniqueId(), silent);
    }

    public boolean cancelWarmup(@NotNull final UUID playerId, final boolean silent) {
        final Warmup warmup = this.warmupByIdMap.remove(playerId);
        if (warmup == null) {
            return false;
        }

        warmup.cancel(silent);
        return true;
    }

    @Override
    public void cancelAllWarmups(final boolean silent) {
        if (this.warmupByIdMap.isEmpty()) {
            return;
        }

        for (final UUID playerId : new ArrayList<>(this.warmupByIdMap.keySet())) {
            final Warmup warmup = this.warmupByIdMap.remove(playerId);
            if (warmup == null) continue;
            try {
                warmup.cancel(silent);
            }
            catch (final Exception exception) {
                exception.printStackTrace();
            }
        }
    }

    public void addWarmup(final Player player, final Warmup warmup) {
        this.cancelWarmup(player, true);

        if (warmup.getValue() <= 0) {
            warmup.complete();
            return;
        }

        warmup.init();
        this.warmupByIdMap.put(player.getUniqueId(), warmup);
    }

    @Override
    public boolean addWarmup(@NotNull final Player player, @NotNull final WarmupKind kind, final int seconds, @NotNull final Runnable onComplete) {
        final WarmupType type = kind == WarmupKind.COMMAND ? WarmupType.COMMAND : WarmupType.TELEPORT;
        final Warmup warmup = new CallbackWarmup(this, player, seconds, type, onComplete);
        this.addWarmup(player, warmup);
        return true;
    }

    public void handleTeleport(final TeleportContext context, final TeleportType type) {
        final Player player = context.getTarget();
        final int value = WarmupsConfig.TELEPORT_WARMUPS_BY_RANK.get().getSmallest(player);
        if (value <= 0) {
            this.teleportManager.move(context);
            return;
        }
        final Warmup warmup = new TeleportWarmup(this, player, value, context.getDestination(),
                () -> this.teleportManager.move(context));

        this.cancelWarmup(player, true);
        warmup.init();
        this.warmupByIdMap.put(player.getUniqueId(), warmup);
    }

    @Override
    public int getRemainingSeconds(@NotNull final Player player) {
        final Warmup warmup = this.getWarmup(player);
        return warmup == null ? 0 : warmup.getRemainingSeconds();
    }

    @Override
    public WarmupKind getWarmupType(@NotNull final Player player) {
        final Warmup warmup = this.getWarmup(player);
        if (warmup == null)
            return null;

        return warmup.getType() == WarmupType.COMMAND ? WarmupKind.COMMAND : WarmupKind.TELEPORT;
    }

    @Override
    public int getWarmupCount() {
        return this.warmupByIdMap.size();
    }

    @Override
    public UUID[] getWarmingPlayers() {
        return this.warmupByIdMap.keySet().toArray(UUID[]::new);
    }
}
