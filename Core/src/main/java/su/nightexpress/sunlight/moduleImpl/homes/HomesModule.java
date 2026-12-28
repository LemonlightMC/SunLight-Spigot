package su.nightexpress.sunlight.moduleImpl.homes;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Bed;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.Colorable;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.user.UserInfo;
import su.nightexpress.nightcore.util.LowerCase;
import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.nightcore.util.Players;
import su.nightexpress.nightcore.util.StringUtil;
import su.nightexpress.nightcore.util.geodata.pos.ExactPos;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.config.Lang;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.module.ModuleDefinition;
import su.nightexpress.sunlight.moduleImpl.homes.command.HomeAdminCommandProvider;
import su.nightexpress.sunlight.moduleImpl.homes.command.HomeCommonCommandProvider;
import su.nightexpress.sunlight.moduleImpl.homes.config.HomesLang;
import su.nightexpress.sunlight.moduleImpl.homes.config.HomesPerms;
import su.nightexpress.sunlight.moduleImpl.homes.config.HomesSettings;
import su.nightexpress.sunlight.moduleImpl.homes.data.HomeDataManager;
import su.nightexpress.sunlight.moduleImpl.homes.dialog.HomeDialogKeys;
import su.nightexpress.sunlight.moduleImpl.homes.dialog.impl.HomeDeleteDialog;
import su.nightexpress.sunlight.moduleImpl.homes.dialog.impl.HomeInvitePlayerDialog;
import su.nightexpress.sunlight.moduleImpl.homes.dialog.impl.HomeNameDialog;
import su.nightexpress.sunlight.moduleImpl.homes.event.PlayerHomeCreateEvent;
import su.nightexpress.sunlight.moduleImpl.homes.event.PlayerHomeRemoveEvent;
import su.nightexpress.sunlight.moduleImpl.homes.event.PlayerHomeTeleportEvent;
import su.nightexpress.sunlight.moduleImpl.homes.impl.Home;
import su.nightexpress.sunlight.moduleImpl.homes.listener.HomeListener;
import su.nightexpress.sunlight.moduleImpl.homes.menu.HomeSettingsMenu;
import su.nightexpress.sunlight.moduleImpl.homes.menu.HomesMenu;
import su.nightexpress.sunlight.moduleImpl.homes.menu.IconSelectionMenu;
import su.nightexpress.sunlight.moduleImpl.homes.menu.InvitedPlayersMenu;
import su.nightexpress.sunlight.moduleImpl.homes.repository.GlobalHomeRepository;
import su.nightexpress.sunlight.moduleImpl.homes.repository.UserHomeRepository;
import su.nightexpress.sunlight.teleport.TeleportContext;
import su.nightexpress.sunlight.teleport.TeleportFlag;
import su.nightexpress.sunlight.teleport.TeleportManager;
import su.nightexpress.sunlight.teleport.TeleportType;
import su.nightexpress.sunlight.utils.EconomyUtils;
import su.nightexpress.sunlight.utils.Utils;

public class HomesModule extends Module implements su.nightexpress.sunlight.api.provider.HomesProvider {

    @Override
    public Set<String> getHomeIds(UUID playerId) {
        try {
            return this.getHomes(playerId).stream().map(home -> home.getId().toLowerCase(java.util.Locale.ROOT))
                    .collect(Collectors.toSet());
        } catch (Exception exception) {
            return Set.of();
        }
    }

    private final TeleportManager teleportManager;
    private final HomeDataManager dataManager;
    private final GlobalHomeRepository repository;
    private final HomesSettings settings;

    private HomesMenu homesMenu;
    private HomeSettingsMenu homeMenu;
    private IconSelectionMenu iconSelectionMenu;
    private InvitedPlayersMenu invitedPlayersMenu;

    private boolean loaded;

    public HomesModule(ModuleDefinition<HomesModule> definition, SunLightPlugin plugin) {
        super(definition, plugin);
        this.teleportManager = plugin.teleportManager();
        this.dataManager = new HomeDataManager(this, this.dataHandler);
        this.repository = new GlobalHomeRepository();
        this.settings = new HomesSettings();
    }

