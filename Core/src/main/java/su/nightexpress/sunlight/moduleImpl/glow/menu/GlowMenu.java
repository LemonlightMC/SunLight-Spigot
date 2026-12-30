package su.nightexpress.sunlight.moduleImpl.glow.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.MenuViewer;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.glow.GlowModule;
import su.nightexpress.sunlight.moduleImpl.glow.config.GlowLang;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowEffect;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowPhase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class GlowMenu extends AbstractMenu {

    private static final int PAGE_SIZE = 27;
    private static final int FIRST_SLOT = 9;

    private static final int SLOT_DISABLE = 36;
    private static final int SLOT_INFO = 38;
    private static final int SLOT_TOGGLE = 40;
    private static final int SLOT_CLOSE = 44;

    private final SunLightPlugin plugin;
    private final GlowModule module;

    public GlowMenu(SunLightPlugin plugin, GlowModule module) {
        super(MenuType.GENERIC_9X5, GlowLang.MENU_TITLE.text());
        this.plugin = plugin;
        this.module = module;
        this.load(plugin);
    }

    public boolean open(Player player) {
        return this.show(this.plugin, player);
    }

    @Override
    public void registerActions() {
    }

    @Override
    public void registerConditions() {
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(0, 9).toArray());
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(36, 45).toArray());
        this.addNextPageButton(41);
        this.addPreviousPageButton(39);
    }

    @Override
    protected void onLoad(FileConfig config) {
    }

    @Override
    protected void onClick(ViewerContext context, InventoryClickEvent event) {
    }

    @Override
    protected void onDrag(ViewerContext context, InventoryDragEvent event) {
    }

    @Override
    protected void onClose(ViewerContext context, InventoryCloseEvent event) {
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        final Player player = context.getPlayer();
        final MenuViewer viewer = context.getViewer();

        final GlowEffect selectedEffect = this.module.handler().getSelectedEffect(player);
        final String selectedId = selectedEffect == null ? null : selectedEffect.id();
        final boolean enabled = this.module.handler().isEnabled(player);

        final List<GlowEffect> effects = new ArrayList<>();
        this.module.settings().getDefaultEffects().values().stream()
                .sorted(Comparator.comparing(GlowEffect::id))
                .forEach(effects::add);
        this.module.handler().getCustomEffects(player).values().stream()
                .sorted(Comparator.comparing(GlowEffect::id))
                .forEach(effects::add);

        viewer.setTotalPages(Math.max(1, (effects.size() + PAGE_SIZE - 1) / PAGE_SIZE));

        final int fromIndex = (viewer.getCurrentPage() - 1) * PAGE_SIZE;
        if (fromIndex < effects.size()) {
            final int toIndex = Math.min(effects.size(), fromIndex + PAGE_SIZE);
            for (int index = fromIndex; index < toIndex; index++) {
                final GlowEffect effect = effects.get(index);
                final boolean isCustom = this.module.handler().getCustomEffect(player, effect.id()) != null;
                final boolean isSelected = selectedId != null && selectedId.equals(effect.id()) && (isCustom || this.module.handler().getCustomEffect(player, selectedId) == null);
                final boolean hasAccess = this.hasEffectAccess(player, effect.id());

                final NightItem icon = NightItem.fromType(effect.material() == null ? Material.NAME_TAG : effect.material())
                        .setDisplayName(effect.name())
                        .setLore(this.buildLore(player, effect, hasAccess, isSelected, isCustom));

                list.add(MenuItem.button()
                        .defaultState(icon, actionContext -> this.onEffectClick(actionContext.getPlayer(), effect, hasAccess, isCustom, actionContext.getEvent().isRightClick()))
                        .slots(FIRST_SLOT + index - fromIndex)
                        .build());
            }
        }

        final boolean hasSelection = selectedEffect != null;
        final NightItem disableIcon = NightItem.fromType(Material.MILK_BUCKET)
                .setDisplayName(GRAY.wrap("Disable glow"))
                .setLore(hasSelection
                        ? List.of(GRAY.wrap("Currently: ") + WHITE.wrap(selectedEffect.name()), "", GOLD.wrap("→ " + UNDERLINED.wrap("Click to remove your glow.")))
                        : List.of(GRAY.wrap("You have no glow selected.")));
        list.add(MenuItem.button()
                .defaultState(disableIcon, actionContext -> {
                    final Player clicker = actionContext.getPlayer();
                    this.module.handler().clearSelection(clicker);
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_CLEAR_DONE, clicker);
                    this.show(this.plugin, clicker);
                })
                .slots(SLOT_DISABLE)
                .build());

        final NightItem infoIcon = NightItem.fromType(Material.BOOK)
                .setDisplayName(GRAY.wrap("Custom effects"))
                .setLore(List.of(
                        GRAY.wrap("Create: ") + WHITE.wrap("/glow create <id> <color@ticks,...>"),
                        GRAY.wrap("Rename: ") + WHITE.wrap("/glow rename <id> <name>"),
                        GRAY.wrap("Delete: ") + WHITE.wrap("/glow delete <id>"),
                        GRAY.wrap("Export: ") + WHITE.wrap("/glow export <id>"),
                        GRAY.wrap("Import: ") + WHITE.wrap("/glow import <data>"),
                        "",
                        GRAY.wrap("Right-click a custom effect to delete it.")
                ));
        list.add(MenuItem.button().defaultState(infoIcon, ctx -> {
        }).slots(SLOT_INFO).build());

        final NightItem toggleIcon = NightItem.fromType(enabled ? Material.GLOWSTONE_DUST : Material.GUNPOWDER)
                .setDisplayName(GRAY.wrap("Glow: ") + (enabled ? GREEN.wrap("ON") : RED.wrap("OFF")))
                .setLore(hasSelection
                        ? List.of(GRAY.wrap("Click to turn your glow " + (enabled ? "off." : "on.")))
                        : List.of(SOFT_RED.wrap("Select a color first.")));
        list.add(MenuItem.button()
                .defaultState(toggleIcon, actionContext -> {
                    final Player clicker = actionContext.getPlayer();
                    final boolean next = !this.module.handler().isEnabled(clicker);
                    if (next && this.module.handler().getSelectedEffect(clicker) == null) {
                        this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_NO_SELECTION, clicker);
                        return;
                    }
                    this.module.handler().setEnabled(clicker, next);
                    this.module.sendPrefixed(next ? GlowLang.COMMAND_GLOW_ON_DONE : GlowLang.COMMAND_GLOW_OFF_DONE, clicker);
                    this.show(this.plugin, clicker);
                })
                .slots(SLOT_TOGGLE)
                .build());

        final NightItem closeIcon = NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close"));
        list.add(MenuItem.button()
                .defaultState(closeIcon, actionContext -> actionContext.getViewer().closeMenu())
                .slots(SLOT_CLOSE)
                .build());
    }

    private boolean hasEffectAccess(Player player, String effectId) {
        if (player.hasPermission("sunlight.glow.bypass.color")) {
            return true;
        }
        return player.hasPermission("sunlight.glow.color.*")
                || player.hasPermission("sunlight.glow.color." + effectId)
                || player.hasPermission("sunlight.glow.effect.*")
                || player.hasPermission("sunlight.glow.effect." + effectId);
    }

    private void onEffectClick(Player player, GlowEffect effect, boolean hasAccess, boolean custom, boolean rightClick) {
        if (custom && rightClick) {
            if (!player.hasPermission("sunlight.glow.command.glow.delete")) {
                this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_NO_ACCESS, player,
                        replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, effect::name));
                return;
            }
            this.module.handler().deleteCustomEffect(player, effect.id());
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_DELETED, player,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, effect::name));
            this.show(this.plugin, player);
            return;
        }

        if (!hasAccess) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_NO_ACCESS, player,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, effect::name));
            return;
        }

        this.module.handler().selectEffect(player, effect, true);
        this.module.sendPrefixed(GlowLang.COMMAND_GLOW_MENU_SELECTED, player,
                replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, effect::name));
        this.show(this.plugin, player);
    }

    private List<String> buildLore(Player player, GlowEffect effect, boolean hasAccess, boolean isSelected, boolean isCustom) {
        final List<String> lore = new ArrayList<>();
        lore.add(GRAY.wrap("Type: ") + WHITE.wrap(effect.type().name()));
        lore.add(GRAY.wrap("Id: ") + WHITE.wrap(effect.id()));
        if (isCustom) {
            lore.add(GRAY.wrap("Source: ") + WHITE.wrap("Custom"));
        }

        if (effect.isAnimated()) {
            lore.add(GRAY.wrap("Phases: ") + WHITE.wrap(String.valueOf(effect.phaseCount())));
            for (int index = 0; index < effect.phaseCount(); index++) {
                final GlowPhase phase = effect.getPhase(index);
                lore.add(DARK_GRAY.wrap(" - ") + WHITE.wrap(phase.color().toString().toLowerCase() + " (" + phase.durationTicks() + "t)"));
            }
        } else {
            final String colorName = effect.baseColor().toString().toLowerCase();
            lore.add(GRAY.wrap("Color: ") + WHITE.wrap(colorName));
        }

        lore.add("");
        if (isSelected) {
            lore.add(GREEN.wrap("Currently selected."));
        } else if (!hasAccess) {
            lore.add(SOFT_RED.wrap("Locked."));
        } else {
            lore.add(GOLD.wrap("→ " + UNDERLINED.wrap("Click to select.")));
        }

        if (isCustom) {
            lore.add(SOFT_RED.wrap("Right-click to delete."));
        }
        return lore;
    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {
    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {
    }
}
