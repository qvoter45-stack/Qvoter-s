package com.glowbloom.config;

import java.util.HashMap;
import java.util.Map;

/** Fog settings of one biome. */
public final class BiomeFog {
    /** Use custom fog in this biome. */
    public boolean enabled;
    /** Fog colour, 0xRRGGBB. */
    public int color = 0xB8C4D0;
    /** 1 = vanilla distance, 2 = fog starts twice as close. */
    public float density = 1.0f;
    /** How much of the custom colour replaces the vanilla fog colour (0-1). */
    public float strength = 0.6f;

    public BiomeFog() {}

    private BiomeFog(boolean enabled, int color, float density, float strength) {
        this.enabled = enabled;
        this.color = color;
        this.density = density;
        this.strength = strength;
    }

    private static final Map<String, BiomeFog> PRESETS = new HashMap<>();

    private static void p(String id, boolean on, int color, float density, float strength) {
        PRESETS.put("minecraft:" + id, new BiomeFog(on, color, density, strength));
    }

    static {
        p("deep_dark", true, 0x0E4A52, 2.4f, 0.85f);
        p("swamp", true, 0x5F7A3A, 1.8f, 0.5f);
        p("mangrove_swamp", true, 0x4F7A45, 1.8f, 0.5f);
        p("dark_forest", true, 0x2B3A2B, 1.6f, 0.5f);
        p("pale_garden", false, 0xA9ADA8, 2.0f, 0.6f);
        p("soul_sand_valley", true, 0x1B5E7A, 2.0f, 0.7f);
        p("warped_forest", true, 0x0F7C78, 1.8f, 0.7f);
        p("crimson_forest", true, 0x8A1C1C, 1.8f, 0.7f);
        p("basalt_deltas", true, 0x6B6B73, 2.2f, 0.7f);
        p("nether_wastes", false, 0x5A1A12, 1.8f, 0.6f);
        p("desert", false, 0xE6C98F, 1.3f, 0.4f);
        p("badlands", false, 0xD9A066, 1.3f, 0.4f);
        p("snowy_plains", false, 0xDDE8F2, 1.3f, 0.4f);
        p("snowy_taiga", false, 0xCFDCE8, 1.4f, 0.4f);
        p("ice_spikes", false, 0xCFE6F5, 1.4f, 0.4f);
        p("taiga", false, 0x9FB2B8, 1.4f, 0.4f);
        p("old_growth_spruce_taiga", false, 0x8EA09F, 1.6f, 0.45f);
        p("jungle", false, 0x6FA06A, 1.4f, 0.4f);
        p("cherry_grove", false, 0xF2C8DA, 1.3f, 0.35f);
        p("lush_caves", false, 0x5FA36A, 1.6f, 0.4f);
        p("dripstone_caves", false, 0x8C7B66, 1.6f, 0.4f);
    }

    public static BiomeFog defaults(String id) {
        BiomeFog p = PRESETS.get(id);
        return p == null ? new BiomeFog() : new BiomeFog(p.enabled, p.color, p.density, p.strength);
    }

    /** Vanilla biomes shown in the settings screen. */
    public static final String[] ALL = {
            "plains", "sunflower_plains", "snowy_plains", "ice_spikes", "desert", "swamp", "mangrove_swamp",
            "forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dark_forest", "pale_garden",
            "taiga", "snowy_taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga",
            "savanna", "savanna_plateau", "windswept_hills", "windswept_gravelly_hills", "windswept_forest",
            "windswept_savanna", "jungle", "sparse_jungle", "bamboo_jungle", "badlands", "eroded_badlands",
            "wooded_badlands", "meadow", "cherry_grove", "grove", "snowy_slopes", "frozen_peaks", "jagged_peaks",
            "stony_peaks", "river", "frozen_river", "beach", "snowy_beach", "stony_shore", "warm_ocean",
            "lukewarm_ocean", "deep_lukewarm_ocean", "ocean", "deep_ocean", "cold_ocean", "deep_cold_ocean",
            "frozen_ocean", "deep_frozen_ocean", "mushroom_fields", "dripstone_caves", "lush_caves", "deep_dark",
            "nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas",
            "the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens"
    };
}
