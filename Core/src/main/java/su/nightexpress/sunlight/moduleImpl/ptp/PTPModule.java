package su.nightexpress.sunlight.moduleImpl.ptp;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.nightcore.util.time.TimeFormatType;
import su.nightexpress.nightcore.util.time.TimeFormats;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.config.Lang;
import su.nightexpress.sunlight.hook.placeholder.PlaceholderRegistry;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.api.event.PlayerTeleportRequestAcceptEvent;
import su.nightexpress.sunlight.api.event.PlayerTeleportRequestDeclineEvent;
import su.nightexpress.sunlight.api.event.PlayerTeleportRequestEvent;
import su.nightexpress.sunlight.api.provider.PtpProvider;
import su.nightexpress.sunlight.api.provider.dto.PtpMode;
import su.nightexpress.sunlight.api.provider.dto.TeleportRequestHandle;
import su.nightexpress.sunlight.module.ModuleDefinition;
import su.nightexpress.sunlight.moduleImpl.ptp.command.PTPCommands;
import su.nightexpress.sunlight.moduleImpl.ptp.config.PTPLang;
import su.nightexpress.sunlight.moduleImpl.ptp.config.PTPPerms;
import su.nightexpress.sunlight.moduleImpl.ptp.config.PTPSettings;
import su.nightexpress.sunlight.moduleImpl.ptp.listener.PTPListener;
import su.nightexpress.sunlight.moduleImpl.ptp.request.TeleportMode;
import su.nightexpress.sunlight.moduleImpl.ptp.request.TeleportRequest;
import su.nightexpress.sunlight.moduleImpl.settings.SettingsAccess;
import su.nightexpress.sunlight.moduleImpl.settings.SettingsProperties;
import su.nightexpress.sunlight.teleport.*;
import su.nightexpress.sunlight.user.property.UserProperty;
import su.nightexpress.sunlight.user.property.UserPropertyRegistry;
import su.nightexpress.sunlight.utils.EconomyUtils;

import java.util.*;

public class PTPModule extends Module implements PtpProvider {

    private final TeleportManager teleportManager;
    private final PTPSettings settings;
    private final Map<UUID, List<TeleportRequest>> requestsMap;

    public PTPModule(ModuleDefinition<PTPModule> definition, SunLightPlugin plugin) {
        super(definition, plugin);
        this.teleportManager = plugin.teleportManager();
        this.settings = new PTPSettings();
        this.requestsMap = new HashMap<>();
    }

    @Override
    protected void loadModule(FileConfig config) {
        this.settings.load(config);
        this.plugin.injectLang(PTPLang.class);
        UserPropertyRegistry.register(PTPProperties.TELEPORT_REQUESTS);

        this.addListener(new PTPListener(this.plugin, this));

        this.commandRegistry.addProvider(new PTPCommands(this));
    }

    @Override
    protected void unloadModule() {
        this.requestsMap.clear();
    }

    @Override
    public void registerPlaceholders(PlaceholderRegistry registry) {
        registry.register("ptp_requests_enabled", (player, payload) -> {
            return CoreLang.STATE_YES_NO.get(this.isRequestsEnabled(player));
        });
    }

    @Override
    public List<TeleportRequestHandle> getPendingRequests(@NotNull UUID playerId) {
        return this.getRequests(playerId).stream().map(PTPModule::handle).toList();
    }

    @Override
    public TeleportRequestHandle getLatestRequest(@NotNull UUID playerId) {
        return handle(this.getLatest(playerId));
    }

    @Override
    public TeleportRequestHandle getRequest(@NotNull UUID playerId, @NotNull String senderName) {
        return handle(this.getPlayerRequest(playerId, senderName));
    }

    @Override
    public boolean sendRequest(@NotNull Player sender, @NotNull Player target, @NotNull PtpMode mode) {
        return this.sendRequest(sender, target, mode == PtpMode.INVITE ? TeleportMode.INVITE : TeleportMode.REQUEST);
    }

    @Override
    public boolean acceptRequest(@NotNull Player player, @Nullable String senderName) {
        return this.accept(player, senderName);
    }

    @Override
    public boolean declineRequest(@NotNull Player player, @Nullable String senderName) {
        return this.decline(player, senderName);
    }

