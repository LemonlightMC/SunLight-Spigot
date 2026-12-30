package su.nightexpress.sunlight.moduleImpl.glow.impl;

import net.kyori.adventure.text.format.NamedTextColor;

public class GlowState {

    private GlowEffect effect;
    private boolean enabled;
    private int phaseIndex;
    private long ticksInPhase;
    private GlowPhase currentPhase;

    public GlowState(GlowEffect effect, boolean enabled) {
        this.effect = effect;
        this.enabled = enabled;
        this.phaseIndex = 0;
        this.ticksInPhase = 0L;
        this.currentPhase = effect.getPhase(0);
    }

    public GlowEffect effect() {
        return this.effect;
    }

    public void setEffect(GlowEffect effect) {
        this.effect = effect;
        this.phaseIndex = 0;
        this.ticksInPhase = 0L;
        this.currentPhase = effect.getPhase(0);
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public GlowPhase currentPhase() {
        return this.currentPhase;
    }

    public NamedTextColor currentColor() {
        return this.currentPhase.color();
    }

    public long ticksInPhase() {
        return this.ticksInPhase;
    }

    public void setTicksInPhase(long ticksInPhase) {
        this.ticksInPhase = ticksInPhase;
    }

    public int phaseIndex() {
        return this.phaseIndex;
    }

    /**
     * Advances the animation by the given tick delta.
     *
     * @return true when the visible color changed.
     */
    public boolean tick(long deltaTicks) {
        if (!this.enabled || this.effect == null || !this.effect.isAnimated()) {
            return false;
        }

        this.ticksInPhase += Math.max(1L, deltaTicks);
        long duration = this.currentPhase.durationTicks();
        if (duration <= 0L) {
            duration = GlowPhase.DEFAULT_DURATION;
        }

        if (this.ticksInPhase < duration) {
            return false;
        }

        this.ticksInPhase = 0L;
        this.phaseIndex++;
        this.currentPhase = this.effect.getPhase(this.phaseIndex);
        return true;
    }

    public void resetAnimation() {
        this.phaseIndex = 0;
        this.ticksInPhase = 0L;
        this.currentPhase = this.effect == null ? new GlowPhase(NamedTextColor.WHITE, GlowPhase.INFINITE_DURATION) : this.effect.getPhase(0);
    }
}
