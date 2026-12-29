package su.nightexpress.sunlight.moduleImpl.voting.menu;

import java.util.ArrayList;
import java.util.Comparator;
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
import su.nightexpress.nightcore.ui.inventory.item.ItemState;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.Lists;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.moduleImpl.voting.VotingModule;
import su.nightexpress.sunlight.moduleImpl.voting.dialog.TemplateDialogKeys;
import su.nightexpress.sunlight.moduleImpl.voting.model.TemplateDraft;
import su.nightexpress.sunlight.moduleImpl.voting.model.VoteTemplate;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class TemplatesMenu extends AbstractMenu {

    private static final int FIRST_SLOT = 9;
    private static final int LAST_SLOT = 36;
    private static final int SLOT_CREATE = 40;

    private final VotingModule module;

    public TemplatesMenu(VotingModule module) {
        super(MenuType.GENERIC_9X5, "Vote Templates");
        this.module = module;
        this.load(module.plugin());
    }

    public boolean open(Player player) {
        return this.show(player);
    }

    @Override
    public void registerActions() {
    }

    @Override
    public void registerConditions() {
    }

    @Override
    public void defineDefaultLayout() {
        this.addNextPageButton(41);
        this.addPreviousPageButton(39);

        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(0, 9).toArray());
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(36, 45).toArray());

        this.addDefaultButton("create", MenuItem.button()
                .defaultState(ItemState.builder()
                        .icon(NightItem.fromType(Material.EMERALD)
                                .setDisplayName(GREEN.wrap("Create Template"))
                                .setLore(Lists.newList(
                                        GRAY.wrap("Create a new vote template preset."),
                                        "",
                                        GOLD.wrap("→ Click to create")))
                                .hideAllComponents())
                        .action(ctx -> {
                            TemplateDraft draft = TemplateDraft.createNew("");
                            this.module.setTemplateDraft(ctx.getPlayer(), draft);
                            this.plugin.showDialog(ctx.getPlayer(), TemplateDialogKeys.TEMPLATE_CREATE, draft, () -> {
                                if (draft.getId().isBlank()) {
                                    this.module.clearTemplateDraft(ctx.getPlayer());
                                    this.open(ctx.getPlayer());
                                    return;
                                }
                                this.module.openTemplateEditor(ctx.getPlayer(), draft);
                            });
                        })
                        .build())
                .slots(SLOT_CREATE)
                .build());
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
        List<VoteTemplate> templates = new ArrayList<>(this.module.getTemplates().values());
        templates.sort(Comparator.comparing(VoteTemplate::getId));

        var viewer = context.getViewer();
        int perPage = LAST_SLOT - FIRST_SLOT;
        viewer.setTotalPages(Math.max(1, (int) Math.ceil((double) templates.size() / perPage)));
        viewer.setCurrentPage(Math.min(viewer.getCurrentPage(), viewer.getTotalPages()));

        int skip = (viewer.getCurrentPage() - 1) * perPage;
        int slot = FIRST_SLOT;

        for (VoteTemplate template : templates.stream().skip(skip).limit(perPage).toList()) {
            List<String> lore = Lists.newList(
                    DARK_GRAY.wrap("ID: " + GRAY.wrap(template.getId())),
                    DARK_GRAY.wrap("Duration: " + GRAY.wrap(template.getDurationSeconds() + "s")),
                    DARK_GRAY.wrap("Silent: " + GRAY.wrap(String.valueOf(template.isSilent()))),
                    DARK_GRAY.wrap("Player Allowed: " + GRAY.wrap(String.valueOf(template.isPlayerAllowed()))),
                    DARK_GRAY.wrap("Options: " + GRAY.wrap(String.valueOf(template.getOptions().size()))),
                    "",
                    GOLD.wrap("→ Left-click to edit"));
            if (template.getDescription() != null && !template.getDescription().isBlank()) {
                lore.add(3, DARK_GRAY.wrap("Description: " + GRAY.wrap(template.getDescription())));
            }

            items.add(MenuItem.button()
                    .defaultState(ItemState.builder()
                            .icon(NightItem.fromType(Material.BOOK)
                                    .setDisplayName(WHITE.wrap(template.getDisplay()))
                                    .setLore(lore)
                                    .hideAllComponents())
                            .action(ctx -> this.module.openTemplateEditor(ctx.getPlayer(), template))
                            .build())
                    .slots(slot++)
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
