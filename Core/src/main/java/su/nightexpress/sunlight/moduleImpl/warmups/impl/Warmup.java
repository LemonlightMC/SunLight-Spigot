package su.nightexpress.sunlight.moduleImpl.warmups.impl;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import su.nightexpress.nightcore.bridge.bossbar.NightBarColor;
import su.nightexpress.nightcore.bridge.bossbar.NightBarOverlay;
import su.nightexpress.nightcore.bridge.bossbar.NightBossBar;
import su.nightexpress.nightcore.util.BossBarUtils;
import su.nightexpress.sunlight.utils.TimeUtil;
import su.nightexpress.nightcore.util.text.night.NightMessage;
import su.nightexpress.nightcore.util.time.TimeFormats;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.moduleImpl.warmups.WarmupsModule;
import su.nightexpress.sunlight.moduleImpl.warmups.config.WarmupsConfig;

import java.util.concurrent.TimeUnit;

public abstract class Warmup {

    protected final WarmupsModule module;
    protected final Player player;
    protected final int value;
    protected final long initTime;
    protected final long finishTime;
    protected final Location originLocation;

    protected NightBossBar indicator;
    protected long particleStep;

    public Warmup(final WarmupsModule module, final Player player, final int countdown) {
        this.module = module;
        this.player = player;
        this.value = countdown;
        this.initTime = System.currentTimeMillis();
        this.finishTime = TimeUtil.createFutureTimestamp(countdown);
        this.originLocation = player.getLocation().clone();
    }

    protected abstract void onInit();

    protected abstract void onComplete();

    protected abstract void onCancel(boolean silent);

    public abstract WarmupType getType();

    protected abstract String getIndicatorTitle();

    protected abstract NightBarColor getIndicatorColor();

    protected abstract NightBarOverlay getIndicatorStyle();

    public void complete() {
        this.clear();
        this.onComplete();
    }

    public void cancel(final boolean silent) {
        this.clear();
        this.onCancel(silent);
    }

    protected void clear() {
        if (this.indicator == null)
            return;

        this.indicator.removeViewers();
        this.indicator.setProgress(0F);
        this.indicator = null;
    }

    public void init() {
        if (WarmupsConfig.BAR_INDICATOR_ENABLED.get()) {
            this.indicator = BossBarUtils.createBossBar("", this.getIndicatorColor(), this.getIndicatorStyle());
            this.indicator.addViewer(this.player);
            this.indicator.setProgress(1F);
            // this.indicator.setVisible(true);
            this.updateIndicator();
        }

        this.onInit();
    }

    public Player getPlayer() {
        return this.player;
    }

    public int getValue() {
        return this.value;
    }

    public void updateIndicator() {
        if (this.indicator == null) {
            return;
        }

        final long current = System.currentTimeMillis();
        final long timeleft = Math.max(0, (this.finishTime - current));

        this.indicator.setProgress(Math.max(0, 1F - (current - this.initTime) / (this.finishTime - this.initTime)));
        this.indicator.setName(NightMessage.parse(this.getIndicatorTitle().replace(SLPlaceholders.GENERIC_TIME,
                TimeFormats.toSeconds(timeleft))));
    }

    /**
     * @return {@code true} if the warmup should continue ticking, {@code false} if it should be cancelled.
     */
    public boolean onTick() {
        if (!this.player.isOnline() || this.player.isDead()) {
            return false;
        }
        if (this.isMovementCancelled()) {
            return false;
        }

        try {
            if (WarmupsConfig.WARMUP_PARTICLES_ENABLED.get()) {
                this.playParticles();
            }
        }
        catch (Exception ignored) {
            // Visual only.
        }

        try {
            this.updateIndicator();
        }
        catch (Exception ignored) {
            // Visual only.
        }

        return true;
    }

    protected boolean isMovementCancelled() {
        if (!WarmupsConfig.WARMUP_CANCEL_ON_MOVE.get()) {
            return false;
        }

        try {
            final Location current = this.player.getLocation();
            if (this.originLocation.getWorld() == null || current.getWorld() == null) {
                return true;
            }
            if (!this.originLocation.getWorld().equals(current.getWorld())) {
                return true;
            }

            return current.distance(this.originLocation) > WarmupsConfig.WARMUP_MOVEMENT_THRESHOLD.get();
        }
        catch (Exception exception) {
            // Be lenient: a failed movement check should not cancel/kill an active warmup.
            return false;
        }
    }

    private void playParticles() {
        if (this.particleStep == 30) {
            this.particleStep = 0;
        }

        final Location location = this.originLocation.clone().add(0, 0.05D * this.particleStep, 0);

        final double x = Math.PI / WarmupsConfig.EFFECT_X.get() * this.particleStep;
        final double z = this.particleStep * WarmupsConfig.EFFECT_Z1.get() % WarmupsConfig.EFFECT_Z2.get();
        final double y = WarmupsConfig.EFFECT_Y.get();

        final Location left = getPointOnCircle(location, true, x, y, z);
        final Location right = getPointOnCircle(location, true, x - Math.PI, y, z);

        WarmupsConfig.WARMUP_PARTICLES_LEFT.get().play(player, left, 0, 1);
        WarmupsConfig.WARMUP_PARTICLES_RIGHT.get().play(player, right, 0, 1);

        this.particleStep++;
    }

    public boolean isCompleted() {
        return TimeUtil.isPassed(this.finishTime);
    }

    /** Epoch milliseconds at which this warmup completes. */
    public long getFinishTime() {
        return this.finishTime;
    }

    /** Seconds left, rounded up, never negative. */
    public int getRemainingSeconds() {
        return (int) Math.max(0L, TimeUnit.MILLISECONDS.toSeconds(this.finishTime - System.currentTimeMillis()));
    }

    private static Location getPointOnCircle(final Location location, final boolean doCopy, final double x,
            final double z, final double y) {
        return (doCopy ? location.clone() : location).add(Math.cos(x) * z, y, Math.sin(x) * z);
    }
}
