package su.nightexpress.sunlight.moduleImpl.voting.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.ui.dialog.wrap.DialogKey;
import su.nightexpress.nightcore.ui.inventory.action.ObjectActionContext;
import su.nightexpress.nightcore.ui.inventory.item.ItemState;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractObjectMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.Lists;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.moduleImpl.voting.VotingModule;
import su.nightexpress.sunlight.moduleImpl.voting.dialog.TemplateDialogKeys;
import su.nightexpress.sunlight.moduleImpl.voting.model.TemplateDraft;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class TemplateEditorMenu extends AbstractObjectMenu<TemplateDraft> {

    private static final int[] OPTION_SLOTS = {19, 20, 21, 22, 23, 24, 25};
    private static final int SLOT_ID = 10;
    private static final int SLOT_DISPLAY = 11;
    private static final int SLOT_DESCRIPTION = 12;
    private static final int SLOT_DURATION = 13;
    private static final int SLOT_SILENT = 14;
    private static final int SLOT_PLAYER_ALLOWED = 15;
    private static final int SLOT_ADD_OPTION = 16;
    private static final int SLOT_SAVE = 34;
    private static final int SLOT_DELETE = 28;
    private static final int SLOT_BACK = 40;

    private final VotingModule module;

    public TemplateEditorMenu(VotingModule module) {
        super(MenuType.GENERIC_9X5, "Template Editor", TemplateDraft.class);
        this.module = module;
    }

    public boolean open(Player player, TemplateDraft draft) {
        return this.show(player, draft);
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

        this.addDefaultButton("id", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.NAME_TAG)
                                .setDisplayName(GOLD.wrap("Template ID"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Current: ") + WHITE.wrap("id"),
                                        "",
                                        GOLD.wrap("→ Click to edit")))
                                .hideAllComponents())
                        .displayModifier((context, item) -> item.replace(builder -> builder
                                .with("id", () -> {
                                    String id = this.getObject(context).getId();
                                    return id.isBlank() ? "—" : id;
                                })))
                        .action(this.createObjectAction(ctx -> this.openDialog(ctx, TemplateDialogKeys.TEMPLATE_ID)))
                        .build())
                .slots(SLOT_ID)
                .build());

        this.addDefaultButton("display", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.WRITABLE_BOOK)
                                .setDisplayName(GOLD.wrap("Display Name"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Current: ") + WHITE.wrap("display"),
                                        "",
                                        GOLD.wrap("→ Click to edit")))
                                .hideAllComponents())
                        .displayModifier((context, item) -> item.replace(builder -> builder
                                .with("display", () -> {
                                    String d = this.getObject(context).getDisplay();
                                    return d.isBlank() ? "—" : d;
                                })))
                        .action(this.createObjectAction(ctx -> this.openDialog(ctx, TemplateDialogKeys.TEMPLATE_DISPLAY)))
                        .build())
                .slots(SLOT_DISPLAY)
                .build());

        this.addDefaultButton("description", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.PAPER)
                                .setDisplayName(GOLD.wrap("Description"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Current: ") + WHITE.wrap("description"),
                                        "",
                                        GOLD.wrap("→ Click to edit")))
                                .hideAllComponents())
                        .displayModifier((context, item) -> item.replace(builder -> builder
                                .with("description", () -> {
                                    String d = this.getObject(context).getDescription();
                                    return d.isBlank() ? "—" : d;
                                })))
                        .action(this.createObjectAction(ctx -> this.openDialog(ctx, TemplateDialogKeys.TEMPLATE_DESCRIPTION)))
                        .build())
                .slots(SLOT_DESCRIPTION)
                .build());

        this.addDefaultButton("duration", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.CLOCK)
                                .setDisplayName(GOLD.wrap("Duration"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Current: ") + WHITE.wrap("duration"),
                                        "",
                                        GOLD.wrap("→ Click to edit")))
                                .hideAllComponents())
                        .displayModifier((context, item) -> item.replace(builder -> builder
                                .with("duration", () -> this.getObject(context).getDurationSeconds() + "s")))
                        .action(this.createObjectAction(ctx -> this.openDialog(ctx, TemplateDialogKeys.TEMPLATE_DURATION)))
                        .build())
                .slots(SLOT_DURATION)
                .build());

        this.addDefaultButton("silent", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.GRAY_DYE)
                                .setDisplayName(GOLD.wrap("Silent"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Current: ") + WHITE.wrap("value"),
                                        "",
                                        GOLD.wrap("→ Click to toggle")))
                                .hideAllComponents())
                        .displayModifier((context, item) -> item.replace(builder -> builder
                                .with("value", () -> CoreLang.STATE_YES_NO.get(this.getObject(context).isSilent()))))
                        .action(this.createObjectAction(ctx -> {
                            TemplateDraft draft = ctx.getObject();
                            draft.setSilent(!draft.isSilent());
                            ctx.getViewer().refresh();
                        }))
                        .build())
                .slots(SLOT_SILENT)
                .build());

        this.addDefaultButton("player_allowed", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.PLAYER_HEAD)
                                .setDisplayName(GOLD.wrap("Player Allowed"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Current: ") + WHITE.wrap("value"),
                                        "",
                                        GOLD.wrap("→ Click to toggle")))
                                .hideAllComponents())
                        .displayModifier((context, item) -> item.replace(builder -> builder
                                .with("value", () -> CoreLang.STATE_YES_NO.get(this.getObject(context).isPlayerAllowed()))))
                        .action(this.createObjectAction(ctx -> {
                            TemplateDraft draft = ctx.getObject();
                            draft.setPlayerAllowed(!draft.isPlayerAllowed());
                            ctx.getViewer().refresh();
                        }))
                        .build())
                .slots(SLOT_PLAYER_ALLOWED)
                .build());

        this.addDefaultButton("add_option", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.EMERALD)
                                .setDisplayName(GREEN.wrap("Add Option"))
                                .setLore(Lists.newList(GOLD.wrap("→ Click to add")))
                                .hideAllComponents())
                        .action(this.createObjectAction(ctx -> {
                            ctx.getObject().setEditingOptionKey(null);
                            this.openDialog(ctx, TemplateDialogKeys.TEMPLATE_OPTION);
                        }))
                        .build())
                .slots(SLOT_ADD_OPTION)
                .build());

        this.addDefaultButton("save", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.LIME_DYE)
                                .setDisplayName(GREEN.wrap("Save Template"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Save changes to config."),
                                        "",
                                        GOLD.wrap("→ Click to save")))
                                .hideAllComponents())
                        .action(this.createObjectAction(ctx -> this.module.saveTemplateDraft(ctx.getPlayer(), ctx.getObject())))
                        .build())
                .slots(SLOT_SAVE)
                .build());

        this.addDefaultButton("delete", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.RED_DYE)
                                .setDisplayName(RED.wrap("Delete Template"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Delete this template from config."),
                                        "",
                                        RED.wrap("→ Click to delete")))
                                .hideAllComponents())
                        .action(this.createObjectAction(ctx -> this.module.deleteTemplateDraft(ctx.getPlayer(), ctx.getObject())))
                        .build())
                .slots(SLOT_DELETE)
                .build());

        this.addDefaultButton("back", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.ARROW)
                                .setDisplayName(GRAY.wrap("Back"))
                                .hideAllComponents())
                        .action(this.createObjectAction(ctx -> {
                            this.module.clearTemplateDraft(ctx.getPlayer());
                            this.module.openTemplatesMenu(ctx.getPlayer());
                        }))
                        .build())
                .slots(SLOT_BACK)
                .build());
    }

    private void openDialog(final ObjectActionContext<TemplateDraft> context, final DialogKey<TemplateDraft> key) {
        this.plugin.showDialog(context.getPlayer(), key, context.getObject(), () -> context.getViewer().refresh());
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
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> items) {
        TemplateDraft draft = this.getObject(context);
        int index = 0;
        for (TemplateDraft.OptionDraft option : draft.getOptionList()) {
            if (index >= OPTION_SLOTS.length) break;
            String key = option.getKey();
            items.add(MenuItem.button()
                    .defaultState(ItemState.builder()
                            .icon(NightItem.fromType(Material.PAPER)
                                    .setDisplayName(WHITE.wrap(option.getDisplay().isBlank() ? key : option.getDisplay()))
                                    .setLore(Lists.newList(
                                            DARK_GRAY.wrap("Key: " + GRAY.wrap(key)),
                                            DARK_GRAY.wrap("Icon: " + GRAY.wrap(option.getIcon())),
                                            "",
                                            GOLD.wrap("→ Left-click to edit"),
                                            RED.wrap("→ Right-click to remove")))
                                    .hideAllComponents())
                            .action(ctx -> {
                                if (ctx.getEvent().isRightClick()) {
                                    if (draft.getOptionList().size() <= 2) {
                                        ctx.getPlayer().sendMessage(RED.wrap("A template needs at least two options."));
                                    } else {
                                        draft.removeOption(key);
                                    }
                                    ctx.getViewer().refresh();
                                    return;
                                }
                                draft.setEditingOptionKey(key);
                                this.plugin.showDialog(ctx.getPlayer(), TemplateDialogKeys.TEMPLATE_OPTION, draft, () -> ctx.getViewer().refresh());
                            })
                            .build())
                    .slots(OPTION_SLOTS[index++])
                    .build());
        }

        if (!draft.isValid()) {
            items.add(MenuItem.button()
                    .defaultState(ItemState.builder()
                            .icon(NightItem.fromType(Material.BARRIER)
                                    .setDisplayName(RED.wrap("Not ready"))
                                    .setLore(Lists.newList(GRAY.wrap(draft.validationError())))
                                    .hideAllComponents())
                            .build())
                    .slots(31)
                    .build());
        }
    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {
    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {
    }
}