    @Override
    protected void loadModule(FileConfig config) {
        this.settings.load(config);
        this.plugin.injectLang(HomesLang.class);
        this.dataManager.init();

        this.loadUI();
        this.loadHomes();

        this.addListener(new HomeListener(this.plugin, this));

        this.addAsyncTask(this::saveHomes, this.settings.getDataSaveInterval());

        this.commandRegistry.addProvider(new HomeCommonCommandProvider(this));
        this.commandRegistry.addProvider(new HomeAdminCommandProvider(this));
    }

    @Override
    protected void unloadModule() {
        this.loaded = false;

        this.saveHomes().join();
        this.homesMenu = null;

        this.repository.clear();
    }

    @Override
    public void registerPlaceholders(PlaceholderRegistry registry) {
        registry.register("homes_limit", (player, payload) -> {
            int limit = this.getMaxHomesValue(player);
            return limit >= 0 ? NumberUtil.format(limit) : CoreLang.OTHER_INFINITY.text();
        });

        registry.register("homes_amount", (player, payload) -> {
            return NumberUtil.format(this.countHomes(player));
        });

        registry.register("homes_favorite_home", (player, payload) -> {
            return this.favoriteHome(player).map(Home::getName).orElse(CoreLang.OTHER_NONE.text());
        });
    }

    private void loadUI() {
        this.homesMenu = new HomesMenu(this.plugin, this);
        this.homeMenu = new HomeSettingsMenu(this.plugin, this);
        this.iconSelectionMenu = new IconSelectionMenu(this.plugin, this);
        this.invitedPlayersMenu = new InvitedPlayersMenu(this.plugin, this);

        this.dialogRegistry.register(HomeDialogKeys.HOME_NAME, new HomeNameDialog());
        this.dialogRegistry.register(HomeDialogKeys.HOME_INVITE_PLAYER_NAME,
                new HomeInvitePlayerDialog(this.plugin, this, this.userManager));
        this.dialogRegistry.register(HomeDialogKeys.HOME_DELETION, () -> new HomeDeleteDialog(this));
    }

    private void loadHomes() {
        this.dataManager.getHomes().thenAccept(homes -> {
            homes.forEach(home -> {
                this.repository.add(home);
                home.activate();
            });
            this.loaded = true;
            this.info("Loaded and cached all player homes.");
        }).exceptionally(exception -> {
            this.error("Failed to load homes: " + exception.getMessage());
            exception.printStackTrace();
            return null;
        });
    }

    public CompletableFuture<Void> saveHomes() {
        Set<Home> homes = this.repository.getAll(Home::isDirty);
        if (homes.isEmpty())
            return CompletableFuture.completedFuture(null);

        return this.dataManager.saveHomes(homes)
                .thenRun(() -> homes.forEach(Home::markClean))
                .exceptionally(exception -> {
                    this.error("Failed to save homes: " + exception.getMessage());
                    exception.printStackTrace();
                    return null;
                });
    }

    public void deleteHome(Home home) {
        this.repository.remove(home);
        this.plugin.runTaskAsync(() -> this.dataManager.deleteHome(home));
    }

    public HomesSettings getSettings() {
        return this.settings;
    }

    public GlobalHomeRepository getRepository() {
        return this.repository;
    }

    public UserHomeRepository getUserRepository(UUID playerId) {
        return this.repository.getUserRepository(playerId);
    }

    public Set<Home> getHomes(Player player) {
        return this.getHomes(player.getUniqueId());
    }

    public Set<Home> getHomes(UUID playerId) {
        return this.repository.getUserRepository(playerId).getAll();
    }

    public Home getHome(Player player, String homeId) {
        return this.getHome(player.getUniqueId(), homeId);
    }

    public Home getHome(UUID playerId, String homeId) {
        return this.getUserRepository(playerId).getById(homeId);
    }

    public Home getFavoriteHome(Player player) {
        return this.getHomes(player).stream().filter(Home::isFavorite).findFirst().orElse(null);
    }

    public Optional<Home> favoriteHome(Player player) {
        return Optional.ofNullable(this.getFavoriteHome(player));
    }

    public boolean hasHome(Player player) {
        return this.countHomes(player) > 0;
    }

    public int countHomes(Player player) {
        return this.getHomes(player).size();
    }

    public int getMaxHomesValue(Player player) {
        return this.settings.getHomesByRankAmount().getGreatestOrNegative(player).intValue();
    }

