package su.nightexpress.sunlight.moduleImpl.ptp.config;

import org.bukkit.Sound;
import su.nightexpress.nightcore.locale.LangContainer;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.nightcore.locale.message.MessageData;
import su.nightexpress.sunlight.moduleImpl.ptp.command.PTPCommands;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;
import static su.nightexpress.sunlight.SLPlaceholders.*;

public class PTPLang implements LangContainer {

    public static final TextLocale COMMAND_INVITE_DESC          = LangEntry.builder("PTP.Command.Teleport.Invite.Desc").text("Ask a player to teleport to you.");
    public static final TextLocale COMMAND_REQUEST_DESC         = LangEntry.builder("PTP.Command.Teleport.Request.Desc").text("Request to teleport to a player.");
    public static final TextLocale COMMAND_ACCEPT_DESC          = LangEntry.builder("PTP.Command.Teleport.Accept.Desc").text("Accept a teleport request.");
    public static final TextLocale COMMAND_DECLINE_DESC         = LangEntry.builder("PTP.Command.Teleport.Decline.Desc").text("Decline a teleport request.");
    public static final TextLocale COMMAND_REQUESTS_TOGGLE_DESC = LangEntry.builder("PTP.Command.Requests.Toggle.Desc").text("Toggle teleport requests.");
    public static final TextLocale COMMAND_AUTO_ACCEPT_DESC     = LangEntry.builder("PTP.Command.AutoAccept.Desc").text("Toggle auto-accept for teleport requests.");
    public static final TextLocale COMMAND_CANCEL_DESC          = LangEntry.builder("PTP.Command.Cancel.Desc").text("Cancel an outgoing teleport request.");
    public static final TextLocale COMMAND_REQUESTS_LIST_DESC   = LangEntry.builder("PTP.Command.Requests.List.Desc").text("List pending teleport requests.");



    public static final MessageLocale REQUESTS_TOGGLE_FEEDBACK = LangEntry.builder("PTP.Command.Toggle.Target").chatMessage(
        GRAY.wrap("You have set " + ORANGE.wrap("Teleport Requests") + " to " + WHITE.wrap(GENERIC_STATE) + " for " + ORANGE.wrap(PLAYER_DISPLAY_NAME) + ".")
    );

    public static final MessageLocale REQUESTS_TOGGLE_NOTIFY = LangEntry.builder("PTP.Command.Toggle.Notify").chatMessage(
        GRAY.wrap("You have set " + ORANGE.wrap("Teleport Requests") + " to: " + WHITE.wrap(GENERIC_STATE) + ".")
    );

    public static final MessageLocale AUTO_ACCEPT_TOGGLE_NOTIFY = LangEntry.builder("PTP.Command.AutoAccept.Notify").chatMessage(
        GRAY.wrap("You have set " + ORANGE.wrap("Teleport Auto-Accept") + " to: " + WHITE.wrap(GENERIC_STATE) + ".")
    );


    public static final MessageLocale REQUEST_ACCEPT_DONE = LangEntry.builder("PTP.Request.Accept.Done").chatMessage(
        Sound.ENTITY_ENDERMAN_TELEPORT,
        GRAY.wrap("You accepted " + ORANGE.wrap(PLAYER_DISPLAY_NAME) + "'s teleport request!")
    );

    public static final MessageLocale REQUEST_ACCEPT_NOTIFY = LangEntry.builder("PTP.Request.Accept.Notify").chatMessage(
        Sound.ENTITY_ENDERMAN_TELEPORT,
        GRAY.wrap(ORANGE.wrap(PLAYER_DISPLAY_NAME) + " accepted your teleport request!")
    );

