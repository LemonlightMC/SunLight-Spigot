package su.nightexpress.sunlight.moduleImpl.ptp.config;

import su.nightexpress.nightcore.configuration.AbstractConfig;
import su.nightexpress.nightcore.configuration.ConfigProperty;
import su.nightexpress.nightcore.configuration.ConfigTypes;
import su.nightexpress.sunlight.moduleImpl.ptp.request.TeleportMode;

import java.util.List;

public class PTPSettings extends AbstractConfig {

    private final ConfigProperty<Integer> requestTimeout = this.addProperty(ConfigTypes.INT, "Request_Timeout",
            60,
            "Sets how long (in seconds) teleport request will be valid to accept/decline it.");

    private final ConfigProperty<Integer> requestCooldown = this.addProperty(ConfigTypes.INT, "Cooldown.Request",
            15,
            "Cooldown (in seconds) after sending a /tpa request.",
            "Set to '0' to disable.");

    private final ConfigProperty<Integer> inviteCooldown = this.addProperty(ConfigTypes.INT, "Cooldown.Invite",
            15,
            "Cooldown (in seconds) after sending a /tpahere invite.",
            "Set to '0' to disable.");

    private final ConfigProperty<Double> teleportCost = this.addProperty(ConfigTypes.DOUBLE, "Teleport.Cost",
            0D,
            "Cost (Vault currency) charged when a teleport request is accepted.",
            "Charged to the player who is being teleported.",
            "Set to '0' to disable.");

    private final ConfigProperty<Double> requestCost = this.addProperty(ConfigTypes.DOUBLE, "Cost.Request",
            0D,
            "Cost (Vault currency) charged when sending /tpa.",
            "Set to '0' to disable.");

    private final ConfigProperty<Double> inviteCost = this.addProperty(ConfigTypes.DOUBLE, "Cost.Invite",
            0D,
            "Cost (Vault currency) charged when sending /tpahere.",
            "Set to '0' to disable.");

    private final ConfigProperty<Integer> maxIncoming = this.addProperty(ConfigTypes.INT, "Request.Max_Incoming",
            0,
            "Maximum number of pending incoming requests a player can have.",
            "Set to '0' to disable.");

    private final ConfigProperty<Boolean> clearOnAccept = this.addProperty(ConfigTypes.BOOLEAN, "Request.Clear_Others_On_Accept",
            false,
            "When true, accepting a request clears other pending incoming requests for that player.");

    private final ConfigProperty<Boolean> notifyOnExpire = this.addProperty(ConfigTypes.BOOLEAN, "Request.Notify_On_Expire",
            true,
            "When true, players are notified when a pending request expires.");

    private final ConfigProperty<List<String>> blockedWorldsFrom = this.addProperty(ConfigTypes.STRING_LIST, "Safety.Blocked_Worlds.From",
            List.of(),
            "Players in these worlds cannot send or accept teleport requests.");

    private final ConfigProperty<List<String>> blockedWorldsTo = this.addProperty(ConfigTypes.STRING_LIST, "Safety.Blocked_Worlds.To",
            List.of(),
            "Teleport destination/origin worlds where PTP teleports are not allowed.");

    private final ConfigProperty<Boolean> disallowCrossWorld = this.addProperty(ConfigTypes.BOOLEAN, "Safety.Disallow_Cross_World",
            false,
            "When true, teleport requests are denied if players are in different worlds.");

    private final ConfigProperty<Boolean> denyWhenDead = this.addProperty(ConfigTypes.BOOLEAN, "Safety.Deny_When_Dead",
            true,
            "Deny requests when the teleported player is dead.");

    private final ConfigProperty<Boolean> denyWhenInVehicle = this.addProperty(ConfigTypes.BOOLEAN, "Safety.Deny_When_In_Vehicle",
            false,
            "Deny requests when the teleported player is in a vehicle.");

    private final ConfigProperty<Boolean> denyWhenFalling = this.addProperty(ConfigTypes.BOOLEAN, "Safety.Deny_When_Falling",
            false,
            "Deny requests when the teleported player is falling.");

    private final ConfigProperty<Boolean> denyWhenElytra = this.addProperty(ConfigTypes.BOOLEAN, "Safety.Deny_When_Elytra",
            false,
            "Deny requests when the teleported player is gliding.");

    private final ConfigProperty<Boolean> denyWhenBurning = this.addProperty(ConfigTypes.BOOLEAN, "Safety.Deny_When_Burning",
            false,
            "Deny requests when the teleported player is on fire.");

    private final ConfigProperty<Integer> combatWindowSeconds = this.addProperty(ConfigTypes.INT, "Safety.Combat_Window_Seconds",
            0,
            "Deny requests when the teleported player took damage within this many seconds.",
            "Set to '0' to disable.");

    private final ConfigProperty<Double> minHealth = this.addProperty(ConfigTypes.DOUBLE, "Safety.Min_Health",
            0D,
            "Minimum health required for the teleported player.",
            "Set to '0' to disable.");

    public int getRequestTimeout() {
        return this.requestTimeout.get();
    }

    public int getRequestCooldown() {
        return this.requestCooldown.get();
    }

    public int getInviteCooldown() {
        return this.inviteCooldown.get();
    }

    public int getCooldown(TeleportMode mode) {
        return mode == TeleportMode.INVITE ? this.getInviteCooldown() : this.getRequestCooldown();
    }

    public double getTeleportCost() {
        return this.teleportCost.get();
    }

    public double getRequestCost() {
        return this.requestCost.get();
    }

    public double getInviteCost() {
        return this.inviteCost.get();
    }

    public double getSendCost(TeleportMode mode) {
        return mode == TeleportMode.INVITE ? this.getInviteCost() : this.getRequestCost();
    }

    public int getMaxIncoming() {
        return this.maxIncoming.get();
    }

    public boolean isClearOnAccept() {
        return this.clearOnAccept.get();
    }

    public boolean isNotifyOnExpire() {
        return this.notifyOnExpire.get();
    }

    public List<String> getBlockedWorldsFrom() {
        return this.blockedWorldsFrom.get();
    }

    public List<String> getBlockedWorldsTo() {
        return this.blockedWorldsTo.get();
    }

    public boolean isDisallowCrossWorld() {
        return this.disallowCrossWorld.get();
    }

    public boolean isDenyWhenDead() {
        return this.denyWhenDead.get();
    }

    public boolean isDenyWhenInVehicle() {
        return this.denyWhenInVehicle.get();
    }

    public boolean isDenyWhenFalling() {
        return this.denyWhenFalling.get();
    }

    public boolean isDenyWhenElytra() {
        return this.denyWhenElytra.get();
    }

    public boolean isDenyWhenBurning() {
        return this.denyWhenBurning.get();
    }

    public int getCombatWindowSeconds() {
        return this.combatWindowSeconds.get();
    }

    public double getMinHealth() {
        return this.minHealth.get();
    }
}
