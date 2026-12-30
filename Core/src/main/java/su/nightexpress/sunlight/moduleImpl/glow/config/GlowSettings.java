package su.nightexpress.sunlight.moduleImpl.glow.config;

import net.kyori.adventure.text.format.NamedTextColor;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.configuration.AbstractConfig;
import su.nightexpress.nightcore.configuration.ConfigProperty;
import su.nightexpress.nightcore.configuration.ConfigType;
import su.nightexpress.nightcore.configuration.ConfigTypes;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowEffect;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowPhase;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class GlowSettings extends AbstractConfig {

    private static final ConfigType<GlowEffect> GLOW_EFFECT_TYPE = ConfigType.of(
            GlowEffect::read,
            (config, path, value) -> value.write(config, path)
    );

    private final ConfigProperty<Long> updateInterval = this.addProperty(
            ConfigTypes.LONG,
            "Animation.Update_Interval",
            5L,
            "How often (in ticks) the animation task runs.",
            "[1 second = 20 ticks]",
            "[Lower = smoother animation, but more packets.]"
    );

    private final ConfigProperty<Boolean> restoreOnJoin = this.addProperty(
            ConfigTypes.BOOLEAN,
            "Restore_On_Join",
            true,
            "Sets whether a player's glow should be re-applied when they join."
    );

    private final ConfigProperty<Map<String, GlowEffect>> effects = this.addProperty(
            ConfigTypes.forMapWithLowerKeys(GLOW_EFFECT_TYPE),
            "Effects",
            createDefaultEffects(),
            "Available glow effects players can choose from. Global presets.",
            "",
            "[ SETTINGS DESCRIPTION ]",
            "├── Name: Display name shown in menus and commands.",
            "├── Material: Menu icon material name (optional).",
            "├── Phases: List of 'COLOR@DURATION' tokens, e.g. 'red@40', 'gold@20'.",
            "│     -> Colors: Named text colors, e.g. red, gold, yellow, green, aqua, blue, etc.",
            "│     -> Duration: Per-phase duration in ticks (20 = 1 second, 1-1200).",
            "│     -> One phase = static color. Multiple phases = animated glow."
    );

    private List<String> effectKeys;

    public void load(FileConfig config) {
        super.load(config);
        this.effectKeys = this.effects.get().keySet().stream().sorted().toList();
    }

    public long getUpdateInterval() {
        return Math.max(1L, this.updateInterval.get());
    }

    public boolean isRestoreOnJoin() {
        return this.restoreOnJoin.get();
    }

    public Map<String, GlowEffect> getDefaultEffects() {
        return this.effects.get();
    }

    public List<String> getDefaultEffectsKeys() {
        return this.effectKeys;
    }

    public static final List<String> VANILLA_COLORS = List.of(
            "white", "gray", "dark_gray", "black", "red", "dark_red", "gold", "yellow",
            "green", "dark_green", "aqua", "dark_aqua", "blue", "dark_blue",
            "light_purple", "dark_purple"
    );

    public static Map<String, GlowEffect> createDefaultEffects() {
        final Map<String, GlowEffect> map = new LinkedHashMap<>();

        addStatic(map, "white", "<white>White", NamedTextColor.WHITE);
        addStatic(map, "gray", "<gray>Gray", NamedTextColor.GRAY);
        addStatic(map, "dark_gray", "<dark_gray>Dark Gray", NamedTextColor.DARK_GRAY);
        addStatic(map, "black", "<black>Black", NamedTextColor.BLACK);
        addStatic(map, "red", "<red>Red", NamedTextColor.RED);
        addStatic(map, "dark_red", "<dark_red>Dark Red", NamedTextColor.DARK_RED);
        addStatic(map, "gold", "<gold>Gold", NamedTextColor.GOLD);
        addStatic(map, "yellow", "<yellow>Yellow", NamedTextColor.YELLOW);
        addStatic(map, "green", "<green>Green", NamedTextColor.GREEN);
        addStatic(map, "dark_green", "<dark_green>Dark Green", NamedTextColor.DARK_GREEN);
        addStatic(map, "aqua", "<aqua>Aqua", NamedTextColor.AQUA);
        addStatic(map, "dark_aqua", "<dark_aqua>Dark Aqua", NamedTextColor.DARK_AQUA);
        addStatic(map, "blue", "<blue>Blue", NamedTextColor.BLUE);
        addStatic(map, "dark_blue", "<dark_blue>Dark Blue", NamedTextColor.DARK_BLUE);
        addStatic(map, "pink", "<light_purple>Pink", NamedTextColor.LIGHT_PURPLE);
        addStatic(map, "purple", "<dark_purple>Purple", NamedTextColor.DARK_PURPLE);

        map.put("rainbow", new GlowEffect("rainbow", "<red>R<gold>a<yellow>i<green>n<aqua>b<blue>o<light_purple>w",
                new GlowPhase(NamedTextColor.RED, 10L),
                new GlowPhase(NamedTextColor.GOLD, 10L),
                new GlowPhase(NamedTextColor.YELLOW, 10L),
                new GlowPhase(NamedTextColor.GREEN, 10L),
                new GlowPhase(NamedTextColor.AQUA, 10L),
                new GlowPhase(NamedTextColor.BLUE, 10L),
                new GlowPhase(NamedTextColor.LIGHT_PURPLE, 10L)
        ));

        map.put("sunset", new GlowEffect("sunset", "<gold>Sunset",
                new GlowPhase(NamedTextColor.RED, 20L),
                new GlowPhase(NamedTextColor.GOLD, 20L),
                new GlowPhase(NamedTextColor.YELLOW, 20L)
        ));

        map.put("ocean", new GlowEffect("ocean", "<aqua>Ocean",
                new GlowPhase(NamedTextColor.DARK_BLUE, 20L),
                new GlowPhase(NamedTextColor.BLUE, 20L),
                new GlowPhase(NamedTextColor.AQUA, 20L),
                new GlowPhase(NamedTextColor.GREEN, 20L)
        ));

        map.put("candy", new GlowEffect("candy", "<light_purple>Candy",
                new GlowPhase(NamedTextColor.LIGHT_PURPLE, 15L),
                new GlowPhase(NamedTextColor.DARK_PURPLE, 15L),
                new GlowPhase(NamedTextColor.AQUA, 15L),
                new GlowPhase(NamedTextColor.DARK_AQUA, 15L)
        ));

        map.put("alert", new GlowEffect("alert", "<red>Alert",
                new GlowPhase(NamedTextColor.RED, 10L),
                new GlowPhase(NamedTextColor.WHITE, 10L)
        ));

        return map;
    }

    private static void addStatic(Map<String, GlowEffect> map, String id, String name, NamedTextColor color) {
        map.put(id, new GlowEffect(id, name, color));
    }
}
