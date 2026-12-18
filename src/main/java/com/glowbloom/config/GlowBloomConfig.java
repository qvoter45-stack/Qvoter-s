package com.glowbloom.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.UniformValue;
import org.joml.Vector4f;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** User settings, stored in config/glowbloom.json. Values are injected into the post-effect uniforms. */
public final class GlowBloomConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile GlowBloomConfig instance;

    /** Settings generation; when it is older than VERSION the bloom values are reset to the new defaults. */
    public int configVersion = 0;
    public static final int VERSION = 3;

    /** Master switch. */
    public boolean enabled = true;
    /** Overall bloom strength. */
    public float intensity = 0.5f;
    /** How far the glow spreads (scales the wide blur levels). */
    public float spread = 0.8f;
    /** Brightness of glowing sources (ores, lava, glowstone...) that is fed into the blur. */
    public float sourceBoost = 4.0f;
    /** Blocks that emit at least this much light (1-15) are drawn flat and fully bright, without side shading. */
    public int minEmission = 3;
    /** Glowing embers and char on wood/leaves/wool faces that touch fire. */
    public boolean burn = true;
    /** Biome fog on/off (the per-biome values are in biomeFog). */
    public boolean fogEnabled = true;
    /** Fog settings per biome id, e.g. "minecraft:deep_dark". Missing ids use the built-in presets. */
    public Map<String, BiomeFog> biomeFog = new LinkedHashMap<>();
    /** Hand-drawn overlays replace the automatic bright-pixel glow on those blocks (copper bulbs, furnace...). */
    public boolean overlayReplacesAuto = true;
    /** Hot crust/edge along the shore of lava. */
    public boolean lavaFoam = true;
    /** Foam along the shore of still water. */
    public boolean foam = true;
    /** Glow for ordinary bright things that are not marked as emissive (0 = off). */
    public float fallback = 0.0f;

    public static GlowBloomConfig get() {
        GlowBloomConfig c = instance;
        if (c == null) {
            synchronized (GlowBloomConfig.class) {
                if (instance == null) {
                    instance = load();
                }
                c = instance;
            }
        }
        return c;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("glowbloom.json");
    }

    private static GlowBloomConfig load() {
        Path p = path();
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p)) {
                GlowBloomConfig c = GSON.fromJson(r, GlowBloomConfig.class);
                if (c != null) {
                    if (c.configVersion < VERSION) {
                        // the bloom pipeline changed (HDR sources, round halo): old tuned values would make it invisible
                        GlowBloomConfig d = new GlowBloomConfig();
                        c.intensity = d.intensity;
                        c.spread = d.spread;
                        c.sourceBoost = d.sourceBoost;
                        c.fallback = d.fallback;
                        c.configVersion = VERSION;
                        c.save();
                    }
                    return c;
                }
            } catch (Exception ignored) {
                // fall through to defaults
            }
        }
        GlowBloomConfig fresh = new GlowBloomConfig();
        fresh.configVersion = VERSION;
        return fresh;
    }

    public BiomeFog fogFor(String id) {
        BiomeFog f = biomeFog == null ? null : biomeFog.get(id);
        return f != null ? f : BiomeFog.defaults(id);
    }

    public synchronized void save() {
        try (Writer w = Files.newBufferedWriter(path())) {
            GSON.toJson(this, w);
        } catch (IOException ignored) {
            // best effort
        }
    }

    /** Called from PostPassMixin: swaps the uniform groups of our passes for the configured values. */
    public static Map<String, List<UniformValue>> tune(Map<String, List<UniformValue>> groups) {
        if (!groups.containsKey("PrefilterConfig") && !groups.containsKey("UpConfig") && !groups.containsKey("CompositeConfig")) {
            return groups;
        }
        GlowBloomConfig c = get();
        float on = c.enabled ? 1.0f : 0.0f;
        Map<String, List<UniformValue>> out = new HashMap<>(groups);
        if (groups.containsKey("PrefilterConfig")) {
            out.put("PrefilterConfig", List.of(
                    new UniformValue.Vec4Uniform(new Vector4f(0.85f, 0.15f, 0.75f, c.fallback * on)),
                    new UniformValue.Vec4Uniform(new Vector4f(c.sourceBoost * on, 0.0f, 0.0f, 0.0f))));
        }
        if (groups.containsKey("UpConfig")) {
            // how much of the wider glow is carried up the pyramid: this sets the size of the round halo
            out.put("UpConfig", List.of(
                    new UniformValue.Vec4Uniform(new Vector4f(1.125f * c.spread, 0.0f, 0.0f, 0.0f))));
        }
        if (groups.containsKey("CompositeConfig")) {
            out.put("CompositeConfig", List.of(
                    new UniformValue.Vec4Uniform(new Vector4f(c.intensity * on, 1.0f, 1.0f, 1.0f))));
        }
        return out;
    }
}