    private boolean checkDataLoaded(CommandSender sender) {
        if (!this.loaded) {
            this.sendPrefixed(HomesLang.DATA_NOT_LOADED, sender);
            return false;
        }

        return true;
    }

    public void openHomes(Player player) {
        this.openHomes(player, player.getUniqueId());
    }

    public boolean openHomes(Player player, UUID target) {
        return this.homesMenu.show(player, target);
    }

    public boolean openHomeSettings(Player player, Home home) {
        return this.homeMenu.show(player, home);
    }

    public boolean openIconSelection(Player player, Home home) {
        return this.iconSelectionMenu.show(player, home);
    }

    public boolean openInvitedPlayersMenu(Player player, Home home) {
        return this.invitedPlayersMenu.show(player, home);
    }

    public boolean canCreateMoreHomes(Player player) {
        int max = this.getMaxHomesValue(player);
        if (max < 0)
            return true;

        return this.countHomes(player) < max;
    }

    public void handleRespawn(PlayerRespawnEvent event) {
        this.favoriteHome(event.getPlayer()).filter(Home::isActive).ifPresent(home -> event.setRespawnLocation(home
                .toLocation()));
    }

    public void handleBedInteract(PlayerInteractEvent event) {
        if (!this.settings.isBedModeEnabled())
            return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK)
            return;
        if (event.useInteractedBlock() == Event.Result.DENY)
            return;

        Block block = event.getClickedBlock();
        if (block == null || !(block.getBlockData() instanceof Bed))
            return;
        if (!(block.getState() instanceof Colorable colorable))
            return;

        Player player = event.getPlayer();
        Location location = block.getLocation();
        DyeColor color = Optional.ofNullable(colorable.getColor()).orElse(DyeColor.RED);

        String homeId;
        boolean overrideRespawn = this.settings.isBedModeOverrideRespawn();

        if (this.settings.isBedModeWithColors()) {
            homeId = Utils.lowercase(color.name());
        } else {
            homeId = HomeDefaults.DEFAULT_HOME_ID;
        }

        Home currentHome = this.getHome(player, homeId);

        // Set home if not set or override when sneaking.
        if (currentHome == null || player.isSneaking()) {
            event.setUseInteractedBlock(Event.Result.DENY);

            // Allow to just sleep on bed if can't create more homes.
            if (currentHome == null && !this.canCreateMoreHomes(player)) {
                player.sleep(block.getLocation(), false);
                return;
            }

            // Set or override home's location.
            if (!this.setHome(player, homeId, location, false))
                return;

            Home setHome = this.getHome(player, homeId);
            if (setHome == null)
                return;

            player.swingMainHand();

            if (!overrideRespawn)
                return;

            // Clear old favorite home.
            this.favoriteHome(player).ifPresent(favorite -> {
                favorite.setFavorite(false);
                favorite.markDirty();
            });

            // Set new home as favorite one.
            setHome.setFavorite(true);
            return;
        }

