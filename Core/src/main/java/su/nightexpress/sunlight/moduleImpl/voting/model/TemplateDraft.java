package su.nightexpress.sunlight.moduleImpl.voting.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TemplateDraft {

    public static class OptionDraft {
        private String key;
        private String display;
        private String icon;

        public OptionDraft(String key, String display, String icon) {
            this.key = normalizeKey(key);
            this.display = display == null ? "" : display.trim();
            this.icon = normalizeIcon(icon);
        }

        public String getKey() {
            return this.key;
        }

        public void setKey(String key) {
            this.key = normalizeKey(key);
        }

        public String getDisplay() {
            return this.display;
        }

        public void setDisplay(String display) {
            this.display = display == null ? "" : display.trim();
        }

        public String getIcon() {
            return this.icon;
        }

        public void setIcon(String icon) {
            this.icon = normalizeIcon(icon);
        }

        public VoteTemplate.TemplateOption toOption() {
            String k = normalizeKey(this.key);
            String d = this.display == null || this.display.isBlank() ? k : this.display.trim();
            return new VoteTemplate.TemplateOption(k, d, normalizeIcon(this.icon));
        }

        public static OptionDraft from(VoteTemplate.TemplateOption option) {
            return new OptionDraft(option.key(), option.display(), option.icon());
        }

        private static String normalizeKey(String raw) {
            return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        }

        private static String normalizeIcon(String raw) {
            if (raw == null || raw.isBlank()) return "PAPER";
            return raw.trim().toUpperCase(Locale.ROOT);
        }
    }

    private String id;
    private boolean existing;
    private String originalId;
    private String display;
    private String description;
    private int durationSeconds;
    private boolean silent;
    private boolean playerAllowed;
    private final Map<String, OptionDraft> options = new LinkedHashMap<>();

    @Nullable
    private String editingOptionKey;

    public TemplateDraft(String id, boolean existing) {
        this.id = VoteTemplate.normalizeId(id);
        this.originalId = this.id;
        this.existing = existing;
        this.display = this.id;
        this.description = "";
        this.durationSeconds = 3600;
        this.silent = true;
        this.playerAllowed = true;
    }

    public static TemplateDraft fromTemplate(@NotNull VoteTemplate template) {
        TemplateDraft draft = new TemplateDraft(template.getId(), true);
        draft.originalId = template.getId();
        draft.display = template.getDisplay();
        draft.description = template.getDescription();
        draft.durationSeconds = template.getDurationSeconds();
        draft.silent = template.isSilent();
        draft.playerAllowed = template.isPlayerAllowed();
        for (VoteTemplate.TemplateOption option : template.getOptions()) {
            draft.options.put(option.key().toLowerCase(Locale.ROOT), OptionDraft.from(option));
        }
        return draft;
    }

    public static TemplateDraft createNew(String id) {
        TemplateDraft draft = new TemplateDraft(id, false);
        draft.options.put("yes", new OptionDraft("yes", "Yes", "LIME_DYE"));
        draft.options.put("no", new OptionDraft("no", "No", "RED_DYE"));
        return draft;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = VoteTemplate.normalizeId(id);
    }

    public boolean isExisting() {
        return this.existing;
    }

    public String getOriginalId() {
        return this.originalId;
    }

    public String getDisplay() {
        return this.display;
    }

    public void setDisplay(String display) {
        this.display = display == null ? "" : display.trim();
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description.trim();
    }

    public int getDurationSeconds() {
        return this.durationSeconds;
    }

    public void setDurationSeconds(int durationSeconds) {
        this.durationSeconds = Math.max(1, durationSeconds);
    }

    public boolean isSilent() {
        return this.silent;
    }

    public void setSilent(boolean silent) {
        this.silent = silent;
    }

    public boolean isPlayerAllowed() {
        return this.playerAllowed;
    }

    public void setPlayerAllowed(boolean playerAllowed) {
        this.playerAllowed = playerAllowed;
    }

    public List<OptionDraft> getOptionList() {
        return new ArrayList<>(this.options.values());
    }

    public OptionDraft getOption(String key) {
        if (key == null) return null;
        return this.options.get(key.trim().toLowerCase(Locale.ROOT));
    }

    public boolean addOption(String key, String display, String icon) {
        String k = key == null ? "" : key.trim().toLowerCase(Locale.ROOT);
        if (k.isBlank() || this.options.containsKey(k)) {
            return false;
        }
        this.options.put(k, new OptionDraft(k, display, icon));
        return true;
    }

    public boolean removeOption(String key) {
        if (key == null) return false;
        return this.options.remove(key.trim().toLowerCase(Locale.ROOT)) != null;
    }

    public boolean replaceOption(String originalKey, String newKey, String display, String icon) {
        String orig = originalKey == null ? "" : originalKey.trim().toLowerCase(Locale.ROOT);
        String nk = newKey == null ? "" : newKey.trim().toLowerCase(Locale.ROOT);
        if (nk.isBlank() || !this.options.containsKey(orig)) return false;
        if (!orig.equals(nk) && this.options.containsKey(nk)) return false;

        List<OptionDraft> ordered = new ArrayList<>(this.options.values());
        this.options.clear();
        for (OptionDraft current : ordered) {
            if (current.getKey().equalsIgnoreCase(orig)) {
                this.options.put(nk, new OptionDraft(nk, display, icon));
            } else {
                this.options.put(current.getKey(), current);
            }
        }
        return true;
    }

    public void setOptionsInOrder(List<OptionDraft> list) {
        this.options.clear();
        if (list == null) return;
        for (OptionDraft d : list) {
            if (d != null && d.getKey() != null && !d.getKey().isBlank()) {
                this.options.put(d.getKey(), d);
            }
        }
    }

    @Nullable
    public String getEditingOptionKey() {
        return this.editingOptionKey;
    }

    public void setEditingOptionKey(@Nullable String editingOptionKey) {
        this.editingOptionKey = editingOptionKey == null ? null : editingOptionKey.trim().toLowerCase(Locale.ROOT);
    }

    public String validationError() {
        if (this.id.isBlank()) return "Set a template id.";
        if (this.display.isBlank()) return "Set a display name.";
        if (this.durationSeconds <= 0) return "Duration must be positive.";
        if (this.options.size() < 2) return "Add at least two options.";
        return "";
    }

    public boolean isValid() {
        return this.validationError().isEmpty();
    }

    public VoteTemplate toTemplate() {
        VoteTemplate template = new VoteTemplate(this.id);
        template.setDisplay(this.display);
        template.setDescription(this.description);
        template.setDurationSeconds(this.durationSeconds);
        template.setSilent(this.silent);
        template.setPlayerAllowed(this.playerAllowed);
        List<VoteTemplate.TemplateOption> opts = new ArrayList<>();
        for (OptionDraft draft : this.options.values()) {
            opts.add(draft.toOption());
        }
        template.setOptions(opts);
        return template;
    }
}
