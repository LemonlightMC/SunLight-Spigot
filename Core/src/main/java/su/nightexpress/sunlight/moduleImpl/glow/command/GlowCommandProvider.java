package su.nightexpress.sunlight.moduleImpl.glow.command;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.nightcore.util.placeholder.CommonPlaceholders;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.glow.GlowModule;
import su.nightexpress.sunlight.moduleImpl.glow.config.GlowLang;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowEffect;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowHandler;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowPhase;
import su.nightexpress.sunlight.utils.Utils;

import java.util.*;
import java.util.Locale;
import java.util.stream.Collectors;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.GRAY;

public class GlowCommandProvider extends CommandProvider<GlowModule> {

    private static final String PERM_ROOT = "sunlight.glow.command.glow.root";
    private static final String PERM_SET = "sunlight.glow.command.glow.set";
    private static final String PERM_CLEAR = "sunlight.glow.command.glow.clear";
    private static final String PERM_LIST = "sunlight.glow.command.glow.list";
    private static final String PERM_ON = "sunlight.glow.command.glow.on";
    private static final String PERM_OFF = "sunlight.glow.command.glow.off";
    private static final String PERM_CREATE = "sunlight.glow.command.glow.create";
    private static final String PERM_DELETE = "sunlight.glow.command.glow.delete";
    private static final String PERM_RENAME = "sunlight.glow.command.glow.rename";
    private static final String PERM_EXPORT = "sunlight.glow.command.glow.export";
    private static final String PERM_IMPORT = "sunlight.glow.command.glow.import";

    public GlowCommandProvider(GlowModule module) {
        super(module, "glow");
    }

    @Override
    public void setup() {
        register(new CommandAPICommand("glow")
                .withFullDescription(GlowLang.COMMAND_GLOW_ROOT_DESC.text())
                .withPermission(PERM_ROOT)
                .withSubcommands(
                        this.setSubcommand(),
                        this.clearSubcommand(),
                        this.listSubcommand(),
                        this.onSubcommand(),
                        this.offSubcommand(),
                        this.createSubcommand(),
                        this.deleteSubcommand(),
                        this.renameSubcommand(),
                        this.exportSubcommand(),
                        this.importSubcommand()
                )
                .executes((sender, arguments) -> {
                    if (!(sender instanceof Player player)) {
                        this.module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                        return 1;
                    }
                    this.module.openGlowMenu(player);
                    return 1;
                }));

        register(new CommandAPICommand("glowlist")
                .withFullDescription(GlowLang.COMMAND_GLOW_LIST_DESC.text())
                .withPermission(PERM_LIST)
                .executes(this::listGlows));

        register(new CommandAPICommand("glow-on")
                .withFullDescription(GlowLang.COMMAND_GLOW_ON_DESC.text())
                .withPermission(PERM_ON)
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .executes(this::glowOn));

        register(new CommandAPICommand("glow-off")
                .withFullDescription(GlowLang.COMMAND_GLOW_OFF_DESC.text())
                .withPermission(PERM_OFF)
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .executes(this::glowOff));
    }

