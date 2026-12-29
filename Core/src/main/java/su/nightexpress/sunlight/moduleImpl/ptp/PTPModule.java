package su.nightexpress.sunlight.moduleImpl.ptp;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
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
    private final Map<UUID, Long> cooldowns;
    private BukkitTask expireTask;

    public PTPModule(ModuleDefinition<PTPModule> definition, SunLightPlugin plugin) {
        super(definition, plugin);
        this.teleportManager = plugin.teleportManager();
        this.settings = new PTPSettings();
        this.requestsMap = new HashMap<>();
        this.cooldowns = new HashMap<>();
    }

    @Override
    protected void loadModule(FileConfig config) {
        this.settings.load(config);
        this.plugin.injectLang(PTPLang.class);
        UserPropertyRegistry.register(PTPProperties.TELEPORT_REQUESTS);
        UserPropertyRegistry.register(PTPProperties.TELEPORT_INVITES);
        UserPropertyRegistry.register(PTPProperties.AUTO_ACCEPT);
        UserPropertyRegistry.register(PTPProperties.AUTO_ACCEPT_MODE);

        this.addListener(new PTPListener(this.plugin, this));

        this.commandRegistry.addProvider(new PTPCommands(this));

        this.expireTask = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::tickExpired, 20L, 20L);
    }

    @Override
    protected void unloadModule() {
        if (this.expireTask != null) {
            this.expireTask.cancel();
            this.expireTask = null;
        }
        this.requestsMap.clear();
        this.cooldowns.clear();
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

    public List<TeleportRequest> getRequests(Player player) {
        return this.getRequests(player.getUniqueId());
    }

    public List<TeleportRequest> getRequests(UUID playerId) {
        List<TeleportRequest> requests = this.requestsMap.computeIfAbsent(playerId, k -> new ArrayList<>());
        requests.removeIf(TeleportRequest::isExpired);
        return requests;
    }

    public List<TeleportRequest> getOutgoingRequests(UUID senderId) {
        List<TeleportRequest> outgoing = new ArrayList<>();
        for (List<TeleportRequest> list : this.requestsMap.values()) {
            for (TeleportRequest request : list) {
                if (!request.isExpired() && senderId.equals(request.getSenderId())) {
                    outgoing.add(request);
                }
            }
        }
        return outgoing;
    }

    public TeleportRequest getOutgoingRequest(UUID senderId, @Nullable String targetName) {
        List<TeleportRequest> outgoing = this.getOutgoingRequests(senderId);
        if (outgoing.isEmpty()) return null;
        if (targetName == null) return outgoing.getLast();
        return outgoing.stream().filter(request -> request.isTarget(targetName)).findFirst().orElse(null);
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

    public boolean isInvitesEnabled(Player player) {
        return this.userManager.getCachedOrCreate(player).getPropertyOrDefault(PTPProperties.TELEPORT_INVITES);
    }

    public boolean isAutoAcceptEnabled(Player player) {
        if (SettingsAccess.isEnabled(this.plugin())) {
            return SettingsAccess.mode(this.plugin(), player, SettingsProperties.TPA_AUTO_ACCEPT_MODE)
                    != su.nightexpress.sunlight.moduleImpl.settings.model.AudienceMode.NOBODY;
        }
        return this.userManager.getCachedOrCreate(player).getPropertyOrDefault(PTPProperties.AUTO_ACCEPT);
    }

    public String getAutoAcceptMode(Player player) {
        if (SettingsAccess.isEnabled(this.plugin())) {
            return SettingsAccess.mode(this.plugin(), player, SettingsProperties.TPA_AUTO_ACCEPT_MODE).id();
        }
        return this.userManager.getCachedOrCreate(player).getPropertyOrDefault(PTPProperties.AUTO_ACCEPT_MODE);
    }

    /**
     * Whether the two are friends according to the Friends module.
     */
    private boolean isFriendOf(Player sender, Player target) {
        return this.plugin.friendsProvider()
                .map(provider -> provider.isFriend(sender.getUniqueId(), target.getUniqueId()))
                .orElse(false);
    }

    public boolean sendRequest(Player sender, Player target, TeleportMode mode) {
        UserProperty<String> audienceProperty = mode == TeleportMode.REQUEST
                ? SettingsProperties.TPA_REQUEST_MODE
                : SettingsProperties.TPA_HERE_MODE;
        UserProperty<Boolean> fallbackProperty = mode == TeleportMode.REQUEST
                ? PTPProperties.TELEPORT_REQUESTS
                : PTPProperties.TELEPORT_INVITES;

        if (!SettingsAccess.allows(this.plugin(), target, sender, audienceProperty, fallbackProperty)
                && !sender.hasPermission(PTPPerms.BYPASS_REQUESTS_DISABLED)
                && !this.isFriendOf(sender, target)) {
            this.sendPrefixed(PTPLang.REQUEST_SEND_ERROR_DISABLED, sender,
                    builder -> builder.with(CommonPlaceholders.PLAYER.resolver(target)));
            return false;
        }

        int cooldownSeconds = this.settings.getCooldown(mode);
        if (cooldownSeconds > 0 && !sender.hasPermission(PTPPerms.BYPASS_COOLDOWN)) {
            long cooldownUntil = this.cooldowns.getOrDefault(this.cooldownKey(sender.getUniqueId(), mode), 0L);
            if (cooldownUntil > System.currentTimeMillis()) {
                this.sendPrefixed(PTPLang.REQUEST_SEND_ERROR_COOLDOWN, sender, builder -> builder
                        .with(SLPlaceholders.GENERIC_TIME,
                                () -> TimeFormats.formatDuration(cooldownUntil, TimeFormatType.LITERAL)));
                return false;
            }
        }

        TeleportRequest requestHas = this.getPlayerRequest(target, sender.getName());
        if (requestHas != null && !requestHas.isExpired()) {
            this.sendPrefixed(PTPLang.REQUEST_SEND_ERROR_ALREADY_SENT, sender, builder -> builder
                    .with(CommonPlaceholders.PLAYER.resolver(target))
                    .with(SLPlaceholders.GENERIC_TIME,
                            () -> TimeFormats.formatDuration(requestHas.getExpireDate(), TimeFormatType.LITERAL)));
            return false;
        }

        int maxIncoming = this.settings.getMaxIncoming();
        if (maxIncoming > 0 && this.getRequests(target).size() >= maxIncoming) {
            this.sendPrefixed(PTPLang.REQUEST_SEND_ERROR_MAX_INCOMING, sender, builder -> builder
                    .with(CommonPlaceholders.PLAYER.resolver(target)));
            return false;
        }

        double sendCost = this.settings.getSendCost(mode);
        boolean chargeSend = sendCost > 0D && !EconomyUtils.hasBypass(sender, PTPPerms.BYPASS_COST)
                && EconomyUtils.hasCurrency();
        if (chargeSend && !EconomyUtils.canAfford(sender, sendCost)) {
            this.sendPrefixed(Lang.COST_ERROR_NOT_ENOUGH_FUNDS, sender, builder -> builder
                    .with(SLPlaceholders.GENERIC_AMOUNT, () -> EconomyUtils.format(sendCost)));
            return false;
        }

        Player teleporter = mode == TeleportMode.INVITE ? target : sender;
        Player destinationPlayer = mode == TeleportMode.INVITE ? sender : target;
        if (!this.checkSafety(teleporter, destinationPlayer, mode, sender)) {
            return false;
        }

        TeleportRequest request = new TeleportRequest(sender, target, mode, this.settings.getRequestTimeout());

        PlayerTeleportRequestEvent eventTeleport = new PlayerTeleportRequestEvent(request);
        plugin.getPluginManager().callEvent(eventTeleport);
        if (eventTeleport.isCancelled())
            return false;

        if (chargeSend) {
            EconomyUtils.withdraw(sender, sendCost);
        }

        this.getRequests(target).add(request);

        if (cooldownSeconds > 0) {
            this.cooldowns.put(this.cooldownKey(sender.getUniqueId(), mode), System.currentTimeMillis() + cooldownSeconds * 1000L);
        }

        boolean autoAccept = this.canAutoAccept(target, sender);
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

        if (!this.checkSafety(teleporter, request.getMode() == TeleportMode.INVITE ? sender : player, request.getMode(), teleporter)) {
            return false;
        }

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

        if (this.settings.isClearOnAccept()) {
            this.clearRequests(player);
        }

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

    public boolean cancel(Player sender, @Nullable String targetName) {
        TeleportRequest request = this.getOutgoingRequest(sender.getUniqueId(), targetName);
        if (request == null) {
            this.sendPrefixed(PTPLang.REQUEST_CANCEL_NOTHING, sender);
            return false;
        }

        Player target = request.getTarget();
        request.setExpired();

        this.sendPrefixed(PTPLang.REQUEST_CANCEL_DONE, sender, builder -> builder
                .with(SLPlaceholders.GENERIC_TARGET, () -> request.getTargetName()));
        if (target != null) {
            this.sendPrefixed(PTPLang.REQUEST_CANCEL_NOTIFY, target, builder -> builder
                    .with(CommonPlaceholders.PLAYER.resolver(sender)));
        }
        return true;
    }

    private void tickExpired() {
        if (!this.settings.isNotifyOnExpire()) {
            this.requestsMap.values().forEach(list -> list.removeIf(TeleportRequest::isExpired));
            this.requestsMap.entrySet().removeIf(entry -> entry.getValue().isEmpty());
            return;
        }

        for (Iterator<Map.Entry<UUID, List<TeleportRequest>>> it = this.requestsMap.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, List<TeleportRequest>> entry = it.next();
            List<TeleportRequest> list = entry.getValue();
            for (TeleportRequest request : new ArrayList<>(list)) {
                if (!request.isExpired() || request.isNotifiedExpired()) continue;
                request.markNotifiedExpired();
                Player sender = request.getSender();
                Player target = request.getTarget();
                if (sender != null) {
                    this.sendPrefixed(PTPLang.REQUEST_EXPIRED_SENDER, sender, builder -> builder
                            .with(SLPlaceholders.GENERIC_TARGET, () -> request.getTargetName()));
                }
                if (target != null) {
                    this.sendPrefixed(PTPLang.REQUEST_EXPIRED_TARGET, target, builder -> builder
                            .with(SLPlaceholders.GENERIC_TARGET, () -> request.getSenderName()));
                }
            }
            list.removeIf(TeleportRequest::isExpired);
            if (list.isEmpty()) {
                it.remove();
            }
        }
    }

    private boolean canAutoAccept(Player target, Player sender) {
        if (SettingsAccess.isEnabled(this.plugin())) {
            return SettingsAccess.allows(this.plugin(), target, sender, SettingsProperties.TPA_AUTO_ACCEPT_MODE);
        }

        String mode = this.userManager.getCachedOrCreate(target).getPropertyOrDefault(PTPProperties.AUTO_ACCEPT_MODE);
        return switch (mode == null ? "nobody" : mode.toLowerCase(Locale.ROOT)) {
            case "everyone", "all", "true", "on" -> true;
            case "friends" -> this.isFriendOf(sender, target);
            default -> this.userManager.getCachedOrCreate(target).getPropertyOrDefault(PTPProperties.AUTO_ACCEPT);
        };
    }

    private UUID cooldownKey(UUID senderId, TeleportMode mode) {
        // Separate cooldown tracks per mode.
        return UUID.nameUUIDFromBytes((senderId + ":" + mode.name()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private boolean checkSafety(Player teleporter, Player other, TeleportMode mode, Player feedbackTarget) {
        if (teleporter.hasPermission(PTPPerms.BYPASS_SAFETY)) {
            return true;
        }
        if (this.settings.isDenyWhenDead() && teleporter.isDead()) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_UNSAFE, feedbackTarget, b -> b
                    .with(SLPlaceholders.GENERIC_MESSAGE, () -> "You cannot teleport while dead."));
            return false;
        }
        if (this.settings.isDenyWhenInVehicle() && teleporter.isInsideVehicle()) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_UNSAFE, feedbackTarget, b -> b
                    .with(SLPlaceholders.GENERIC_MESSAGE, () -> "You cannot teleport while in a vehicle."));
            return false;
        }
        if (this.settings.isDenyWhenFalling() && teleporter.getFallDistance() > 0f && !teleporter.isOnGround()) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_UNSAFE, feedbackTarget, b -> b
                    .with(SLPlaceholders.GENERIC_MESSAGE, () -> "You cannot teleport while falling."));
            return false;
        }
        if (this.settings.isDenyWhenElytra() && teleporter.isGliding()) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_UNSAFE, feedbackTarget, b -> b
                    .with(SLPlaceholders.GENERIC_MESSAGE, () -> "You cannot teleport while gliding."));
            return false;
        }
        if (this.settings.isDenyWhenBurning() && teleporter.getFireTicks() > 0) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_UNSAFE, feedbackTarget, b -> b
                    .with(SLPlaceholders.GENERIC_MESSAGE, () -> "You cannot teleport while on fire."));
            return false;
        }

        int combatWindow = this.settings.getCombatWindowSeconds();
        if (combatWindow > 0) {
            long last = this.lastDamageAt.getOrDefault(teleporter.getUniqueId(), 0L);
            if (last > 0L && (System.currentTimeMillis() - last) < combatWindow * 1000L) {
                this.sendPrefixed(PTPLang.REQUEST_ERROR_UNSAFE, feedbackTarget, b -> b
                        .with(SLPlaceholders.GENERIC_MESSAGE, () -> "You cannot teleport in combat."));
                return false;
            }
        }

        double minHealth = this.settings.getMinHealth();
        if (minHealth > 0D && teleporter.getHealth() < minHealth) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_UNSAFE, feedbackTarget, b -> b
                    .with(SLPlaceholders.GENERIC_MESSAGE, () -> "You do not have enough health to teleport."));
            return false;
        }

        String fromWorld = teleporter.getWorld().getName();
        String toWorld = other.getWorld().getName();

        if (this.settings.isDisallowCrossWorld() && !fromWorld.equalsIgnoreCase(toWorld)) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_CROSS_WORLD, feedbackTarget);
            return false;
        }

        if (this.isWorldBlocked(this.settings.getBlockedWorldsFrom(), fromWorld)
                || this.isWorldBlocked(this.settings.getBlockedWorldsFrom(), toWorld)) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_WORLD_BLOCKED, feedbackTarget);
            return false;
        }

        if (this.isWorldBlocked(this.settings.getBlockedWorldsTo(), fromWorld)
                || this.isWorldBlocked(this.settings.getBlockedWorldsTo(), toWorld)) {
            this.sendPrefixed(PTPLang.REQUEST_ERROR_WORLD_BLOCKED, feedbackTarget);
            return false;
        }

        return true;
    }

    private boolean isWorldBlocked(List<String> blocked, String worldName) {
        if (blocked == null || blocked.isEmpty()) return false;
        for (String name : blocked) {
            if (name != null && name.equalsIgnoreCase(worldName)) return true;
        }
        return false;
    }

    private final Map<UUID, Long> lastDamageAt = new HashMap<>();

    public void markDamaged(UUID playerId) {
        this.lastDamageAt.put(playerId, System.currentTimeMillis());
    }

    public void clearSafetyData(UUID playerId) {
        this.lastDamageAt.remove(playerId);
    }
}
