package com.glowbloom.fog;

import com.glowbloom.config.BiomeFog;
import com.glowbloom.config.GlowBloomConfig;
import net.minecraft.client.renderer.fog.FogData;

/** Smoothly blends the fog of the biome the camera is in into the vanilla fog. */
public final class FogBlend {
    private static float r = 1f, g = 1f, b = 1f;
    private static float strength = 0f;
    private static float density = 1f;
    private static long last;

    private FogBlend() {}

    public static void apply(FogData f, String biomeId) {
        GlowBloomConfig c = GlowBloomConfig.get();
        BiomeFog t = (c.enabled && c.fogEnabled && biomeId != null) ? c.fogFor(biomeId) : null;
        boolean on = t != null && t.enabled;

        long now = System.nanoTime();
        float dt = last == 0 ? 0f : (now - last) / 1.0e9f;
        last = now;
        dt = Math.min(dt, 0.25f);
        float k = 1f - (float) Math.exp(-dt / 0.8f); // about one second to fade between biomes

        float ts = 0f;
        float td = 1f;
        if (on) {
            float tr = ((t.color >> 16) & 255) / 255f;
            float tg = ((t.color >> 8) & 255) / 255f;
            float tb = (t.color & 255) / 255f;
            if (strength < 0.02f) {
                r = tr; g = tg; b = tb; // coming from vanilla fog: do not slide through other hues
            } else {
                r += (tr - r) * k;
                g += (tg - g) * k;
                b += (tb - b) * k;
            }
            ts = Math.max(0f, Math.min(1f, t.strength));
            td = Math.max(0.2f, t.density);
        }
        strength += (ts - strength) * k;
        density += (td - density) * k;

        if (strength < 0.003f && Math.abs(density - 1f) < 0.003f) {
            return;
        }
        f.color.x = f.color.x + (r - f.color.x) * strength;
        f.color.y = f.color.y + (g - f.color.y) * strength;
        f.color.z = f.color.z + (b - f.color.z) * strength;

        if (density > 1.001f) {
            float base = Math.min(f.environmentalEnd, f.renderDistanceEnd);
            float end = base / density;
            f.environmentalEnd = Math.min(f.environmentalEnd, end);
            f.environmentalStart = Math.min(f.environmentalStart, end * 0.3f);
            f.skyEnd = Math.min(f.skyEnd, end * 1.5f);
        }
    }
}
