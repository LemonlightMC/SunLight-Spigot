package su.nightexpress.sunlight.moduleImpl.glow.config;

import su.nightexpress.nightcore.locale.LangContainer;
import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;

import static su.nightexpress.nightcore.util.Placeholders.PLAYER_DISPLAY_NAME;
import static su.nightexpress.nightcore.util.Placeholders.PLAYER_NAME;
import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;
import static su.nightexpress.sunlight.SLPlaceholders.*;

public class GlowLang implements LangContainer {

    public static final TextLocale COMMAND_GLOW_ROOT_DESC = LangEntry.builder("Command.Glow.Root.Desc").text("Glow commands.");
    public static final TextLocale COMMAND_GLOW_SET_DESC = LangEntry.builder("Command.Glow.Set.Desc").text("Set glow effect.");
    public static final TextLocale COMMAND_GLOW_CLEAR_DESC = LangEntry.builder("Command.Glow.Clear.Desc").text("Remove glow effect.");
    public static final TextLocale COMMAND_GLOW_LIST_DESC = LangEntry.builder("Command.Glow.List.Desc").text("List available glow effects.");
    public static final TextLocale COMMAND_GLOW_ON_DESC = LangEntry.builder("Command.Glow.On.Desc").text("Enable your glow.");
    public static final TextLocale COMMAND_GLOW_OFF_DESC = LangEntry.builder("Command.Glow.Off.Desc").text("Disable your glow.");
    public static final TextLocale COMMAND_GLOW_CREATE_DESC = LangEntry.builder("Command.Glow.Create.Desc").text("Create a custom glow effect.");
    public static final TextLocale COMMAND_GLOW_DELETE_DESC = LangEntry.builder("Command.Glow.Delete.Desc").text("Delete a custom glow effect.");
    public static final TextLocale COMMAND_GLOW_RENAME_DESC = LangEntry.builder("Command.Glow.Rename.Desc").text("Rename a custom glow effect.");
    public static final TextLocale COMMAND_GLOW_EXPORT_DESC = LangEntry.builder("Command.Glow.Export.Desc").text("Export a custom glow effect.");
    public static final TextLocale COMMAND_GLOW_IMPORT_DESC = LangEntry.builder("Command.Glow.Import.Desc").text("Import a custom glow effect.");

    public static final TextLocale MENU_TITLE = LangEntry.builder("Glow.Menu.Title").text("Glow");