    public static final MessageLocale REQUEST_ACCEPT_NOTHING = LangEntry.builder("PTP.Request.Accept.Nothing").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("You don't have any active requests.")
    );


    public static final MessageLocale REQUEST_DECLINE_DONE = LangEntry.builder("PTP.Request.Decline.Done").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("You declined " + ORANGE.wrap(PLAYER_DISPLAY_NAME) + "'s teleport request.")
    );

    public static final MessageLocale REQUEST_DECLINE_NOTIFY = LangEntry.builder("PTP.Request.Decline.Notify").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap(ORANGE.wrap(PLAYER_DISPLAY_NAME) + " declines your teleport request.")
    );

    public static final MessageLocale REQUEST_DECLINE_NOTHING = LangEntry.builder("PTP.Request.Decline.Nothing").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("You don't have any active requests.")
    );


    public static final MessageLocale REQUEST_SEND_TARGET_AFK = LangEntry.builder("PTP.Request.Send.TargetAfk").chatMessage(
        GRAY.wrap(WHITE.wrap(PLAYER_DISPLAY_NAME) + " is AFK and may not respond."));

    public static final MessageLocale REQUEST_SEND_ERROR_COOLDOWN = LangEntry.builder("PTP.Request.Send.Error.Cooldown").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("You can send another request in " + ORANGE.wrap(GENERIC_TIME))
    );

    public static final MessageLocale REQUEST_SEND_ERROR_ALREADY_SENT = LangEntry.builder("PTP.Request.Send.Error.AlreadySent").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("You already sent a request to " + ORANGE.wrap(PLAYER_NAME) + ". Wait " + WHITE.wrap(GENERIC_TIME) + ".")
    );

    public static final MessageLocale REQUEST_SEND_ERROR_MAX_INCOMING = LangEntry.builder("PTP.Request.Send.Error.MaxIncoming").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap(ORANGE.wrap(PLAYER_NAME) + " already has too many pending requests.")
    );

    public static final MessageLocale REQUEST_SEND_ERROR_DISABLED = LangEntry.builder("PTP.Request.Send.Error.Disabled").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("You can't send teleport requests to " + ORANGE.wrap(PLAYER_NAME) + ".")
    );


    public static final MessageLocale INVITE_SENT = LangEntry.builder("PTP.Command.Teleport.Invite.Notify.Sender").chatMessage(
        Sound.ENTITY_ENDER_PEARL_THROW,
        GRAY.wrap("Sent summon request to " + ORANGE.wrap(PLAYER_DISPLAY_NAME) + ".")
    );

    public static final MessageLocale INVITE_NOTIFY = LangEntry.builder("PTP.Command.Teleport.Invite.Notify.Target").message(
        MessageData.chat().usePrefix(false).sound(Sound.ENTITY_ENDER_PEARL_THROW).build(),
        " ",
        ORANGE.wrap(BOLD.wrap("Teleport Invite:")),
        " ",
        ORANGE.wrap("Player " + ORANGE.wrap(PLAYER_DISPLAY_NAME) + " wants summon you to them."),
        ORANGE.wrap("Type " + ORANGE.wrap("/" + PTPCommands.ACCEPT_NAME + " " + PLAYER_NAME) + " to accept and be summoned."),
        ORANGE.wrap("or " + ORANGE.wrap("/" + PTPCommands.DECLINE_NAME + " " + PLAYER_NAME) + " to decline."),
        " ",
        ORANGE.wrap(" ".repeat(12)
            + SHOW_TEXT.with(GRAY.wrap("Click to be summoned by " + GREEN.wrap(PLAYER_DISPLAY_NAME))).wrap(RUN_COMMAND.with("/" + PTPCommands.ACCEPT_NAME + " " + PLAYER_NAME).wrap(ORANGE.wrap(BOLD.wrap("[Accept]"))))
            + " ".repeat(6)
            + SHOW_TEXT.with(GRAY.wrap("Click to deny summoning by " + RED.wrap(PLAYER_DISPLAY_NAME))).wrap(RUN_COMMAND.with("/" + PTPCommands.DECLINE_NAME + " " + PLAYER_NAME).wrap(ORANGE.wrap(BOLD.wrap("[Decline]"))))
        ),
        " "
    );

    public static final MessageLocale REQUEST_SENT = LangEntry.builder("PTP.Request.Sent").chatMessage(
        Sound.ENTITY_ENDER_PEARL_THROW,
        GRAY.wrap("Sent teleport request to " + ORANGE.wrap(PLAYER_DISPLAY_NAME) + ".")
    );

    public static final MessageLocale REQUEST_CANCEL_NOTHING = LangEntry.builder("PTP.Request.Cancel.Nothing").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("You don't have any outgoing requests.")
    );

    public static final MessageLocale REQUEST_CANCEL_DONE = LangEntry.builder("PTP.Request.Cancel.Done").chatMessage(
        Sound.UI_BUTTON_CLICK,
        GRAY.wrap("You cancelled your teleport request to " + ORANGE.wrap(GENERIC_TARGET) + ".")
    );

    public static final MessageLocale REQUEST_CANCEL_NOTIFY = LangEntry.builder("PTP.Request.Cancel.Notify").chatMessage(
        Sound.UI_BUTTON_CLICK,
        GRAY.wrap(ORANGE.wrap(PLAYER_DISPLAY_NAME) + " cancelled their teleport request.")
    );

    public static final MessageLocale REQUEST_EXPIRED_SENDER = LangEntry.builder("PTP.Request.Expired.Sender").chatMessage(
        GRAY.wrap("Your teleport request to " + ORANGE.wrap(GENERIC_TARGET) + " expired.")
    );

    public static final MessageLocale REQUEST_EXPIRED_TARGET = LangEntry.builder("PTP.Request.Expired.Target").chatMessage(
        GRAY.wrap("Teleport request from " + ORANGE.wrap(GENERIC_TARGET) + " expired.")
    );

    public static final MessageLocale REQUEST_ERROR_UNSAFE = LangEntry.builder("PTP.Request.Error.Unsafe").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("Teleport denied: " + ORANGE.wrap(GENERIC_MESSAGE))
    );

    public static final MessageLocale REQUEST_ERROR_CROSS_WORLD = LangEntry.builder("PTP.Request.Error.CrossWorld").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("Teleport requests are not allowed across worlds.")
    );

    public static final MessageLocale REQUEST_ERROR_WORLD_BLOCKED = LangEntry.builder("PTP.Request.Error.WorldBlocked").chatMessage(
        Sound.ENTITY_VILLAGER_NO,
        GRAY.wrap("Teleport requests are not allowed in this world.")
    );

    public static final MessageLocale REQUEST_LIST_EMPTY = LangEntry.builder("PTP.Request.List.Empty").chatMessage(
        GRAY.wrap("You don't have any pending teleport requests.")
    );

    public static final MessageLocale REQUEST_LIST_INCOMING_HEADER = LangEntry.builder("PTP.Request.List.Incoming.Header").chatMessage(
        ORANGE.wrap("Incoming requests: ") + WHITE.wrap(GENERIC_AMOUNT)
    );

    public static final MessageLocale REQUEST_LIST_INCOMING_ENTRY = LangEntry.builder("PTP.Request.List.Incoming.Entry").chatMessage(
        GRAY.wrap(" - " + ORANGE.wrap(GENERIC_TARGET) + " (" + WHITE.wrap(GENERIC_TYPE) + ", " + WHITE.wrap(GENERIC_TIME) + ")")
    );

    public static final MessageLocale REQUEST_LIST_OUTGOING_HEADER = LangEntry.builder("PTP.Request.List.Outgoing.Header").chatMessage(
        ORANGE.wrap("Outgoing requests: ") + WHITE.wrap(GENERIC_AMOUNT)
    );

    public static final MessageLocale REQUEST_LIST_OUTGOING_ENTRY = LangEntry.builder("PTP.Request.List.Outgoing.Entry").chatMessage(
        GRAY.wrap(" - " + ORANGE.wrap(GENERIC_TARGET) + " (" + WHITE.wrap(GENERIC_TYPE) + ", " + WHITE.wrap(GENERIC_TIME) + ")")
    );

    public static final MessageLocale REQUEST_NOTIFY = LangEntry.builder("PTP.Request.Notify").message(
        MessageData.chat().usePrefix(false).sound(Sound.ENTITY_ENDER_PEARL_THROW).build(),
        " ",
        ORANGE.wrap(BOLD.wrap("Teleport Request:")),
        " ",
        ORANGE.wrap("Player " + ORANGE.wrap(PLAYER_DISPLAY_NAME) + " wants teleport to you."),
        ORANGE.wrap("Type " + ORANGE.wrap("/" + PTPCommands.ACCEPT_NAME + " " + PLAYER_NAME) + " to accept and summon him."),
        ORANGE.wrap("or " + ORANGE.wrap("/" + PTPCommands.DECLINE_NAME + " " + PLAYER_NAME) + " to decline."),
        " ",
        ORANGE.wrap(" ".repeat(12)
            + SHOW_TEXT.with(GRAY.wrap("Click to teleport " + GREEN.wrap(PLAYER_DISPLAY_NAME))).wrap(RUN_COMMAND.with("/" + PTPCommands.ACCEPT_NAME + " " + PLAYER_NAME).wrap(ORANGE.wrap(BOLD.wrap("[Accept]"))))
            + " ".repeat(6)
            + SHOW_TEXT.with(GRAY.wrap("Click to deny " + RED.wrap(PLAYER_DISPLAY_NAME) + " teleport.")).wrap(RUN_COMMAND.with("/" + PTPCommands.DECLINE_NAME + " " + PLAYER_NAME).wrap(ORANGE.wrap(BOLD.wrap("[Decline]"))))
        ),
        " "
    );
}
