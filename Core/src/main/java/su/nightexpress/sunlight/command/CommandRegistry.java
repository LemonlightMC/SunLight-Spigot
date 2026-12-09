package su.nightexpress.sunlight.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.entity.Player;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import dev.jorel.commandapi.CommandAPI;
import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.CommandAPIExecutor;
import dev.jorel.commandapi.CommandPermission;
import dev.jorel.commandapi.commandsenders.AbstractCommandSender;
import dev.jorel.commandapi.executors.ExecutionInfo;
import dev.jorel.commandapi.executors.NormalExecutor;
import dev.jorel.commandapi.executors.ResultingExecutor;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.integration.currency.EconomyBridge;
import su.nightexpress.nightcore.manager.SimpleManager;
import su.nightexpress.nightcore.util.CommandUtil;
import su.nightexpress.nightcore.util.time.TimeFormatType;
import su.nightexpress.nightcore.util.time.TimeFormats;
import su.nightexpress.sunlight.SLPlaceholders;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.config.Lang;
import su.nightexpress.sunlight.user.SunUser;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.sunlight.utils.EconomyUtils;
import su.nightexpress.sunlight.utils.PermissionUtils;
import su.nightexpress.sunlight.utils.TimeUtil;

public class CommandRegistry extends SimpleManager<SunLightPlugin> {
    private static final int SUCCESS = 1;
    private static final int FAILURE = 0;
    private static final String[] EMPTY = new String[0];

    private final CommandSettings settings;

    private final List<AbstractCommandProvider> providers;
    private final Map<String, CommandAPICommand> commands;

    public CommandRegistry(final SunLightPlugin plugin) {
        super(plugin);
        this.settings = new CommandSettings();
        this.providers = new ArrayList<>();
        this.commands = new HashMap<>();
    }

    @Override
    protected void onLoad() {
        this.settings.load(this.plugin.getConfig());

        for (final AbstractCommandProvider provider : providers) {
            if (provider == null) {
                continue;
            }
            final FileConfig config = FileConfig.load(this.plugin.getDataFolder() + "/commands/",
                    FileConfig.withExtension(provider.id()));

            this.plugin.injectLang(provider);
            provider.setup();

            for (final CommandAPICommand cmd : provider.commands()) {
                if (cmd == null) {
                    continue;
                }
                this.register(this.buildCommand(provider, cmd, config));
            }

            config.saveChanges();
        }
    }

    public void addProvider(final AbstractCommandProvider provider) {
        if (provider == null) {
            throw new IllegalArgumentException("Command Provider cant be null");
        }
        for (final AbstractCommandProvider entry : this.providers) {
            if (provider.id.equals(entry.id())) {
                throw new IllegalStateException("Command Provider '" + provider.id + "' has already been registered");
            }
        }
        this.providers.add(provider);
    }

    @Override
    protected void onShutdown() {
        this.commands.forEach((id, cmd) -> {
            try {
                CommandAPI.unregister(id, true);
            } catch (Exception | NoClassDefFoundError ignored) {
                // CommandAPI may already be shut down during reload/disable.
            }
        });
        this.commands.clear();
        this.providers.clear();
    }

    private CommandAPICommand buildCommand(final AbstractCommandProvider provider, final CommandAPICommand command,
            final FileConfig config) {

        final String nodeId = command.getName();
        final String[] defaultAliases = safeAliases(command.getAliases());

        if (!config.contains(nodeId)) {
            config.set(nodeId + ".enabled", true);
            config.setStringArray(nodeId + ".aliases", defaultAliases);
            config.set(nodeId + ".cooldown", 0);
            config.set(nodeId + ".cost", 0);
        } else if (!config.getBoolean(nodeId + ".enabled", true)) {
            return null;
        }

        String[] aliases = readAliases(config, nodeId + ".aliases");
        if (aliases.length == 0) {
            aliases = defaultAliases;
        }
        if (aliases.length != 0) {
            command.withAliases(aliases);
        }
        config.setStringArray(nodeId + ".aliases", aliases);

        final List<CommandAPICommand> subCmds = command.getSubcommands();
        if (subCmds != null && !subCmds.isEmpty()) {
            final List<CommandAPICommand> builtSubs = new ArrayList<>(subCmds.size());
            for (final CommandAPICommand subCmd : subCmds) {
                final CommandAPICommand built = this.buildCommand(provider, subCmd, config);
                if (built != null) {
                    builtSubs.add(built);
                }
            }
            command.setSubcommands(builtSubs);
        }

        CommandPermission permission = command.getPermission();
        if (permission != null || permission == CommandPermission.NONE) {
            command.withPermission(CommandPermission.NONE);
        }

        final CommandAPIExecutor<CommandSender, AbstractCommandSender<? extends CommandSender>> original = command
                .getExecutor();
        if (original == null || !original.hasAnyExecutors()) {
            return command;
        }
        command.setExecutor(new GuardedExecutor(
                original, this.settings, provider, nodeId,
                permission,
                config.getInt(nodeId + ".cooldown", 0),
                config.getDouble(nodeId + ".cost", 0)));
        return command;
    }

