package su.nightexpress.sunlight.moduleImpl.glow.impl;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.moduleImpl.glow.GlowModule;
import su.nightexpress.sunlight.moduleImpl.glow.data.GlowDataManager;
import su.nightexpress.sunlight.moduleImpl.glow.event.PlayerGlowChangeEvent;
import su.nightexpress.sunlight.user.property.UserProperty;
import su.nightexpress.sunlight.utils.LegacyText;
import su.nightexpress.sunlight.utils.Utils;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class GlowHandler {

    public static final int MAX_PHASES = 16;
    public static final int MAX_CUSTOM_EFFECTS = 20;
    public static final int MAX_NAME_LENGTH = 24;
    public static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9_\\- ]+");

    public static final UserProperty<Boolean> PROPERTY_GLOW_ENABLED = UserProperty.create(
            "glow_enabled",
            Boolean.class,
            false,
            true);

    public static final UserProperty<String> PROPERTY_GLOW_SELECTED = UserProperty.create(
            "glow_selected",
            String.class,
            "",
            true);

    private final GlowModule module;
    private final GlowDataManager dataManager;

    private final Map<UUID, GlowState> states = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, GlowEffect>> customEffects = new ConcurrentHashMap<>();

    public GlowHandler(GlowModule module, GlowDataManager dataManager) {
        this.module = module;
        this.dataManager = dataManager;
    }

    public void shutdown() {
        for (UUID uuid : new ArrayList<>(this.states.keySet())) {
            Player player = Utils.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.setGlowing(false);
            }
        }
        this.states.clear();
        this.customEffects.clear();
    }

    public void tick() {
        final long interval = this.module.settings().getUpdateInterval();
        for (Map.Entry<UUID, GlowState> entry : this.states.entrySet()) {
            final GlowState state = entry.getValue();
            if (state == null || !state.isEnabled()) {
                continue;
            }

            final Player player = Utils.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                continue;
            }

            final boolean changed = state.tick(interval);
            if (changed) {
                this.applyVisual(player, state);
            }
        }
    }

    public void handleQuit(Player player) {
        this.states.remove(player.getUniqueId());
        this.customEffects.remove(player.getUniqueId());
    }

    public void applyGlow(Player player) {
        this.module.userManager().getOrFetch(player).thenAccept(user -> {
            final boolean enabled = Boolean.TRUE.equals(user.getPropertyOrDefault(PROPERTY_GLOW_ENABLED));
            final String selectedId = Utils.lowercase(user.getPropertyOrDefault(PROPERTY_GLOW_SELECTED));

            this.dataManager.loadEffects(player.getUniqueId()).thenAccept(list -> {
                final Map<String, GlowEffect> effects = new HashMap<>();
                for (GlowEffect effect : list) {
                    if (effect != null && effect.id() != null) {
                        effects.put(effect.id(), effect);
                    }
                }
                this.customEffects.put(player.getUniqueId(), effects);

                GlowEffect selected = this.resolveEffect(player.getUniqueId(), selectedId);
                this.module.plugin().runTask(() -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (selected == null || !enabled) {
                        if (selected != null) {
                            this.states.put(player.getUniqueId(), new GlowState(selected, false));
                        } else {
                            this.states.remove(player.getUniqueId());
                        }
                        player.setGlowing(false);
                        return;
                    }

                    GlowState state = new GlowState(selected, true);
                    this.states.put(player.getUniqueId(), state);
                    this.applyVisual(player, state);
                });
            }).exceptionally(throwable -> {
                this.module.warn("Failed to load glow effects for " + player.getName() + ": " + throwable.getMessage());
                throwable.printStackTrace();
                return null;
            });
        }).exceptionally(throwable -> {
            this.module.warn("Failed to load glow user data for " + player.getName() + ": " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }

    private void applyVisual(Player player, GlowState state) {
        player.setGlowing(state.isEnabled());
    }

    public GlowState getState(Player player) {
        return this.states.get(player.getUniqueId());
    }

    public boolean isEnabled(Player player) {
        GlowState state = this.states.get(player.getUniqueId());
        return state != null && state.isEnabled();
    }

    public boolean hasSelection(Player player) {
        return this.getSelectedEffect(player) != null;
    }

    public GlowEffect getSelectedEffect(Player player) {
        GlowState state = this.states.get(player.getUniqueId());
        return state == null ? null : state.effect();
    }

    public String getSelectedEffectId(Player player) {
        GlowEffect effect = this.getSelectedEffect(player);
        return effect == null ? null : effect.id();
    }

    public NamedTextColor getCurrentColor(Player player) {
        GlowState state = this.states.get(player.getUniqueId());
        if (state == null || !state.isEnabled()) {
            return null;
        }
        return state.currentColor();
    }

    public String getCurrentColorName(Player player) {
        NamedTextColor color = this.getCurrentColor(player);
        return color == null ? null : color.toString().toLowerCase(Locale.ROOT);
    }

    public String getCurrentColorSymbol(Player player) {
        NamedTextColor color = this.getCurrentColor(player);
        return color == null ? null : LegacyText.toLegacy(color);
    }

    public boolean isUsingEffect(Player player, String effectId) {
        final String selected = this.getSelectedEffectId(player);
        return selected != null && selected.equals(Utils.lowercase(effectId));
    }

    public Map<String, GlowEffect> getDefaultEffects() {
        return this.module.settings().getDefaultEffects();
    }

    public GlowEffect getDefaultEffect(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return this.module.settings().getDefaultEffects().get(Utils.lowercase(id));
    }

    public Map<String, GlowEffect> getCustomEffects(Player player) {
        return this.customEffects.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
    }

    public GlowEffect getCustomEffect(Player player, String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return this.getCustomEffects(player).get(Utils.lowercase(id));
    }

    public GlowEffect getEffect(Player player, String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        final String key = Utils.lowercase(id);
        GlowEffect custom = this.getCustomEffects(player).get(key);
        if (custom != null) {
            return custom;
        }
        return this.getDefaultEffect(key);
    }

    public GlowEffect resolveEffect(UUID playerId, String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        final String key = Utils.lowercase(id);
        Map<String, GlowEffect> custom = this.customEffects.get(playerId);
        if (custom != null) {
            GlowEffect effect = custom.get(key);
            if (effect != null) {
                return effect;
            }
        }
        return this.getDefaultEffect(key);
    }

    public boolean canCreateCustomEffect(Player player) {
        return this.getCustomEffects(player).size() < MAX_CUSTOM_EFFECTS;
    }

    public boolean isValidName(String name) {
        return name != null && !name.isBlank() && name.length() <= MAX_NAME_LENGTH
                && NAME_PATTERN.matcher(name).matches();
    }

    public boolean isValidEffectId(String id) {
        if (id == null || id.isBlank() || id.length() > MAX_NAME_LENGTH) {
            return false;
        }
        return id.matches("[a-z0-9_\\-]+");
    }

    public void selectEffect(Player player, GlowEffect effect) {
        this.selectEffect(player, effect, true);
    }

    public void selectEffect(Player player, GlowEffect effect, boolean enable) {
        final PlayerGlowChangeEvent event = new PlayerGlowChangeEvent(player, effect);
        this.module.plugin().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        final GlowEffect selected = event.getEffect() == null ? effect : event.getEffect();
        final GlowState state = this.states.compute(player.getUniqueId(), (uuid, existing) -> {
            if (existing == null) {
                return new GlowState(selected, enable);
            }
            existing.setEffect(selected);
            if (enable) {
                existing.setEnabled(true);
            }
            return existing;
        });

        this.applyVisual(player, state);
        this.saveSelection(player, selected.id());
        if (enable) {
            this.saveEnabled(player, true);
        }
    }

    public void clearSelection(Player player) {
        final PlayerGlowChangeEvent event = new PlayerGlowChangeEvent(player, null);
        this.module.plugin().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        this.states.remove(player.getUniqueId());
        player.setGlowing(false);
        this.saveSelection(player, "");
        this.saveEnabled(player, false);
    }

    public boolean setEnabled(Player player, boolean enabled) {
        GlowState state = this.states.get(player.getUniqueId());
        if (state == null || state.effect() == null) {
            if (enabled) {
                return false;
            }
            player.setGlowing(false);
            this.saveEnabled(player, false);
            return true;
        }

        if (state.isEnabled() == enabled) {
            this.applyVisual(player, state);
            return true;
        }

        state.setEnabled(enabled);
        if (enabled) {
            state.resetAnimation();
        }
        this.applyVisual(player, state);
        this.saveEnabled(player, enabled);
        return true;
    }

    public void saveCustomEffect(Player player, GlowEffect effect) {
        this.getCustomEffects(player).put(effect.id(), effect);
        this.dataManager.saveEffect(player.getUniqueId(), effect).exceptionally(throwable -> {
            this.module.warn("Failed to save glow effect '" + effect.id() + "' for " + player.getName() + ": "
                    + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });

        GlowState state = this.states.get(player.getUniqueId());
        if (state != null && state.effect() != null && state.effect().id().equalsIgnoreCase(effect.id())) {
            state.setEffect(effect);
            if (state.isEnabled()) {
                this.applyVisual(player, state);
            }
        }
    }

    public void deleteCustomEffect(Player player, String effectId) {
        final String key = Utils.lowercase(effectId);
        this.getCustomEffects(player).remove(key);
        this.dataManager.deleteEffect(player.getUniqueId(), key).exceptionally(throwable -> {
            this.module.warn("Failed to delete glow effect '" + key + "' for " + player.getName() + ": "
                    + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });

        if (this.isUsingEffect(player, key)) {
            this.clearSelection(player);
        }
    }

    private void saveSelection(Player player, String effectId) {
        this.module.userManager().getOrFetch(player).thenAccept(user -> {
            user.setProperty(PROPERTY_GLOW_SELECTED, effectId == null ? "" : effectId);
        }).exceptionally(throwable -> {
            this.module.warn("Failed to save glow selection for " + player.getName() + ": " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }

    private void saveEnabled(Player player, boolean enabled) {
        this.module.userManager().getOrFetch(player).thenAccept(user -> {
            user.setProperty(PROPERTY_GLOW_ENABLED, enabled);
        }).exceptionally(throwable -> {
            this.module
                    .warn("Failed to save glow enabled state for " + player.getName() + ": " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }
}
