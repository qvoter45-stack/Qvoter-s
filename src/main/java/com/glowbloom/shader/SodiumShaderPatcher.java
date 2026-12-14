package com.glowbloom.shader;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Patches the source text of Sodium's terrain shader when the game loads it, so the glow mark is written
 * under Sodium too. Nothing of Sodium's code is shipped; if an anchor line is not found (other Sodium version)
 * the shader is left untouched.
 */
public final class SodiumShaderPatcher {
    private static final Logger LOGGER = LoggerFactory.getLogger("glowbloom");
    private static final String TARGET = "sodium:blocks/block_layer_opaque";
    private static boolean loggedFragment;

    private SodiumShaderPatcher() {}

    public static String patch(String id, String type, String src) {
        if (!TARGET.equals(id)) {
            return src;
        }
        if (type.contains("FRAGMENT")) {
            String out = patchFragment(src);
            if (!loggedFragment) {
                loggedFragment = true;
                LOGGER.info("[glowbloom] Sodium fragment shader patch: {}", out != src ? "applied" : "ANCHORS NOT FOUND (skipped)");
            }
            return out;
        }
        return src;
    }

    private static String patchFragment(String s) {
        String a2 = "color *= v_Color;";
        String a3 = "fragColor = calculateFinalColor(color);";
        if (!s.contains(a2) || !s.contains(a3) || s.contains("gbTexel")) {
            return s;
        }
        s = s.replace(a2, "vec4 gbTexel = color;\n    " + a2);
        s = s.replace(a3, a3 + "\n" + GLSL);
        return s;
    }

    private static final String GLSL = """
    {
        #ifdef ALPHA_CUTOUT
        const float gbBlended = ALPHA_CUTOUT < 0.3 ? 1.0 : 0.0;
        const float gbCutout = ALPHA_CUTOUT >= 0.3 ? 1.0 : 0.0;
        #else
        const float gbBlended = 0.0;
        const float gbCutout = 0.0;
        #endif
        float gbPeak = max(gbTexel.r, max(gbTexel.g, gbTexel.b));
        float gbEmit = step(0.99, v_Color.a) * (1.0 - step(0.999, v_Color.a)); // quads tagged by the mixin
        // sculk dots: bright cyan, glow even in darkness
        float gbCyan = smoothstep(0.45, 0.60, min(gbTexel.g, gbTexel.b)) * (1.0 - smoothstep(0.30, 0.45, gbTexel.r));
        // amethyst CRYSTALS only (cutout pass); the amethyst block is opaque and stays plain
        float gbViolet = gbCutout * smoothstep(0.72, 0.85, gbPeak) * smoothstep(0.08, 0.14, gbTexel.r - gbTexel.g)
                       * smoothstep(-0.12, -0.03, gbTexel.b - gbTexel.r) * smoothstep(0.20, 0.30, gbTexel.b - gbTexel.g);
        float gbSolid = step(0.99, gbTexel.a) * (1.0 - gbBlended);
        float gbStrength = max(gbEmit, max(gbCyan, gbViolet)) * gbSolid;
        // graded mark: alpha = 0.3 + 0.4 * strength (smooth, so it does not flicker when mipmaps change the colours)
        fragColor.a = mix(fragColor.a, 0.3 + 0.4 * gbStrength, step(0.08, gbStrength));
        // glowing pixels and level-15 emitters: flat colour, no side shading, no fog
        fragColor.rgb = mix(fragColor.rgb, gbTexel.rgb, max(smoothstep(0.1, 0.5, gbStrength), gbEmit * gbSolid));
    }""";
}
