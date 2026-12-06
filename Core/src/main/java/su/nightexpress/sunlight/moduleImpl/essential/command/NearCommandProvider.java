package su.nightexpress.sunlight.moduleImpl.essential.command;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.nightcore.util.Players;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.nightcore.util.placeholder.Replacer;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.config.Lang;
import su.nightexpress.sunlight.moduleImpl.essential.EssentialModule;
import su.nightexpress.sunlight.moduleImpl.essential.EssentialPerms;
import su.nightexpress.sunlight.utils.Direction;
import su.nightexpress.sunlight.utils.Utils;

import static su.nightexpress.nightcore.util.Placeholders.GENERIC_ENTRY;
import static su.nightexpress.nightcore.util.Placeholders.PLAYER_DISPLAY_NAME;
import static su.nightexpress.nightcore.util.Placeholders.forPlayerWithPAPI;
import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;
import static su.nightexpress.sunlight.SLPlaceholders.*;

public class NearCommandProvider extends CommandProvider<EssentialModule> {

    private static final String PERMISSION_COMMAND = EssentialPerms.COMMAND + ".near";
    private static final String PERMISSION_OTHERS = EssentialPerms.COMMAND + ".near.others";
    private static final String PERMISSION_EXCLUDE = EssentialPerms.COMMAND + ".near.exclude";

    private static final TextLocale DESCRIPTION = LangEntry.builder("Command.Near.Desc").text("Show nearest players.");

    private static final MessageLocale MESSAGE_NOTHING_NOTIFY = LangEntry.builder("Command.Near.Nothing.Notify")
            .chatMessage(
                    GRAY.wrap("There are no players in a " + ORANGE.wrap(GENERIC_RADIUS) + " block radius."));

    private static final MessageLocale MESSAGE_NOTHING_FEEDBACK = LangEntry.builder("Command.Near.Nothing.Feedback")
            .chatMessage(
                    GRAY.wrap("There are no players around " + WHITE.wrap(PLAYER_DISPLAY_NAME) + " in a " + ORANGE.wrap(
                            GENERIC_RADIUS) + " block radius."));

    public NearCommandProvider(final EssentialModule module) {
        super(module, "near");
    }

    @Override
    public void setup() {
        register(new CommandAPICommand("near")
                .withRequirement(sender -> sender instanceof Player)
                .withFullDescription(DESCRIPTION.text())
                .withPermission(PERMISSION_COMMAND)
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .executes((sender, arguments) -> {
                    return this.showNearbyPlayers(sender, arguments);
                }));
    }

    private String formatEntry(final NearbyPlayer nearby) {
        return Replacer.create()
                .replace(forPlayerWithPAPI(nearby.player()))
                .replace(GENERIC_DISTANCE, () -> NumberUtil.format(nearby.distance()))
                .replace(GENERIC_DIRECTION, () -> this.getDirectionText(nearby.direction()))
                .apply(this.module.settings().nearEntryFormat.get());
    }

    private String getDirectionText(final Direction direction) {
        if (this.module.settings().nearUseArrows.get()) {
            final String arrow = this.module.settings().nearDirectionArrows.get()
                    .get(Utils.lowercase(direction.name()));
            if (arrow != null) {
                return arrow;
            }
        }
        return Lang.DIRECTION.getLocalized(direction);
    }

    private int showNearbyPlayers(final CommandSender sender, final CommandArguments arguments) {
        final CommandArgumentConstants.Target target = CommandArgumentConstants.target(arguments);
        if (target == null) {
            this.module.sendPrefixed(CoreLang.ERROR_INVALID_PLAYER, sender);
            return 0;
        }

        return target.runAs(this.module, sender, PERMISSION_OTHERS, (user, source) -> {
            final Player executor = sender instanceof final Player player ? player : null;
            final List<NearbyPlayer> nearbyPlayers = new ArrayList<>();

            final int radius = this.module.settings().nearRadius.get();
            final int distanceLookup = radius * radius;
            final boolean isOthers = sender != source;

            for (final Player other : Utils.onlinePlayers()) {
                if (other == source || other.getWorld() != source.getWorld()
                        || other.hasPermission(PERMISSION_EXCLUDE)) {
                    continue;
                }
                if (executor != null && !executor.canSee(other)) {
                    continue;
                }

                final Location location = other.getLocation();
                if (location == null) {
                    continue;
                }
                final int delta = (int) location.distanceSquared(source.getLocation());
                if (delta > distanceLookup) {
                    continue;
                }

                nearbyPlayers.add(new NearbyPlayer(other,
                        (int) Math.sqrt(delta),
                        getDirection(source.getLocation(), location)));
            }

            if (nearbyPlayers.isEmpty()) {
                this.module.sendPrefixed(isOthers ? MESSAGE_NOTHING_FEEDBACK : MESSAGE_NOTHING_NOTIFY, sender,
                        replacer -> replacer
                                .with(GENERIC_RADIUS, () -> String.valueOf(radius))
                                .with(CommonPlaceholders.PLAYER.resolver(source)));
                return;
            }

            final String entries = nearbyPlayers.stream()
                    .sorted(Comparator.comparingDouble(NearbyPlayer::distance))
                    .map(this::formatEntry)
                    .collect(Collectors.joining(BR));

            final String text = String.join("\n", Replacer.create()
                    .replace(GENERIC_AMOUNT, () -> String.valueOf(nearbyPlayers.size()))
                    .replace(GENERIC_RADIUS, () -> String.valueOf(radius))
                    .replace(GENERIC_ENTRY, entries)
                    .replace(forPlayerWithPAPI(source))
                    .apply(isOthers ? this.module.settings().nearFormatOthers.get()
                            : this.module.settings().nearFormatNormal.get()));

            Players.sendMessage(sender, text);
        });
    }

    private record NearbyPlayer(Player player, int distance, Direction direction) {
    }

    private static final Direction[] DIRECTIONS = {
            Direction.EAST, Direction.NORTH_EAST, Direction.NORTH, Direction.NORTH_WEST,
            Direction.WEST, Direction.SOUTH_WEST, Direction.SOUTH, Direction.SOUTH_EAST
    };

    private static Direction getDirection(final Location from, final Location to) {
        final int dx = to.getBlockX() - from.getBlockX();
        final int dz = to.getBlockZ() - from.getBlockZ();
        if (Math.abs(dx) == 0 && Math.abs(dz) == 0) {
            return Direction.HERE;
        }

        // "y" is -dx (because -Z is North) and "x" is dx.
        // "Normalize" the angle from [-180;180] to [0;360]
        final double angleNormalized = (Math.toDegrees(Math.atan2(-dz, dx)) + 360) % 360;

        final int slices = DIRECTIONS.length;
        final double sliceAngle = 360D / slices;

        final int index = (int) ((angleNormalized + sliceAngle / 2D) / sliceAngle);
        return DIRECTIONS[index % slices];
    }
}