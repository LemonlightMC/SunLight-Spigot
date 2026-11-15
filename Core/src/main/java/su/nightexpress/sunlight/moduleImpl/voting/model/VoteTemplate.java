package su.nightexpress.sunlight.moduleImpl.voting.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import su.nightexpress.nightcore.config.FileConfig;

/**
 * An admin-defined safe poll shape players may instantiate without staff permissions.
 * <p>
 * Templates lock everything except the key: options, duration and silent flag come from
 * the template, rules come from the server defaults. Players can never set their own
 * outcome commands through a template.
 */
public class VoteTemplate {

    public record TemplateOption(String key, String display, String icon) {
    }

    private final String id;
    private String display;
    private String description;
    private int durationSeconds;
    private boolean silent;
    private boolean playerAllowed;
    private final List<TemplateOption> options;

    public VoteTemplate(final String id) {
        this.id = normalizeId(id);
        this.display = id == null ? "" : id.trim();
        this.description = "";
        this.durationSeconds = 3600;
        this.silent = true;
        this.playerAllowed = true;
        this.options = new ArrayList<>();
    }

    public static String normalizeId(final String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    public VoteTemplate copy() {
        final VoteTemplate copy = new VoteTemplate(this.id);
        copy.display = this.display;
        copy.description = this.description;
        copy.durationSeconds = this.durationSeconds;
        copy.silent = this.silent;
        copy.playerAllowed = this.playerAllowed;
        copy.options.addAll(this.options);
        return copy;
    }

    public static VoteTemplate read(final FileConfig config, final String path, final String id) {
        final VoteTemplate template = new VoteTemplate(id);
        template.display = config.getString(path + ".Display", id);
        template.description = config.getString(path + ".Description", "");
        template.durationSeconds = Math.max(1, config.getInt(path + ".Duration-Seconds", 3600));
        template.silent = config.getBoolean(path + ".Silent", true);
        template.playerAllowed = config.getBoolean(path + ".Player-Allowed", true);
        template.options.clear();
        for (final String raw : config.getStringList(path + ".Options")) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            // Format: "key = display" with optional " | icon" suffix.
            final int eq = raw.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            final String key = raw.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            if (key.isEmpty()) {
                continue;
            }
            String rest = raw.substring(eq + 1).trim();
            if (rest.isEmpty()) {
                continue;
            }
            String display = rest;
            String icon = "PAPER";
            final int pipe = rest.lastIndexOf('|');
            if (pipe >= 0) {
                display = rest.substring(0, pipe).trim();
                final String iconRaw = rest.substring(pipe + 1).trim();
                if (!iconRaw.isEmpty()) {
                    icon = iconRaw.toUpperCase(Locale.ROOT);
                }
                if (display.isEmpty()) {
                    display = key;
                }
            }
            template.options.add(new TemplateOption(key, display, icon));
        }
        return template;
    }

    public void write(final FileConfig config, final String path) {
        config.set(path + ".Display", this.display);
        config.set(path + ".Description", this.description);
        config.set(path + ".Duration-Seconds", this.durationSeconds);
        config.set(path + ".Silent", this.silent);
        config.set(path + ".Player-Allowed", this.playerAllowed);
        final List<String> raw = new ArrayList<>();
        for (final TemplateOption option : this.options) {
            raw.add(option.key() + " = " + option.display() + " | " + option.icon());
        }
        config.set(path + ".Options", raw);
    }

    public static Map<String, VoteTemplate> readAll(final FileConfig config, final String basePath) {
        final Map<String, VoteTemplate> map = new LinkedHashMap<>();
        for (final String id : config.getSection(basePath)) {
            final String key = id.toLowerCase(Locale.ROOT);
            if (map.containsKey(key)) {
                continue;
            }
            final VoteTemplate template = read(config, basePath + "." + id, key);
            if (template.options.size() < 2) {
                continue;
            }
            map.put(key, template);
        }
        return map;
    }

