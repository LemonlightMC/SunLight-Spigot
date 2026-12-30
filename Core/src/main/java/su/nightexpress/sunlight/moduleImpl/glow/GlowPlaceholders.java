package su.nightexpress.sunlight.moduleImpl.glow;

import net.kyori.adventure.text.format.NamedTextColor;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowEffect;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowHandler;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowPhase;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowState;

import java.util.Locale;

public final class GlowPlaceholders {

    private GlowPlaceholders() {
    }

    public static void register(GlowModule module, PlaceholderRegistry registry) {
        registry.register("glow_enabled",
                (player, payload) -> CoreLang.STATE_YES_NO.get(module.handler().isEnabled(player)));
        registry.register("glow_is_enabled", (player, payload) -> String.valueOf(module.handler().isEnabled(player)));
        registry.register("glow_active",
                (player, payload) -> CoreLang.STATE_YES_NO.get(module.handler().isEnabled(player)));

        registry.register("glow_has_selection",
                (player, payload) -> CoreLang.STATE_YES_NO.get(module.handler().hasSelection(player)));
        registry.register("glow_selected", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return effect == null ? "" : effect.id();
        });
        registry.register("glow_selected_id", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return effect == null ? "" : effect.id();
        });
        registry.register("glow_selected_name", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return effect == null ? "" : effect.name();
        });
        registry.register("glow_selected_type", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return effect == null ? "" : effect.type().name().toLowerCase(Locale.ROOT);
        });
        registry.register("glow_selected_material", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return effect == null || effect.material() == null ? "" : effect.material().name().toLowerCase(Locale.ROOT);
        });
        registry.register("glow_selected_phases", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return effect == null ? "0" : String.valueOf(effect.phaseCount());
        });
        registry.register("glow_selected_animated", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return effect == null ? CoreLang.STATE_YES_NO.get(false) : CoreLang.STATE_YES_NO.get(effect.isAnimated());
        });
        registry.register("glow_selected_is_animated", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return String.valueOf(effect != null && effect.isAnimated());
        });

        registry.register("glow_color", (player, payload) -> {
            String color = module.handler().getCurrentColorName(player);
            return color == null ? "" : color;
        });
        registry.register("glow_color_symbol", (player, payload) -> {
            String color = module.handler().getCurrentColorSymbol(player);
            return color == null ? "" : color;
        });
        registry.register("glow_phase_index", (player, payload) -> {
            GlowState state = module.handler().getState(player);
            return state == null ? "0" : String.valueOf(state.phaseIndex() + 1);
        });
        registry.register("glow_phase_ticks", (player, payload) -> {
            GlowState state = module.handler().getState(player);
            return state == null ? "0" : String.valueOf(state.ticksInPhase());
        });
        registry.register("glow_phase_duration", (player, payload) -> {
            GlowState state = module.handler().getState(player);
            if (state == null) {
                return "0";
            }
            GlowPhase phase = state.currentPhase();
            return phase == null ? "0" : String.valueOf(phase.durationTicks());
        });

        registry.register("glow_custom_count",
                (player, payload) -> String.valueOf(module.handler().getCustomEffects(player).size()));
        registry.register("glow_custom_limit", (player, payload) -> String.valueOf(GlowHandler.MAX_CUSTOM_EFFECTS));
        registry.register("glow_default_count",
                (player, payload) -> String.valueOf(module.settings().getDefaultEffects().size()));
        registry.register("glow_total_count", (player, payload) -> String.valueOf(
                module.settings().getDefaultEffects().size() + module.handler().getCustomEffects(player).size()));

        registry.register("glow_can_create_custom",
                (player, payload) -> CoreLang.STATE_YES_NO.get(module.handler().canCreateCustomEffect(player)));
        registry.register("glow_max_phases", (player, payload) -> String.valueOf(GlowHandler.MAX_PHASES));

        registry.register("glow_selected_name_or_id", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return effect == null ? "" : effect.name();
        });
        registry.register("glow_selected_is_custom", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            return CoreLang.STATE_YES_NO
                    .get(effect != null && module.handler().getCustomEffect(player, effect.id()) != null);
        });
        registry.register("glow_selected_source", (player, payload) -> {
            GlowEffect effect = module.handler().getSelectedEffect(player);
            if (effect == null)
                return "";
            return module.handler().getCustomEffect(player, effect.id()) != null ? "custom" : "default";
        });
        registry.register("glow_current_phase_color", (player, payload) -> {
            GlowState state = module.handler().getState(player);
            if (state == null || state.currentPhase() == null)
                return "";
            return state.currentPhase().color().toString().toLowerCase(Locale.ROOT);
        });
        registry.register("glow_current_phase_material", (player, payload) -> {
            GlowState state = module.handler().getState(player);
            if (state == null || state.currentPhase() == null)
                return "";
            return state.currentPhase().material().name().toLowerCase(Locale.ROOT);
        });
        registry.register("glow_state",
                (player, payload) -> module.handler().isEnabled(player) ? "enabled" : "disabled");

        // TAB-friendly: returns a MiniMessage color tag like "<red>" (empty when no
        // active glow).
        registry.register("glow_tab", (player, payload) -> {
            NamedTextColor color = module.handler().getCurrentColor(player);
            return color == null ? "" : "<" + color.toString().toLowerCase(Locale.ROOT) + ">";
        });
        registry.register("glow_tab_color", (player, payload) -> {
            NamedTextColor color = module.handler().getCurrentColor(player);
            return color == null ? "" : "<" + color.toString().toLowerCase(Locale.ROOT) + ">";
        });
        registry.register("glow_tab_prefix", (player, payload) -> {
            NamedTextColor color = module.handler().getCurrentColor(player);
            return color == null ? "" : "<" + color.toString().toLowerCase(Locale.ROOT) + ">";
        });
    }
}
