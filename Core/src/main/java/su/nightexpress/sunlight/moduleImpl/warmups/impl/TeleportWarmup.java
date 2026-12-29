package su.nightexpress.sunlight.moduleImpl.warmups.impl;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import su.nightexpress.nightcore.bridge.bossbar.NightBarColor;
import su.nightexpress.nightcore.bridge.bossbar.NightBarOverlay;
import su.nightexpress.sunlight.moduleImpl.warmups.WarmupsModule;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsConfig;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsLang;

public class TeleportWarmup extends Warmup {

    private final Location destination;
    private final Runnable callback;

    public TeleportWarmup(final WarmupsModule module, final Player player, final int countdown,
            final Location destination,
            final Runnable callback) {
        super(module, player, countdown);
        this.destination = destination.clone();
        this.callback = callback;
    }

    @Override
    protected void onInit() {
        this.module.sendPrefixed(WarmupsLang.WARMUP_TELEPORT_NOTIFY, this.player);
    }

    @Override
    protected void onComplete() {
        this.callback.run();
    }

    @Override
    protected void onCancel(final boolean silent) {
        if (!silent) {
            this.module.sendPrefixed(WarmupsLang.WARMUP_TELEPORT_CANCEL, this.player);
        }
    }

    @Override

    public WarmupType getType() {
        return WarmupType.TELEPORT;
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

    public Location getDestination() {
        return this.destination;
    }
}
