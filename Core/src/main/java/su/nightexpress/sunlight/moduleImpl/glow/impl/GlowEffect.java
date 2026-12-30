package su.nightexpress.sunlight.moduleImpl.glow.impl;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.config.Writeable;
import su.nightexpress.sunlight.utils.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GlowEffect implements Writeable {

    public enum GlowType {
        STATIC,
        PHASED
    }

    private final String id;
    private String name;
    private Material material;
    private List<GlowPhase> phases;

    public GlowEffect(String id, String name, Material material, List<GlowPhase> phases) {
        this.id = Utils.lowercase(id);
        this.name = normalizeName(name, this.id);
        this.phases = normalizePhases(phases);
        this.material = material != null ? material : this.phases.get(0).material();
    }

    public GlowEffect(String id, String name, NamedTextColor color) {
        this(id, name, null, List.of(new GlowPhase(color, GlowPhase.INFINITE_DURATION)));
    }

    public GlowEffect(String id, String name, GlowPhase... phases) {
        this(id, name, null, phases == null ? List.of() : List.of(phases));
    }

    private static String normalizeName(String name, String id) {
        if (name == null || name.isBlank()) {
            return id;
        }
        return name.trim();
    }

    private static List<GlowPhase> normalizePhases(List<GlowPhase> phases) {
        final List<GlowPhase> result = new ArrayList<>();
        if (phases != null) {
            for (GlowPhase phase : phases) {
                if (phase != null) {
                    result.add(phase);
                }
            }
        }
        if (result.isEmpty()) {
            result.add(new GlowPhase(NamedTextColor.WHITE, GlowPhase.INFINITE_DURATION));
        }
        return result;
    }

    public static GlowEffect read(FileConfig config, String path) {
        final String id = path.substring(path.lastIndexOf('.') + 1);
        final String name = config.getString(path + ".Name", id);

        final String materialName = config.getString(path + ".Material", "");
        final Material material = materialName == null || materialName.isBlank()
                ? null
                : Material.getMaterial(materialName.toUpperCase(Locale.ROOT));

        final List<GlowPhase> phases = new ArrayList<>();
        for (String raw : config.getStringList(path + ".Phases")) {
            final GlowPhase phase = GlowPhase.parse(raw);
            if (phase != null) {
                phases.add(phase);
            }
        }

        return new GlowEffect(id, name, material, phases);
    }

    public static GlowEffect parse(String id, String name, String materialName, String phasesRaw) {
        final Material material = materialName == null || materialName.isBlank()
                ? null
                : Material.getMaterial(materialName.trim().toUpperCase(Locale.ROOT));
        return new GlowEffect(id, name, material, parsePhases(phasesRaw));
    }

    public static List<GlowPhase> parsePhases(String raw) {
        final List<GlowPhase> phases = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return phases;
        }
        for (String token : raw.split(",")) {
            final GlowPhase phase = GlowPhase.parse(token);
            if (phase != null) {
                phases.add(phase);
            }
        }
        return phases;
    }

    public static NamedTextColor parseColor(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        final String normalized = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return NamedTextColor.NAMES.value(normalized);
    }

    @Override
    public void write(FileConfig config, String path) {
        config.set(path + ".Name", this.name);
        config.set(path + ".Material", this.material == null ? null : this.material.name());
        config.set(path + ".Phases", this.encodePhasesList());
    }

    public List<String> encodePhasesList() {
        final List<String> list = new ArrayList<>(this.phases.size());
        for (GlowPhase phase : this.phases) {
            list.add(phase.encode());
        }
        return list;
    }

    public String encodePhases() {
        final StringBuilder builder = new StringBuilder();
        for (int index = 0; index < this.phases.size(); index++) {
            if (index > 0) {
                builder.append(',');
            }
            builder.append(this.phases.get(index).encode());
        }
        return builder.toString();
    }

    public String id() {
        return this.id;
    }

    public String name() {
        return this.name;
    }

    public void setName(String name) {
        this.name = normalizeName(name, this.id);
    }

    public Material material() {
        return this.material;
    }

    public void setMaterial(Material material) {
        this.material = material == null ? this.phases.get(0).material() : material;
    }

    public GlowType type() {
        return this.phases.size() > 1 ? GlowType.PHASED : GlowType.STATIC;
    }

    public List<GlowPhase> phases() {
        return this.phases;
    }

    public int phaseCount() {
        return this.phases.size();
    }

    public boolean isAnimated() {
        return this.type() == GlowType.PHASED;
    }

    public GlowPhase getPhase(int index) {
        if (this.phases.isEmpty()) {
            return new GlowPhase(NamedTextColor.WHITE, GlowPhase.INFINITE_DURATION);
        }
        if (this.phases.size() == 1) {
            return this.phases.get(0);
        }
        return this.phases.get(Math.floorMod(index, this.phases.size()));
    }

    public NamedTextColor baseColor() {
        return this.phases.get(0).color();
    }

    public boolean addPhase(GlowPhase phase) {
        if (phase == null) {
            return false;
        }
        this.phases.add(phase);
        return true;
    }

    public boolean removePhase(int index) {
        if (index < 0 || index >= this.phases.size() || this.phases.size() <= 1) {
            return false;
        }
        this.phases.remove(index);
        return true;
    }

    public void setPhases(List<GlowPhase> phases) {
        this.phases = normalizePhases(phases);
    }

    public GlowEffect copy(String newId) {
        return new GlowEffect(newId, this.name, this.material, new ArrayList<>(this.phases));
    }
}
