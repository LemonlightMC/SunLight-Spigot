package su.nightexpress.sunlight.moduleImpl.glow.impl;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

import java.util.Locale;

/**
 * One step of a glow effect: a single vanilla color shown for a fixed
 * amount of ticks before switching to the next phase.
 */
public record GlowPhase(NamedTextColor color, long durationTicks) {

    public static final long MIN_DURATION = 1L;
    public static final long MAX_DURATION = 1200L;
    public static final long DEFAULT_DURATION = 20L;
    public static final long INFINITE_DURATION = -1L;

    public GlowPhase {
        if (color == null) {
            throw new IllegalArgumentException("color must not be null");
        }
        if (durationTicks != INFINITE_DURATION) {
            durationTicks = Math.clamp(durationTicks, MIN_DURATION, MAX_DURATION);
        }
    }

    /**
     * Parses a phase token, e.g. {@code RED}, {@code RED@40} or {@code red:40}.
     *
     * @return null when the color is unknown or the token is blank.
     */
    public static GlowPhase parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        raw = raw.trim();

        String colorPart = raw;
        long duration = DEFAULT_DURATION;

        final int sep = Math.max(raw.lastIndexOf('@'), raw.lastIndexOf(':'));
        if (sep >= 0) {
            colorPart = raw.substring(0, sep).trim();
            final String durationPart = raw.substring(sep + 1).trim();
            if (!durationPart.isEmpty()) {
                try {
                    duration = Long.parseLong(durationPart);
                } catch (final NumberFormatException exception) {
                    return null;
                }
            }
        }

        final NamedTextColor color = GlowEffect.parseColor(colorPart);
        if (color == null) {
            return null;
        }
        return new GlowPhase(color, duration);
    }

    public String encode() {
        return this.color.toString().toLowerCase(Locale.ROOT) + "@" + this.durationTicks;
    }

    public Material material() {
        if (color.equals(NamedTextColor.WHITE)) {
            return Material.WHITE_WOOL;
        }
        if (color.equals(NamedTextColor.GRAY)) {
            return Material.LIGHT_GRAY_WOOL;
        }
        if (color.equals(NamedTextColor.DARK_GRAY)) {
            return Material.GRAY_WOOL;
        }
        if (color.equals(NamedTextColor.BLACK)) {
            return Material.BLACK_WOOL;
        }
        if (color.equals(NamedTextColor.RED) || color.equals(NamedTextColor.DARK_RED)) {
            return Material.RED_WOOL;
        }
        if (color.equals(NamedTextColor.GOLD)) {
            return Material.ORANGE_WOOL;
        }
        if (color.equals(NamedTextColor.YELLOW)) {
            return Material.YELLOW_WOOL;
        }
        if (color.equals(NamedTextColor.GREEN)) {
            return Material.LIME_WOOL;
        }
        if (color.equals(NamedTextColor.DARK_GREEN)) {
            return Material.GREEN_WOOL;
        }
        if (color.equals(NamedTextColor.AQUA)) {
            return Material.LIGHT_BLUE_WOOL;
        }
        if (color.equals(NamedTextColor.DARK_AQUA)) {
            return Material.CYAN_WOOL;
        }
        if (color.equals(NamedTextColor.BLUE) || color.equals(NamedTextColor.DARK_BLUE)) {
            return Material.BLUE_WOOL;
        }
        if (color.equals(NamedTextColor.LIGHT_PURPLE)) {
            return Material.MAGENTA_WOOL;
        }
        if (color.equals(NamedTextColor.DARK_PURPLE)) {
            return Material.PURPLE_WOOL;
        }
        return Material.WHITE_WOOL;
    }

    @Override
    public String toString() {
        return this.color.toString().toLowerCase(Locale.ROOT) + "@" + this.durationTicks;
    }
}