        if (overrideRespawn) {
            event.setUseInteractedBlock(Event.Result.DENY);
            player.swingMainHand();
            this.openHomeSettings(player, currentHome);
        }
    }

    public void handleWorldLoad(WorldLoadEvent event) {
        World world = event.getWorld();

        this.repository.getAll().stream().filter(Home::isInactive).filter(home -> home.isWorld(world)).forEach(
                home -> home.activate(world));
    }

    public void handleWorldUnload(WorldUnloadEvent event) {
        World world = event.getWorld();

        this.repository.getAll().stream().filter(Home::isActive).filter(home -> home.isWorld(world)).forEach(
                Home::deactivate);
    }

    public boolean checkLocation(Player player, Location location, boolean notify) {
        if (this.settings.isCheckBuildAccess() && !player.hasPermission(HomesPerms.BYPASS_CREATION_PROTECTION)) {
            Block against = location.getBlock();
            Block placed = against.getRelative(BlockFace.UP);
            ItemStack item = new ItemStack(Material.STONE);
            BlockPlaceEvent event = new BlockPlaceEvent(placed, placed
                    .getState(), against, item, player, true, EquipmentSlot.HAND);
            plugin.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                if (notify)
                    this.sendPrefixed(HomesLang.HOME_SET_ERROR_PROTECTION, player);
                return false;
            }
        }

        return true;
    }

    public boolean setHome(Player player, String name, boolean force) {
        Location location = player.getLocation();
        if (location == null)
            return false;

        return this.setHome(player, name, location, force);
    }

    public boolean setHome(Player player, String aname, Location location, boolean force) {
        if (!this.checkDataLoaded(player))
            return false;

        String id = StringUtil.lowerCaseUnderscore(aname);

        Home currentHome = this.getHome(player.getUniqueId(), id);

        double creationCost = this.settings.getCreationCost();
        boolean chargeCreation = false;

        if (!force) {
            int maxHomesValue = this.getMaxHomesValue(player);
            int countHomes = this.countHomes(player);
            if (currentHome == null && maxHomesValue >= 0 && countHomes >= maxHomesValue) {
                this.sendPrefixed(HomesLang.HOME_SET_ERROR_LIMIT, player, builder -> builder
                        .with(SLPlaceholders.GENERIC_AMOUNT, () -> String.valueOf(countHomes))
                        .with(SLPlaceholders.GENERIC_MAX, () -> String.valueOf(maxHomesValue)));
                return false;
            }

            if (!this.checkLocation(player, location, true)) {
                return false;
            }

            if (!player.hasPermission(HomesPerms.BYPASS_CREATION_WORLDS) && this.settings.isBlacklistedWorld(player
                    .getWorld().getName())) {
                this.sendPrefixed(HomesLang.HOME_SET_ERROR_WORLD, player);
                return false;
            }

            PlayerHomeCreateEvent event = new PlayerHomeCreateEvent(player, id, location, currentHome == null);
            this.plugin.getPluginManager().callEvent(event);
            if (event.isCancelled())
                return false;

            if (currentHome == null) {
                chargeCreation = creationCost > 0D && !EconomyUtils.hasBypass(player, HomesPerms.BYPASS_COST)
                        && EconomyUtils
                                .hasCurrency();

                if (chargeCreation && !EconomyUtils.canAfford(player, creationCost)) {
                    this.sendPrefixed(Lang.COST_ERROR_NOT_ENOUGH_FUNDS, player, builder -> builder
                            .with(SLPlaceholders.GENERIC_AMOUNT, () -> EconomyUtils.format(creationCost)));
                    return false;
                }
            }
        }

        if (currentHome == null) {
            boolean firstHome = this.countHomes(player) == 0;
            Home created = this.createHome(id, UserInfo.of(player), location);
            if (created == null)
                return false;
            if (chargeCreation) {
                try {
                    EconomyUtils.withdraw(player, creationCost);
                } catch (Exception exception) {
                    this.deleteHome(created);
                    this.sendPrefixed(Lang.COST_ERROR_NOT_ENOUGH_FUNDS, player, builder -> builder
                            .with(SLPlaceholders.GENERIC_AMOUNT, () -> EconomyUtils.format(creationCost)));
                    return false;
                }
            }
            if (firstHome || !this.getHomes(player).stream().anyMatch(Home::isFavorite)) {
                // Clear stale favorites defensively, then pin the first/only home.
                for (Home existing : this.getHomes(player)) {
                    if (existing.isFavorite() && !existing.getId().equalsIgnoreCase(created.getId())) {
                        existing.setFavorite(false);
                        existing.markDirty();
                    }
                }
                created.setFavorite(true);
                created.markDirty();
            }
            this.sendPrefixed(HomesLang.HOME_SET_CREATED, player, builder -> builder.with(created.placeholders()));
        } else {
            currentHome.updateLocation(location);
            currentHome.markDirty();
            this.sendPrefixed(HomesLang.HOME_SET_MOVED, player, builder -> builder.with(currentHome.placeholders()));
        }
        return true;
    }

    public Home createHome(String id, UserInfo owner, Location location) {
        su.nightexpress.sunlight.api.event.HomeCreateEvent event = new su.nightexpress.sunlight.api.event.HomeCreateEvent(
                owner.id(), id, location);
        try {
            this.plugin.getPluginManager().callEvent(event);
        } catch (Exception exception) {
            exception.printStackTrace();
            return null;
        }
        if (event.isCancelled())
            return null;
        Home home = Home.createDefault(id, owner, this.settings.getDefaultIconId(), location.getWorld(), ExactPos.from(
                location));
        home.activate();

        this.repository.add(home);
        this.plugin.runTaskAsync(() -> this.dataManager.addHome(home));
        return home;
    }

    public boolean removeHome(Player player, Home home) {
        this.deleteHome(home);
        this.sendPrefixed(HomesLang.HOME_DELETE_DONE, player, builder -> builder.with(home.placeholders()));

        PlayerHomeRemoveEvent event = new PlayerHomeRemoveEvent(player, home);
        this.plugin.getPluginManager().callEvent(event);
        return true;
    }

    public boolean teleportToHome(Player player, Home home) {
        if (!home.isActive()) {
            this.sendPrefixed(HomesLang.HOME_TELEPORT_ERROR_INACTIVE, player, builder -> builder.with(home
                    .placeholders()));
            return false;
        }

        PlayerHomeTeleportEvent event = new PlayerHomeTeleportEvent(player, home);
        this.plugin.getPluginManager().callEvent(event);
        if (event.isCancelled())
            return false;

        boolean isOwner = home.isOwner(player);
        boolean bypass = player.hasPermission(HomesPerms.BYPASS_UNSAFE_LOCATION);

        double cost = this.settings.getTeleportCost();
        boolean charge = cost > 0D && !EconomyUtils.hasBypass(player, HomesPerms.BYPASS_COST)
                && EconomyUtils.hasCurrency();

        if (charge && !EconomyUtils.canAfford(player, cost)) {
            this.sendPrefixed(Lang.COST_ERROR_NOT_ENOUGH_FUNDS, player, builder -> builder
                    .with(SLPlaceholders.GENERIC_AMOUNT, () -> EconomyUtils.format(cost)));
            return false;
        }

        Location location = home.toLocation();

        TeleportContext teleportContext = TeleportContext.builder(this, player, location)
                .withFlag(TeleportFlag.CENTERED)
                .withFlagIf(TeleportFlag.LOOK_FOR_SURFACE, () -> !isOwner && !bypass)
                .withFlagIf(TeleportFlag.AVOID_LAVA, () -> !isOwner && !bypass)
                .callback(() -> {
                    if (charge)
                        EconomyUtils.withdraw(player, cost);

                    this.sendPrefixed(isOwner ? HomesLang.HOME_TELEPORT_SUCCESS : HomesLang.HOME_VISIT_SUCCESS, player,
                            builder -> builder.with(home.placeholders()));
                })
                .build();

        return this.teleportManager.teleport(teleportContext, TeleportType.HOME);
    }

    public boolean visitHome(Player player, Home home) {
        if (!home.canVisit(player)) {
            this.sendPrefixed(HomesLang.HOME_VISIT_ERROR_NOT_PERMITTED, player, builder -> builder.with(home
                    .placeholders()));
            return false;
        }

        return this.teleportToHome(player, home);
    }

    public boolean inviteToHome(Player player, Home home, UserInfo profile) {
        if (profile.isUser(player)) {
            this.sendPrefixed(HomesLang.HOME_INVITE_ERROR_YOURSELF, player);
            return false;
        }
        if (home.isInvited(profile.id())) {
            this.sendPrefixed(HomesLang.HOME_INVITE_SUCCESS_FEEDBACK, player, builder -> builder
                    .with(CommonPlaceholders.PLAYER_NAME, profile::name)
                    .with(home.placeholders()));
            return true;
        }

        home.addInvitedPlayer(profile);
        home.markDirty();

        Player target = Utils.getPlayer(profile.id());
        if (target != null) {
            this.sendPrefixed(HomesLang.HOME_INVITE_SUCCESS_NOTIFY, target, builder -> builder
                    .with(CommonPlaceholders.PLAYER.resolver(player))
                    .with(home.placeholders()));
        }

        this.sendPrefixed(HomesLang.HOME_INVITE_SUCCESS_FEEDBACK, player, builder -> builder
                .with(CommonPlaceholders.PLAYER_NAME,
                        () -> target == null ? profile.name()
                                : target.getDisplayName() != null ? target.getDisplayName() : target.getName())
                .with(home.placeholders()));

        return true;
    }
}
