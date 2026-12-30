package su.nightexpress.sunlight.utils;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import su.nightexpress.sunlight.SunLightPlugin;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.jar.JarFile;

public class PermissionUtils {

    private static final String PREFIX = "sunlight.";

    private PermissionUtils() {
    }

    /**
     * Builds a child node of the given node, e.g.
     * {@code node("sunlight.kits.kit", "starter")}
     * returns {@code sunlight.kits.kit.starter}.
     */
    public static String node(final String node, final String child) {
        return node + "." + child;
    }

    /**
     * Grants access to a single child node, or to every child at once via the
     * {@code <node>.*} wildcard.
     */
    public static boolean hasChildAccess(final CommandSender sender, final String node, final String child) {
        return sender.hasPermission(node + ".*") || sender.hasPermission(node + "." + child);
    }

    /**
     * Registers a SunLight permission with Bukkit, so permission managers (e.g.
     * LuckPerms)
     * can discover it.
     */
    public static void ensureRegistered(final String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        if (!name.toLowerCase(Locale.ROOT).startsWith(PREFIX)) {
            return;
        }

        if (Bukkit.getPluginManager().getPermission(name) != null)
            return;

        try {
            Bukkit.getPluginManager().addPermission(new Permission(name, PermissionDefault.FALSE));
        } catch (final IllegalArgumentException ignored) {
            // Already registered (race or another plugin) between the check and add.
        }
    }

    /**
     * Registers all known SunLight permissions upfront so LuckPerms can discover
     * them
     * without waiting for runtime checks.
     */
    public static void registerAll(final SunLightPlugin plugin) {
        // From *Perms classes (static String constants).
        try {
            final File jar = new File(plugin.getClass().getProtectionDomain().getCodeSource().getLocation().toURI());
            if (jar.isFile()) {
                try (JarFile jarFile = new JarFile(jar)) {
                    jarFile.stream()
                            .map(entry -> entry.getName())
                            .filter(name -> name.startsWith("su/nightexpress/sunlight/")
                                    && name.endsWith("Perms.class"))
                            .forEach(
                                    name -> registerPermsClass(name.replace('/', '.').substring(0, name.length() - 6)));
                }
            }
        } catch (final Exception exception) {
            plugin.warn("Failed to scan permission classes: " + exception.getMessage());
        }
    }

    private static void registerPermsClass(final String className) {
        final Class<?> clazz;
        try {
            clazz = Class.forName(className);
        } catch (final Throwable ignored) {
            return;
        }

        for (final Field field : clazz.getDeclaredFields()) {
            if (field.getType() != String.class)
                continue;
            if (!Modifier.isStatic(field.getModifiers()))
                continue;

            try {
                field.setAccessible(true);
                final Object value = field.get(null);
                if (value instanceof final String permission) {
                    ensureRegistered(permission);
                }
            } catch (final Throwable ignored) {
                // Skip inaccessible/invalid constants.
            }
        }
    }
}