    private CommandAPICommand setSubcommand() {
        return new CommandAPICommand("set")
                .withAliases("color")
                .withFullDescription(GlowLang.COMMAND_GLOW_SET_DESC.text())
                .withPermission(PERM_SET)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.NAME,
                        info -> this.effectSuggestions(info.sender())))
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .executes(this::setGlow);
    }

    private CommandAPICommand clearSubcommand() {
        return new CommandAPICommand("clear")
                .withFullDescription(GlowLang.COMMAND_GLOW_CLEAR_DESC.text())
                .withPermission(PERM_CLEAR)
                .withAliases("unglow")
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .executes(this::clearGlow);
    }

    private CommandAPICommand listSubcommand() {
        return new CommandAPICommand("list")
                .withFullDescription(GlowLang.COMMAND_GLOW_LIST_DESC.text())
                .withPermission(PERM_LIST)
                .executes(this::listGlows);
    }

    private CommandAPICommand onSubcommand() {
        return new CommandAPICommand("on")
                .withFullDescription(GlowLang.COMMAND_GLOW_ON_DESC.text())
                .withPermission(PERM_ON)
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .executes(this::glowOn);
    }

    private CommandAPICommand offSubcommand() {
        return new CommandAPICommand("off")
                .withFullDescription(GlowLang.COMMAND_GLOW_OFF_DESC.text())
                .withPermission(PERM_OFF)
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .executes(this::glowOff);
    }

    private CommandAPICommand createSubcommand() {
        return new CommandAPICommand("create")
                .withFullDescription(GlowLang.COMMAND_GLOW_CREATE_DESC.text())
                .withPermission(PERM_CREATE)
                .withRequirement(sender -> sender instanceof Player)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.NAME, info -> List.of()))
                .withArguments(new GreedyStringArgument("phases"))
                .executes(this::createEffect);
    }

    private CommandAPICommand deleteSubcommand() {
        return new CommandAPICommand("delete")
                .withFullDescription(GlowLang.COMMAND_GLOW_DELETE_DESC.text())
                .withPermission(PERM_DELETE)
                .withRequirement(sender -> sender instanceof Player)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.NAME,
                        info -> this.customEffectSuggestions(info.sender())))
                .executes(this::deleteEffect);
    }

    private CommandAPICommand renameSubcommand() {
        return new CommandAPICommand("rename")
                .withFullDescription(GlowLang.COMMAND_GLOW_RENAME_DESC.text())
                .withPermission(PERM_RENAME)
                .withRequirement(sender -> sender instanceof Player)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.NAME,
                        info -> this.customEffectSuggestions(info.sender())))
                .withArguments(new GreedyStringArgument("newName"))
                .executes(this::renameEffect);
    }

    private CommandAPICommand exportSubcommand() {
        return new CommandAPICommand("export")
                .withFullDescription(GlowLang.COMMAND_GLOW_EXPORT_DESC.text())
                .withPermission(PERM_EXPORT)
                .withRequirement(sender -> sender instanceof Player)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.NAME,
                        info -> this.customEffectSuggestions(info.sender())))
                .executes(this::exportEffect);
    }

    private CommandAPICommand importSubcommand() {
        return new CommandAPICommand("import")
                .withFullDescription(GlowLang.COMMAND_GLOW_IMPORT_DESC.text())
                .withPermission(PERM_IMPORT)
                .withRequirement(sender -> sender instanceof Player)
                .withArguments(new GreedyStringArgument("data"))
                .executes(this::importEffect);
    }

    private Collection<String> effectSuggestions(CommandSender sender) {
        final LinkedHashSet<String> values = new LinkedHashSet<>(this.module.settings().getDefaultEffectsKeys());
        if (sender instanceof Player player) {
            values.addAll(this.module.handler().getCustomEffects(player).keySet());
        }
        return values.stream().sorted().toList();
    }

    private Collection<String> customEffectSuggestions(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        return this.module.handler().getCustomEffects(player).keySet().stream().sorted().toList();
    }

    private boolean hasEffectAccess(CommandSender sender, String effectId) {
        if (sender.hasPermission("sunlight.glow.bypass.color")) {
            return true;
        }
        final String id = Utils.lowercase(effectId);
        return sender.hasPermission("sunlight.glow.color.*")
                || sender.hasPermission("sunlight.glow.color." + id)
                || sender.hasPermission("sunlight.glow.effect.*")
                || sender.hasPermission("sunlight.glow.effect." + id);
    }

    private int setGlow(CommandSender sender, CommandArguments arguments) {
        final String input = Utils.lowercase(arguments.getUnchecked(CommandArgumentConstants.NAME));
        final Player source = sender instanceof Player p ? p : null;
        GlowEffect effect = source != null ? this.module.handler().getEffect(source, input) : this.module.handler().getDefaultEffect(input);
        if (effect == null) {
            effect = this.resolveSingleColorEffect(input);
        }
        if (effect == null) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_INVALID, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, () -> input));
            return 0;
        }

        final GlowEffect selected = effect;
        if (!this.hasEffectAccess(sender, selected.id())) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_NO_ACCESS, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, selected::name));
            return 0;
        }

        final CommandArgumentConstants.Target target = CommandArgumentConstants.target(this.module, sender, arguments, PERM_SET + ".others");
        if (target == null) {
            return 0;
        }

        return target.runAs(this.module, sender, (user, targetPlayer) -> {
            this.module.handler().selectEffect(targetPlayer, selected, true);

            if (sender != targetPlayer) {
                this.module.sendPrefixed(GlowLang.COMMAND_GLOW_SET_TARGET, sender, replacer -> replacer
                        .with(SLPlaceholders.GENERIC_NAME, selected::name)
                        .with(SLPlaceholders.PLAYER_NAME, user::getName));
            }

            if (!target.silent()) {
                if (sender == targetPlayer) {
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_SET_DONE, targetPlayer,
                            replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, selected::name));
                } else {
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_SET_NOTIFY, targetPlayer,
                            replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, selected::name));
                }
            }
        });
    }

    private GlowEffect resolveSingleColorEffect(String input) {
        final NamedTextColor color = GlowEffect.parseColor(input);
        if (color == null) {
            return null;
        }
        final String id = color.toString().toLowerCase(Locale.ROOT);
        return new GlowEffect(id, "<" + id + ">" + id, color);
    }

    private int clearGlow(CommandSender sender, CommandArguments arguments) {
        final CommandArgumentConstants.Target target = CommandArgumentConstants.target(this.module, sender, arguments, PERM_CLEAR + ".others");
        if (target == null) {
            return 0;
        }

        return target.runAs(this.module, sender, (user, targetPlayer) -> {
            this.module.handler().clearSelection(targetPlayer);

            if (sender != targetPlayer) {
                this.module.sendPrefixed(GlowLang.COMMAND_GLOW_CLEAR_TARGET, sender,
                        replacer -> replacer.with(CommonPlaceholders.PLAYER.resolver(targetPlayer)));
            }

            if (!target.silent()) {
                if (sender == targetPlayer) {
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_CLEAR_DONE, targetPlayer);
                } else {
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_CLEAR_NOTIFY, targetPlayer);
                }
            }
        });
    }

    private int listGlows(CommandSender sender, CommandArguments arguments) {
        this.module.sendPrefixed(GlowLang.COMMAND_GLOW_LIST_TITLE, sender);

        final List<GlowEffect> defaults = this.module.settings().getDefaultEffects().values().stream()
                .sorted(Comparator.comparing(GlowEffect::id))
                .toList();
        for (GlowEffect effect : defaults) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_LIST_ENTRY, sender, replacer -> replacer
                    .with(SLPlaceholders.GENERIC_NAME, effect::name)
                    .with(SLPlaceholders.GENERIC_VALUE, effect::id));
        }

        if (sender instanceof Player player) {
            final List<GlowEffect> custom = this.module.handler().getCustomEffects(player).values().stream()
                    .sorted(Comparator.comparing(GlowEffect::id))
                    .toList();
            for (GlowEffect effect : custom) {
                this.module.sendPrefixed(GlowLang.COMMAND_GLOW_LIST_ENTRY, sender, replacer -> replacer
                        .with(SLPlaceholders.GENERIC_NAME, () -> effect.name() + GRAY.wrap(" (custom)"))
                        .with(SLPlaceholders.GENERIC_VALUE, effect::id));
            }
        }
        return 1;
    }

    private int glowOn(CommandSender sender, CommandArguments arguments) {
        final CommandArgumentConstants.Target target = CommandArgumentConstants.target(this.module, sender, arguments, PERM_ON + ".others");
        if (target == null) {
            return 0;
        }

        return target.runAs(this.module, sender, (user, targetPlayer) -> {
            if (!this.module.handler().setEnabled(targetPlayer, true)) {
                this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_NO_SELECTION, sender);
                return;
            }

            if (sender != targetPlayer) {
                this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ON_TARGET, sender,
                        replacer -> replacer.with(SLPlaceholders.PLAYER_NAME, user::getName));
            }

            if (!target.silent()) {
                if (sender == targetPlayer) {
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ON_DONE, targetPlayer);
                } else {
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ON_NOTIFY, targetPlayer);
                }
            }
        });
    }

    private int glowOff(CommandSender sender, CommandArguments arguments) {
        final CommandArgumentConstants.Target target = CommandArgumentConstants.target(this.module, sender, arguments, PERM_OFF + ".others");
        if (target == null) {
            return 0;
        }

        return target.runAs(this.module, sender, (user, targetPlayer) -> {
            this.module.handler().setEnabled(targetPlayer, false);

            if (sender != targetPlayer) {
                this.module.sendPrefixed(GlowLang.COMMAND_GLOW_OFF_TARGET, sender,
                        replacer -> replacer.with(SLPlaceholders.PLAYER_NAME, user::getName));
            }

            if (!target.silent()) {
                if (sender == targetPlayer) {
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_OFF_DONE, targetPlayer);
                } else {
                    this.module.sendPrefixed(GlowLang.COMMAND_GLOW_OFF_NOTIFY, targetPlayer);
                }
            }
        });
    }

    private int createEffect(CommandSender sender, CommandArguments arguments) {
        final Player player = (Player) sender;
        final String idRaw = arguments.getUnchecked(CommandArgumentConstants.NAME);
        final String id = Utils.lowercase(idRaw);

        if (!this.module.handler().isValidEffectId(id)) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_BAD_NAME, sender);
            return 0;
        }
        if (this.module.handler().getCustomEffect(player, id) != null) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_EXISTS, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, () -> id));
            return 0;
        }
        if (!this.module.handler().canCreateCustomEffect(player)) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_LIMIT, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_VALUE, () -> String.valueOf(GlowHandler.MAX_CUSTOM_EFFECTS)));
            return 0;
        }

        final String phasesRaw = arguments.getUnchecked("phases");
        final List<GlowPhase> phases = this.parsePhases(phasesRaw);
        if (phases == null || phases.isEmpty()) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_BAD_PHASE, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, () -> phasesRaw));
            return 0;
        }
        if (phases.size() > GlowHandler.MAX_PHASES) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_TOO_MANY_PHASES, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_VALUE, () -> String.valueOf(GlowHandler.MAX_PHASES)));
            return 0;
        }

        final GlowEffect effect = new GlowEffect(id, id, (Material) null, phases);
        this.module.handler().saveCustomEffect(player, effect);
        this.module.sendPrefixed(GlowLang.COMMAND_GLOW_CREATED, sender,
                replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, effect::name));
        return 1;
    }

    private int deleteEffect(CommandSender sender, CommandArguments arguments) {
        final Player player = (Player) sender;
        final String id = Utils.lowercase(arguments.getUnchecked(CommandArgumentConstants.NAME));
        final GlowEffect effect = this.module.handler().getCustomEffect(player, id);
        if (effect == null) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_NOT_CUSTOM, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, () -> id));
            return 0;
        }

        this.module.handler().deleteCustomEffect(player, id);
        this.module.sendPrefixed(GlowLang.COMMAND_GLOW_DELETED, sender,
                replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, effect::name));
        return 1;
    }

    private int renameEffect(CommandSender sender, CommandArguments arguments) {
        final Player player = (Player) sender;
        final String id = Utils.lowercase(arguments.getUnchecked(CommandArgumentConstants.NAME));
        final GlowEffect effect = this.module.handler().getCustomEffect(player, id);
        if (effect == null) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_NOT_CUSTOM, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, () -> id));
            return 0;
        }

        final String newName = arguments.getUnchecked("newName");
        if (!this.module.handler().isValidName(newName)) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_BAD_NAME, sender);
            return 0;
        }

        final String oldName = effect.name();
        effect.setName(newName);
        this.module.handler().saveCustomEffect(player, effect);
        this.module.sendPrefixed(GlowLang.COMMAND_GLOW_RENAMED, sender, replacer -> replacer
                .with(SLPlaceholders.GENERIC_NAME, effect::name)
                .with(SLPlaceholders.GENERIC_VALUE, () -> oldName));
        return 1;
    }

    private int exportEffect(CommandSender sender, CommandArguments arguments) {
        final Player player = (Player) sender;
        final String id = Utils.lowercase(arguments.getUnchecked(CommandArgumentConstants.NAME));
        final GlowEffect effect = this.module.handler().getCustomEffect(player, id);
        if (effect == null) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_NOT_CUSTOM, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, () -> id));
            return 0;
        }

        final String payload = effect.id() + ":" + effect.name() + ":" + (effect.material() == null ? "" : effect.material().name()) + ":" + effect.encodePhases();
        this.module.sendPrefixed(GlowLang.COMMAND_GLOW_EXPORTED, sender, replacer -> replacer
                .with(SLPlaceholders.GENERIC_NAME, effect::name)
                .with(SLPlaceholders.GENERIC_VALUE, () -> payload));
        return 1;
    }

    private int importEffect(CommandSender sender, CommandArguments arguments) {
        final Player player = (Player) sender;
        final String data = arguments.getUnchecked("data");
        final String[] parts = data.trim().split(":", 4);
        if (parts.length < 4) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_BAD_IMPORT, sender);
            return 0;
        }

        final String id = Utils.lowercase(parts[0]);
        final String name = parts[1];
        final String materialName = parts[2];
        final String phasesRaw = parts[3];

        if (!this.module.handler().isValidEffectId(id) || !this.module.handler().isValidName(name)) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_BAD_NAME, sender);
            return 0;
        }
        if (this.module.handler().getCustomEffect(player, id) != null) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_EXISTS, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, () -> id));
            return 0;
        }
        if (!this.module.handler().canCreateCustomEffect(player)) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_LIMIT, sender,
                    replacer -> replacer.with(SLPlaceholders.GENERIC_VALUE, () -> String.valueOf(GlowHandler.MAX_CUSTOM_EFFECTS)));
            return 0;
        }

        final List<GlowPhase> phases = this.parsePhases(phasesRaw);
        if (phases == null || phases.isEmpty() || phases.size() > GlowHandler.MAX_PHASES) {
            this.module.sendPrefixed(GlowLang.COMMAND_GLOW_ERROR_BAD_IMPORT, sender);
            return 0;
        }

        final Material material = materialName == null || materialName.isBlank() ? null : Material.matchMaterial(materialName.trim());
        final GlowEffect effect = new GlowEffect(id, name, material, phases);
        this.module.handler().saveCustomEffect(player, effect);
        this.module.sendPrefixed(GlowLang.COMMAND_GLOW_IMPORTED, sender,
                replacer -> replacer.with(SLPlaceholders.GENERIC_NAME, effect::name));
        return 1;
    }

    private List<GlowPhase> parsePhases(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        final String normalized = raw.trim().replace(';', ',');
        final List<GlowPhase> phases = new ArrayList<>();
        for (String token : normalized.split(",")) {
            final String t = token.trim();
            if (t.isEmpty()) {
                continue;
            }
            final GlowPhase phase = GlowPhase.parse(t);
            if (phase == null) {
                return null;
            }
            phases.add(phase);
        }
        return phases;
    }
}