    public static final MessageLocale COMMAND_GLOW_SET_DONE = LangEntry.builder("Command.Glow.Set.Done").chatMessage(
            GRAY.wrap("Your glow is now " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_SET_TARGET = LangEntry.builder("Command.Glow.Set.Target").chatMessage(
            GRAY.wrap("Set " + SOFT_YELLOW.wrap(PLAYER_NAME) + "'s glow to " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_SET_NOTIFY = LangEntry.builder("Command.Glow.Set.Notify").chatMessage(
            GRAY.wrap("Your glow was set to " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_CLEAR_DONE = LangEntry.builder("Command.Glow.Clear.Done").chatMessage(
            GRAY.wrap("Your glow has been removed."));

    public static final MessageLocale COMMAND_GLOW_CLEAR_TARGET = LangEntry.builder("Command.Glow.Clear.Target").chatMessage(
            GRAY.wrap("Removed " + SOFT_YELLOW.wrap(PLAYER_DISPLAY_NAME) + "'s glow."));

    public static final MessageLocale COMMAND_GLOW_CLEAR_NOTIFY = LangEntry.builder("Command.Glow.Clear.Notify").chatMessage(
            GRAY.wrap("Your glow has been removed."));

    public static final MessageLocale COMMAND_GLOW_LIST_TITLE = LangEntry.builder("Command.Glow.List.Title").chatMessage(
            GRAY.wrap("Available glow effects:"));

    public static final MessageLocale COMMAND_GLOW_LIST_ENTRY = LangEntry.builder("Command.Glow.List.Entry").chatMessage(
            SOFT_YELLOW.wrap("●") + GRAY.wrap(" " + GENERIC_NAME + " " + DARK_GRAY.wrap("(" + GENERIC_VALUE + ")")));

    public static final MessageLocale COMMAND_GLOW_ON_DONE = LangEntry.builder("Command.Glow.On.Done").chatMessage(
            GRAY.wrap("Your glow is now " + SOFT_YELLOW.wrap("enabled") + "."));

    public static final MessageLocale COMMAND_GLOW_ON_TARGET = LangEntry.builder("Command.Glow.On.Target").chatMessage(
            GRAY.wrap("Enabled " + SOFT_YELLOW.wrap(PLAYER_NAME) + "'s glow."));

    public static final MessageLocale COMMAND_GLOW_ON_NOTIFY = LangEntry.builder("Command.Glow.On.Notify").chatMessage(
            GRAY.wrap("Your glow was enabled."));

    public static final MessageLocale COMMAND_GLOW_OFF_DONE = LangEntry.builder("Command.Glow.Off.Done").chatMessage(
            GRAY.wrap("Your glow is now " + SOFT_YELLOW.wrap("disabled") + "."));

    public static final MessageLocale COMMAND_GLOW_OFF_TARGET = LangEntry.builder("Command.Glow.Off.Target").chatMessage(
            GRAY.wrap("Disabled " + SOFT_YELLOW.wrap(PLAYER_NAME) + "'s glow."));

    public static final MessageLocale COMMAND_GLOW_OFF_NOTIFY = LangEntry.builder("Command.Glow.Off.Notify").chatMessage(
            GRAY.wrap("Your glow was disabled."));

    public static final MessageLocale COMMAND_GLOW_ERROR_INVALID = LangEntry.builder("Command.Glow.Error.Invalid").chatMessage(
            SOFT_RED.wrap("Unknown glow effect: " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_ERROR_NO_ACCESS = LangEntry.builder("Command.Glow.Error.NoAccess").chatMessage(
            SOFT_RED.wrap("You don't have access to the " + SOFT_YELLOW.wrap(GENERIC_NAME) + " glow effect."));

    public static final MessageLocale COMMAND_GLOW_ERROR_NO_SELECTION = LangEntry.builder("Command.Glow.Error.NoSelection").chatMessage(
            SOFT_RED.wrap("You have no glow effect selected. Pick one with " + SOFT_YELLOW.wrap("/glow set <effect>") + " or in " + SOFT_YELLOW.wrap("/glow") + "."));

    public static final MessageLocale COMMAND_GLOW_ERROR_BAD_NAME = LangEntry.builder("Command.Glow.Error.BadName").chatMessage(
            SOFT_RED.wrap("Invalid name. Use " + SOFT_YELLOW.wrap("letters, numbers, spaces, _ or -") + ", up to " + SOFT_YELLOW.wrap("24") + " characters."));

    public static final MessageLocale COMMAND_GLOW_ERROR_EXISTS = LangEntry.builder("Command.Glow.Error.Exists").chatMessage(
            SOFT_RED.wrap("A custom glow effect with id " + SOFT_YELLOW.wrap(GENERIC_NAME) + " already exists."));

    public static final MessageLocale COMMAND_GLOW_ERROR_LIMIT = LangEntry.builder("Command.Glow.Error.Limit").chatMessage(
            SOFT_RED.wrap("You reached the custom glow effect limit (" + SOFT_YELLOW.wrap(GENERIC_VALUE) + ")."));

    public static final MessageLocale COMMAND_GLOW_ERROR_NOT_CUSTOM = LangEntry.builder("Command.Glow.Error.NotCustom").chatMessage(
            SOFT_RED.wrap("Custom glow effect not found: " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_ERROR_BAD_PHASE = LangEntry.builder("Command.Glow.Error.BadPhase").chatMessage(
            SOFT_RED.wrap("Invalid phase: " + SOFT_YELLOW.wrap(GENERIC_NAME) + ". Use " + SOFT_YELLOW.wrap("color@ticks") + ", e.g. " + SOFT_YELLOW.wrap("red@20") + "."));

    public static final MessageLocale COMMAND_GLOW_ERROR_TOO_MANY_PHASES = LangEntry.builder("Command.Glow.Error.TooManyPhases").chatMessage(
            SOFT_RED.wrap("Too many phases. Maximum is " + SOFT_YELLOW.wrap(GENERIC_VALUE) + "."));

    public static final MessageLocale COMMAND_GLOW_ERROR_BAD_IMPORT = LangEntry.builder("Command.Glow.Error.BadImport").chatMessage(
            SOFT_RED.wrap("Could not import that glow effect. Format: " + SOFT_YELLOW.wrap("<id>:<name>:<material>:<phases>") + "."));

    public static final MessageLocale COMMAND_GLOW_CREATED = LangEntry.builder("Command.Glow.Create.Done").chatMessage(
            GRAY.wrap("Created custom glow effect " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_DELETED = LangEntry.builder("Command.Glow.Delete.Done").chatMessage(
            GRAY.wrap("Deleted custom glow effect " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_RENAMED = LangEntry.builder("Command.Glow.Rename.Done").chatMessage(
            GRAY.wrap("Renamed custom glow effect " + SOFT_YELLOW.wrap(GENERIC_VALUE) + " to " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_EXPORTED = LangEntry.builder("Command.Glow.Export.Done").chatMessage(
            GRAY.wrap("Export for " + SOFT_YELLOW.wrap(GENERIC_NAME) + ": " + SOFT_YELLOW.wrap(GENERIC_VALUE)));

    public static final MessageLocale COMMAND_GLOW_IMPORTED = LangEntry.builder("Command.Glow.Import.Done").chatMessage(
            GRAY.wrap("Imported custom glow effect " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));

    public static final MessageLocale COMMAND_GLOW_MENU_SELECTED = LangEntry.builder("Command.Glow.Menu.Selected").chatMessage(
            GRAY.wrap("Selected glow effect " + SOFT_YELLOW.wrap(GENERIC_NAME) + "."));
}
