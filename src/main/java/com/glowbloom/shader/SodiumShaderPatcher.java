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
    private static boolean loggedVertex, loggedFragment;

    private SodiumShaderPatcher() {}

    public static String patch(String id, String type, String src) {
        if (!TARGET.equals(id)) {
            return src;
        }
        if (type.contains("VERTEX")) {
            String out = patchVertex(src);
            if (!loggedVertex) {
                loggedVertex = true;
                LOGGER.info("[glowbloom] Sodium vertex shader patch: {}", out != src ? "applied" : "ANCHORS NOT FOUND (skipped)");
            }
            return out;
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

    private static String patchVertex(String s) {
        String a1 = "layout(location = 1) out vec2 v_TexCoord;";
        String a2 = "v_TexCoord = (_vert_tex_diffuse_coord_bias * u_TexCoordShrink) + _vert_tex_diffuse_coord;";
        if (!s.contains(a1) || !s.contains(a2) || s.contains("v_GbLight")) {
            return s;
        }
        s = s.replace(a1, a1 + "\nlayout(location = 4) out float v_GbLight;");
        s = s.replace(a2, "v_GbLight = _vert_tex_light_coord.x * 16.0;\n    " + a2);
        return s;
    }

    private static String patchFragment(String s) {
        String a1 = "layout(location = 1) in vec2 v_TexCoord;";
        String a2 = "color *= v_Color;";
        String a3 = "fragColor = calculateFinalColor(color);";
        if (!s.contains(a1) || !s.contains(a2) || !s.contains(a3) || s.contains("v_GbLight")) {
            return s;
        }
        s = s.replace(a1, a1 + "\nlayout(location = 4) in float v_GbLight;");
        s = s.replace(a2, "vec4 gbTexel = color;\n    " + a2);
        s = s.replace(a3, a3 + "\n" + GLSL);
        return s;
    }

    private static final String GLSL = """
    {
        #ifdef ALPHA_CUTOUT
        const float gbBlended = ALPHA_CUTOUT < 0.3 ? 1.0 : 0.0;
        #else
        const float gbBlended = 0.0;
        #endif
        float gbPeak = max(gbTexel.r, max(gbTexel.g, gbTexel.b));
        float gbLit = step(13.5, v_GbLight);
        float gbEmit = step(14.5, v_GbLight);
        float gbBright = max(smoothstep(0.62, 0.80, gbPeak), gbEmit);
        float gbCyan = step(0.55, gbTexel.g) * step(0.55, gbTexel.b) * (1.0 - smoothstep(0.30, 0.45, gbTexel.r));
        float gbViolet = step(0.78, gbPeak) * step(gbTexel.g + 0.12, gbTexel.r) * step(gbTexel.r - 0.05, gbTexel.b) * step(0.25, gbTexel.b - gbTexel.g);
        float gbSolid = step(0.99, gbTexel.a) * (1.0 - gbBlended);
        float gbOn = step(0.5, max(gbLit * gbBright, max(gbCyan, gbViolet)) * gbSolid);
        fragColor.a = mix(fragColor.a, 0.5, gbOn);
        fragColor.rgb = mix(fragColor.rgb, gbTexel.rgb, max(gbOn, gbEmit * gbSolid));
    }""";
}