    private static TeleportRequestHandle handle(@Nullable TeleportRequest request) {
        if (request == null)
            return null;

        return new TeleportRequestHandle(
                request.getSenderId(),
                request.getTargetId(),
                request.getMode() == TeleportMode.INVITE ? PtpMode.INVITE : PtpMode.REQUEST,
                request.getExpireDate(),
                request.isExpired());
    }

    public Map<UUID, List<TeleportRequest>> getRequestsMap() {
        return this.requestsMap;
    }

    public List<TeleportRequest> getRequests(Player player) {
        return this.getRequests(player.getUniqueId());
    }

    public List<TeleportRequest> getRequests(UUID playerId) {
        List<TeleportRequest> requests = this.requestsMap.computeIfAbsent(playerId, k -> new ArrayList<>());
        requests.removeIf(TeleportRequest::isExpired);

        return requests;
    }

    public TeleportRequest getPlayerRequest(Player player, String name) {
        return this.getPlayerRequest(player.getUniqueId(), name);
    }

    public TeleportRequest getPlayerRequest(UUID playerId, String name) {
        return this.getRequests(playerId).stream().filter(request -> request.isSender(name)).findFirst().orElse(null);
    }

    public TeleportRequest getLatest(Player player) {
        return this.getLatest(player.getUniqueId());
    }

    public TeleportRequest getLatest(UUID playerId) {
        List<TeleportRequest> requests = this.getRequests(playerId);
        return requests.isEmpty() ? null : requests.getLast();
    }

    public void clearRequests(Player player) {
        this.clearRequests(player.getUniqueId());
    }

    @Override
    public void clearRequests(UUID playerId) {
        this.requestsMap.remove(playerId);
    }

    @Override
    public boolean isRequestsEnabled(Player player) {
        return this.userManager.getCachedOrCreate(player).getPropertyOrDefault(PTPProperties.TELEPORT_REQUESTS);
    }

    /**
 * Whether the two are friends according to the Friends module.
 * <p>
 * A soft dependency, so a player who turned teleport requests off for strangers is not also
 * shutting out the people they already friended. Returns false when the module is disabled, which
 * leaves this module's own toggle in charge as before.
 */
private boolean isFriendOf(Player sender, Player target) {
    return this.plugin.friendsProvider()
            .map(provider -> provider.isFriend(sender.getUniqueId(), target.getUniqueId()))
            .orElse(false);
}

public boolean sendRequest(Player sender, Player target, TeleportMode mode) {
        // Check if 'accepter' disaled requests so request should be declined.
        UserProperty<String> audienceProperty = mode == TeleportMode.REQUEST
                ? SettingsProperties.TPA_REQUEST_MODE
                : SettingsProperties.TPA_HERE_MODE;
        if (!SettingsAccess.allows(this.plugin(), target, sender, audienceProperty,
                PTPProperties.TELEPORT_REQUESTS)
                && !sender.hasPermission(PTPPerms.BYPASS_REQUESTS_DISABLED)
                && !this.isFriendOf(sender, target)) {
            this.sendPrefixed(PTPLang.REQUEST_SEND_ERROR_DISABLED, sender,
                    builder -> builder.with(CommonPlaceholders.PLAYER.resolver(target)));
            return false;
        }

        // Check if user already sent request to this player and it's not expired yet.
        // So players can't spam requests while there is active one.
        TeleportRequest requestHas = this.getPlayerRequest(target, sender.getName());
        if (requestHas != null && !requestHas.isExpired()) {
            this.sendPrefixed(PTPLang.REQUEST_SEND_ERROR_COOLDOWN, sender, builder -> builder
                    .with(SLPlaceholders.GENERIC_TIME,
                            () -> TimeFormats.formatDuration(requestHas.getExpireDate(), TimeFormatType.LITERAL)));
            return false;
        }

        TeleportRequest request = new TeleportRequest(sender, target, mode, this.settings.getRequestTimeout());

        PlayerTeleportRequestEvent eventTeleport = new PlayerTeleportRequestEvent(request);
        plugin.getPluginManager().callEvent(eventTeleport);
        if (eventTeleport.isCancelled())
            return false;

        this.getRequests(target).add(request);

        // Auto accept handles the request immediately, so the pending notifications
        // would only be noise. accept() sends its own feedback instead.
        boolean autoAccept = SettingsAccess.isEnabled(this.plugin())
                && SettingsAccess.allows(this.plugin(), target, sender, SettingsProperties.TPA_AUTO_ACCEPT_MODE);
        if (autoAccept) {
            return this.accept(target, sender.getName());
        }

        this.sendPrefixed(mode == TeleportMode.REQUEST ? PTPLang.REQUEST_NOTIFY : PTPLang.INVITE_NOTIFY, target,
                builder -> builder
                        .with(CommonPlaceholders.PLAYER.resolver(sender)));

        this.sendPrefixed(mode == TeleportMode.REQUEST ? PTPLang.REQUEST_SENT : PTPLang.INVITE_SENT, sender,
                builder -> builder
                        .with(CommonPlaceholders.PLAYER.resolver(target)));

        if (this.plugin.afkProvider().map(afkProvider -> afkProvider.isAfk(target)).orElse(false)) {
            this.sendPrefixed(PTPLang.REQUEST_SEND_TARGET_AFK, sender, builder -> builder
                    .with(CommonPlaceholders.PLAYER.resolver(target)));
        }

        return true;
    }