    public static void writeDefaults(final FileConfig config, final String basePath) {
        if (config.contains(basePath)) {
            return;
        }
        final VoteTemplate mapVote = new VoteTemplate("map-vote");
        mapVote.display = "Map Vote";
        mapVote.description = "Vote for the next map.";
        mapVote.durationSeconds = 300;
        mapVote.silent = false;
        mapVote.playerAllowed = true;
        mapVote.options.add(new TemplateOption("yes", "Yes", "LIME_DYE"));
        mapVote.options.add(new TemplateOption("no", "No", "RED_DYE"));
        mapVote.write(config, basePath + ".map-vote");

        final VoteTemplate eventVote = new VoteTemplate("event-vote");
        eventVote.display = "Event Vote";
        eventVote.description = "Vote for tonight's event.";
        eventVote.durationSeconds = 600;
        eventVote.silent = true;
        eventVote.playerAllowed = true;
        eventVote.options.add(new TemplateOption("pvp", "PvP Tournament", "DIAMOND_SWORD"));
        eventVote.options.add(new TemplateOption("build", "Build Contest", "BRICKS"));
        eventVote.options.add(new TemplateOption("drop", "Drop Party", "CHEST"));
        eventVote.write(config, basePath + ".event-vote");
    }

    public String getId() {
        return this.id;
    }

    public String getDisplay() {
        return this.display == null || this.display.isBlank() ? this.id : this.display;
    }

    public String getDescription() {
        return this.description == null ? "" : this.description;
    }

    public int getDurationSeconds() {
        return Math.max(1, this.durationSeconds);
    }

    public boolean isSilent() {
        return this.silent;
    }

    public boolean isPlayerAllowed() {
        return this.playerAllowed;
    }

    public List<TemplateOption> getOptions() {
        return List.copyOf(this.options);
    }

    public void setDisplay(final String display) {
        this.display = display == null ? "" : display.trim();
    }

    public void setDescription(final String description) {
        this.description = description == null ? "" : description.trim();
    }

    public void setDurationSeconds(final int durationSeconds) {
        this.durationSeconds = Math.max(1, durationSeconds);
    }

    public void setSilent(final boolean silent) {
        this.silent = silent;
    }

    public void setPlayerAllowed(final boolean playerAllowed) {
        this.playerAllowed = playerAllowed;
    }

    public void clearOptions() {
        this.options.clear();
    }

    public void setOptions(final List<TemplateOption> options) {
        this.options.clear();
        if (options != null) {
            this.options.addAll(options);
        }
    }

    public boolean addOption(final TemplateOption option) {
        if (option == null || option.key() == null || option.key().isBlank()) {
            return false;
        }
        final String key = option.key().trim().toLowerCase(Locale.ROOT);
        for (final TemplateOption existing : this.options) {
            if (existing.key().equalsIgnoreCase(key)) {
                return false;
            }
        }
        final String display = option.display() == null || option.display().isBlank() ? key : option.display().trim();
        final String icon = option.icon() == null || option.icon().isBlank() ? "PAPER" : option.icon().trim().toUpperCase(Locale.ROOT);
        this.options.add(new TemplateOption(key, display, icon));
        return true;
    }

    public boolean removeOption(final String key) {
        if (key == null) {
            return false;
        }
        final String normalized = key.trim().toLowerCase(Locale.ROOT);
        return this.options.removeIf(option -> option.key().equalsIgnoreCase(normalized));
    }

    public boolean replaceOption(final String originalKey, final TemplateOption replacement) {
        if (replacement == null) {
            return false;
        }
        final String original = originalKey == null ? "" : originalKey.trim().toLowerCase(Locale.ROOT);
        final String newKey = replacement.key() == null ? "" : replacement.key().trim().toLowerCase(Locale.ROOT);
        if (newKey.isBlank()) {
            return false;
        }
        for (int index = 0; index < this.options.size(); index++) {
            final TemplateOption current = this.options.get(index);
            if (current.key().equalsIgnoreCase(original)) {
                for (int i = 0; i < this.options.size(); i++) {
                    if (i != index && this.options.get(i).key().equalsIgnoreCase(newKey)) {
                        return false;
                    }
                }
                final String display = replacement.display() == null || replacement.display().isBlank() ? newKey : replacement.display().trim();
                final String icon = replacement.icon() == null || replacement.icon().isBlank() ? "PAPER" : replacement.icon().trim().toUpperCase(Locale.ROOT);
                this.options.set(index, new TemplateOption(newKey, display, icon));
                return true;
            }
        }
        return false;
    }
}
