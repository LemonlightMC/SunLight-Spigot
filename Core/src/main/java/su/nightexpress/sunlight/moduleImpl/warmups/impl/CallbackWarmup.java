package su.nightexpress.sunlight.moduleImpl.warmups.impl;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import su.nightexpress.nightcore.bridge.bossbar.NightBarColor;
import su.nightexpress.nightcore.bridge.bossbar.NightBarOverlay;
import su.nightexpress.sunlight.moduleImpl.warmups.WarmupsModule;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsConfig;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsLang;

public class CallbackWarmup extends Warmup {

    private final WarmupType type;
    private final Runnable callback;

    public CallbackWarmup(@NotNull final WarmupsModule module,
                          @NotNull final Player player,
                          final int countdown,
                          @NotNull final WarmupType type,
                          @NotNull final Runnable callback) {
        super(module, player, countdown);
        this.type = type;
        this.callback = callback;
    }

    @Override
    protected void onInit() {
        if (this.type == WarmupType.TELEPORT) {
            this.module.sendPrefixed(WarmupsLang.WARMUP_TELEPORT_NOTIFY, this.player);
        }
    }

    @Override
    protected void onComplete() {
        this.callback.run();
    }

    @Override
    protected void onCancel(final boolean silent) {
        if (!silent && this.type == WarmupType.TELEPORT) {
            this.module.sendPrefixed(WarmupsLang.WARMUP_TELEPORT_CANCEL, this.player);
        }
    }

    @Override
    public WarmupType getType() {
        return this.type;
    }

    @Override
    protected String getIndicatorTitle() {
        return WarmupsConfig.BAR_INDICATOR_TELEPORT_TITLE.get();
    }

    @Override
    protected NightBarColor getIndicatorColor() {
        return WarmupsConfig.BAR_INDICATOR_TELEPORT_COLOR.get();
    }

    @Override
    protected NightBarOverlay getIndicatorStyle() {
        return WarmupsConfig.BAR_INDICATOR_TELEPORT_STYLE.get();
    }
}