    public boolean accept(Player player, String name) {
        TeleportRequest request = name == null ? this.getLatest(player) : this.getPlayerRequest(player, name);
        if (request == null) {
            this.sendPrefixed(PTPLang.REQUEST_ACCEPT_NOTHING, player);
            return false;
        }

        Player sender = request.getSender();
        if (sender == null) {
            this.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, player);
            return false;
        }

        Player teleporter = request.getMode() == TeleportMode.INVITE ? player : sender;
        Location destination = request.getMode() == TeleportMode.INVITE ? sender.getLocation() : player.getLocation();

        double cost = this.settings.getTeleportCost();
        boolean charge = cost > 0D && !EconomyUtils.hasBypass(teleporter, PTPPerms.BYPASS_COST)
                && EconomyUtils.hasCurrency();

        if (charge && !EconomyUtils.canAfford(teleporter, cost)) {
            this.sendPrefixed(Lang.COST_ERROR_NOT_ENOUGH_FUNDS, teleporter, builder -> builder
                    .with(SLPlaceholders.GENERIC_AMOUNT, () -> EconomyUtils.format(cost)));
            return false;
        }

        final PlayerTeleportRequestAcceptEvent acceptEvent = new PlayerTeleportRequestAcceptEvent(request, player,
                teleporter, destination, cost);
        plugin.getPluginManager().callEvent(acceptEvent);
        if (acceptEvent.isCancelled())
            return false;

        request.setExpired();

        TeleportContext teleportContext = TeleportContext.builder(this, teleporter, destination)
                .withFlag(TeleportFlag.LOOK_FOR_SURFACE)
                .withFlag(TeleportFlag.AVOID_LAVA)
                .callback(() -> {
                    if (charge)
                        EconomyUtils.withdraw(teleporter, cost);

                    this.sendPrefixed(PTPLang.REQUEST_ACCEPT_DONE, player,
                            builder -> builder.with(CommonPlaceholders.PLAYER.resolver(sender)));
                    this.sendPrefixed(PTPLang.REQUEST_ACCEPT_NOTIFY, sender,
                            builder -> builder.with(CommonPlaceholders.PLAYER.resolver(player)));
                })
                .build();

        return this.teleportManager.teleport(teleportContext, TeleportType.PTP);
    }

    public boolean decline(Player player, String name) {
        TeleportRequest request = name == null ? this.getLatest(player) : this.getPlayerRequest(player, name);
        if (request == null) {
            this.sendPrefixed(PTPLang.REQUEST_DECLINE_NOTHING, player);
            return false;
        }

        Player sender = request.getSender();
        if (sender == null) {
            this.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, player);
            return false;
        }

        final PlayerTeleportRequestDeclineEvent declineEvent = new PlayerTeleportRequestDeclineEvent(request, player, sender);
        plugin.getPluginManager().callEvent(declineEvent);
        if (declineEvent.isCancelled())
            return false;

        request.setExpired();

        this.sendPrefixed(PTPLang.REQUEST_DECLINE_DONE, player,
                builder -> builder.with(CommonPlaceholders.PLAYER.resolver(sender)));
        this.sendPrefixed(PTPLang.REQUEST_DECLINE_NOTIFY, sender,
                builder -> builder.with(CommonPlaceholders.PLAYER.resolver(player)));

        return true;
    }
}