    private void register(final CommandAPICommand command) {
        if (command == null) {
            return;
        }

        final String name = command.getName();
        final String[] aliases = safeAliases(command.getAliases());

        for (final String alias : aliases) {
            this.unregisterConflict(alias);
        }
        this.unregisterConflict(name);

        try {
            command.register("sunlight");
        } catch (final Exception e) {
            this.plugin.warn("Failed to register command '/%s': %s".formatted(name, e.getMessage()));
            e.printStackTrace();
            return;
        }

        final CommandAPICommand previous = this.commands.put(name, command);
        if (previous != null) {
            this.plugin.warn("Command '/%s' is declared more than once; the last declaration wins."
                    .formatted(name));
        }
    }

    private String[] readAliases(final FileConfig config, final String path) {
        final Object raw = config.get(path, EMPTY);

        final Stream<String> aliases;
        if (raw instanceof final List<?> list) {
            aliases = list.stream().map(entry -> entry == null ? "" : entry.toString());
        } else if (raw instanceof final String string) {
            String cleaned = string.trim();
            if (cleaned.startsWith("[") && cleaned.endsWith("]") && cleaned.length() >= 2) {
                cleaned = cleaned.substring(1, cleaned.length() - 1);
            }
            aliases = Arrays.stream(cleaned.split(","));
        } else {
            return EMPTY;
        }
        return aliases.filter(alias -> alias != null && !alias.isBlank())
                .map(String::trim)
                .filter(alias -> !isListArtifact(alias))
                .toArray(String[]::new);
    }

    private static boolean isListArtifact(final String alias) {
        return alias.equals("[]") || alias.equals("[") || alias.equals("]");
    }

    private static String[] safeAliases(final String[] aliases) {
        if (aliases == null || aliases.length == 0) {
            return EMPTY;
        }
        return Arrays.stream(aliases)
                .filter(alias -> alias != null && !alias.isBlank())
                .map(String::trim)
                .filter(alias -> !isListArtifact(alias))
                .toArray(String[]::new);
    }

    /**
     * Drops plain conflicting commands that would otherwise shadow SunLight's
     * alternative. Namespaced entries (for example {@code minecraft:tp}) are
     * preserved.
     */
    private void unregisterConflict(final String alias) {
        if (alias == null || alias.isBlank() || alias.contains(":")) {
            return;
        }

        CommandUtil.getCommand(alias).ifPresent(other -> {
            // Never unregister explicitly namespaced command objects.
            if (other.getName().contains(":") || other.getLabel().contains(":")) {
                return;
            }

            final String owner = getCommandOwner(other);
            // Skip our own commands, e.g. on a reload.
            if (owner == null || owner.equalsIgnoreCase(this.plugin.getName())) {
                return;
            }
            try {
                CommandAPI.unregister(alias, false);
                this.plugin.info("Unregistered conflicting '%s' (%s) command in favor of SunLight's alternative."
                        .formatted(alias, owner));
            } catch (final Exception ignored) {
                this.plugin
                        .warn("Could not unregister conflicting command '%s' (%s) in favor of SunLight's alternative."
                                .formatted(alias, owner));
            }
        });
    }

    private static String getCommandOwner(final Command command) {
        if (command instanceof final PluginIdentifiableCommand identifiable) {
            return identifiable.getPlugin().getName();
        }
        final String simple = command.getClass().getSimpleName();
        return simple.isBlank() ? command.getClass().getName() : simple;
    }

    private static final class GuardedExecutor
            extends CommandAPIExecutor<CommandSender, AbstractCommandSender<? extends CommandSender>> {

        private final CommandAPIExecutor<CommandSender, AbstractCommandSender<? extends CommandSender>> delegate;
        private final CommandSettings settings;
        private final CommandKey key;
        private final AbstractCommandProvider provider;
        private final String bypassNode;
        private final CommandPermission permission;
        private final int cooldown;
        private final double cost;

        private GuardedExecutor(
                final CommandAPIExecutor<CommandSender, AbstractCommandSender<? extends CommandSender>> delegate,
                final CommandSettings settings,
                final AbstractCommandProvider provider, final String nodeId,
                final CommandPermission permission, final int cooldown,
                final double cost) {
            this.delegate = delegate;
            this.settings = settings;
            this.key = new CommandKey(provider.id, nodeId);
            this.provider = provider;
            final String namespace = provider.permissionNamespace();
            this.bypassNode = namespace == null ? null : "sunlight." + namespace;
            this.permission = permission;
            this.cooldown = cooldown;
            this.cost = cost;
        }

        @Override
        public int execute(final ExecutionInfo<CommandSender, AbstractCommandSender<? extends CommandSender>> info)
                throws CommandSyntaxException {
            final Player player = info.sender() instanceof final Player p ? p : null;
            if (!this.check(info, player)) {
                return FAILURE;
            }

            final int result = this.delegate.execute(info);
            if (result < SUCCESS) {
                return FAILURE;
            }

            this.settle(info, player);
            return SUCCESS;
        }

        @Override
        public void addNormalExecutor(final NormalExecutor<?, ?> executor) {
            delegate.addNormalExecutor(executor);
        }

        @Override
        public void addResultingExecutor(final ResultingExecutor<?, ?> executor) {
            delegate.addResultingExecutor(executor);
        }

        @Override
        public void setNormalExecutors(
                final List<NormalExecutor<CommandSender, AbstractCommandSender<? extends CommandSender>>> normalExecutors) {
            delegate.setNormalExecutors(normalExecutors);
        }

        @Override
        public void setResultingExecutors(
                final List<ResultingExecutor<CommandSender, AbstractCommandSender<? extends CommandSender>>> resultingExecutors) {
            delegate.setResultingExecutors(resultingExecutors);
        }

        @Override
        public List<NormalExecutor<CommandSender, AbstractCommandSender<? extends CommandSender>>> getNormalExecutors() {
            return delegate.getNormalExecutors();
        }

        @Override
        public List<ResultingExecutor<CommandSender, AbstractCommandSender<? extends CommandSender>>> getResultingExecutors() {
            return delegate.getResultingExecutors();
        }

        @Override
        public boolean hasAnyExecutors() {
            return delegate.hasAnyExecutors();
        }

        @Override
        public boolean isForceNative() {
            return delegate.isForceNative();

        }

        /**
         * @return {@code true} when the command may run.
         */
        private boolean check(final ExecutionInfo<CommandSender, AbstractCommandSender<? extends CommandSender>> info,
                final Player player) {
            final CommandSender sender = info.sender();
            if (this.permission != null) {
                final Optional<String> node = this.permission.getPermission();
                if (node.isPresent()) {
                    final boolean has = sender.hasPermission(node.get());
                    final boolean allowed = this.permission.isNegated() ? !has : has;
                    if (!allowed) {
                        CoreLang.ERROR_NO_PERMISSION.message().send(sender);
                        return false;
                    }
                } else {
                    if (this.permission.toString().contains("OP")) {
                        final boolean allowed = this.permission.isNegated() ? !sender.isOp() : sender.isOp();
                        if (!allowed) {
                            CoreLang.ERROR_NO_PERMISSION.message().send(sender);
                            return false;
                        }
                    }
                }
            }

            if (player == null) {
                return true;
            }

            if (this.settings.isCooldownsEnabled() && this.cooldown != 0
                    && !EconomyUtils.hasCooldownBypass(player, this.bypass("cooldown"))) {
                final SunUser user = this.provider.userManager().getOrFetch(player);
                final Long expireDate = user.getCommandCooldown(this.key);
                if (expireDate != null && !TimeUtil.isPassed(expireDate)) {
                    (expireDate < 0 ? Lang.COMMAND_COOLDOWN_ONE_TIME : Lang.COMMAND_COOLDOWN_DEFAULT).message()
                            .sendWith(player, replacer -> replacer
                                    .with(SLPlaceholders.GENERIC_TIME,
                                            () -> TimeFormats.formatDuration(expireDate, TimeFormatType.LITERAL))
                                    .with(SLPlaceholders.GENERIC_COMMAND, () -> "/" + info.args().fullInput()));
                    return false;
                }
            }

            if (this.mustCharge(player) && !EconomyUtils.canAfford(player, this.cost)) {
                Lang.COMMAND_COST_ERROR.message().sendWith(player, replacer -> replacer
                        .with(SLPlaceholders.GENERIC_AMOUNT, () -> EconomyUtils.format(this.cost))
                        .with(SLPlaceholders.GENERIC_COMMAND, () -> "/" + info.args().fullInput()));
                return false;
            }

            return true;
        }

        private boolean mustCharge(final Player player) {
            if (player == null || !this.settings.isCostsEnabled() || this.cost <= 0D) {
                return false;
            }
            return !EconomyUtils.hasBypass(player, this.bypass("cost")) && EconomyBridge.api().hasVaultCurrency();
        }

        /**
         * Charges the cost and starts the cooldown after a successful run.
         */
        private void settle(final ExecutionInfo<CommandSender, AbstractCommandSender<? extends CommandSender>> info,
                final Player player) {
            if (player == null) {
                return;
            }

            if (this.mustCharge(player)) {
                EconomyUtils.withdraw(player, this.cost);
            }

            if (this.settings.isCooldownsEnabled() && this.cooldown != 0) {
                this.provider.userManager().getOrFetch(player)
                        .setCommandCooldown(this.key, TimeUtil.createFutureTimestamp(this.cooldown));
            }
        }

        /**
         * @param type {@code cost} or {@code cooldown}.
         * @return The module-scoped bypass node, or null for plugin-level commands,
         *         which are covered by the global bypass node alone.
         */
        private String bypass(final String type) {
            return this.bypassNode == null ? null : PermissionUtils.node(this.bypassNode, "bypass." + type);
        }
    }

}
