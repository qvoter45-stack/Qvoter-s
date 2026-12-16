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
        if (!s.contains(a1) || !s.contains(a2) || s.contains("v_GbPos")) {
            return s;
        }
        s = s.replace(a1, a1 + "\nlayout(location = 4) out vec3 v_GbPos;\nlayout(location = 5) out float v_GbTime;");
        s = s.replace(a2, "v_GbPos = _vert_position;\n    v_GbTime = float(u_CurrentTime);\n    " + a2);
        return s;
    }

    private static String patchFragment(String s) {
        String a1 = "layout(location = 1) in vec2 v_TexCoord;";
        String a2 = "color *= v_Color;";
        String a3 = "fragColor = calculateFinalColor(color);";
        if (!s.contains(a1) || !s.contains(a2) || !s.contains(a3) || s.contains("gbTexel")) {
            return s;
        }
        s = s.replace(a1, a1 + "\nlayout(location = 4) in vec3 v_GbPos;\nlayout(location = 5) in float v_GbTime;\n" + FoamTextures.glsl());
        s = s.replace(a2, "vec4 gbTexel = color;\n    " + a2 + "\n" + FOAM);
        s = s.replace(a3, a3 + "\n" + GLSL);
        return s;
    }

    private static final String FOAM = """
    {
        #ifdef ALPHA_CUTOUT
        const float gbTrans = ALPHA_CUTOUT < 0.3 ? 1.0 : 0.0;
        #else
        const float gbTrans = 0.0;
        #endif
        // the fluid mixin stores a 4-bit "shore on this side" code in the vertex alpha: N=1 S=2 W=4 E=8
        // water (translucent pass): alpha byte = 255 - code, lava (solid pass): alpha byte = 240 - code
        float gbAb = floor(v_Color.a * 255.0 + 0.5);
        float gbCodeW = 255.0 - gbAb;
        float gbCodeL = 240.0 - gbAb;
        bool gbWater = gbTrans > 0.5 && gbCodeW >= 1.0 && gbCodeW <= 15.0;
        bool gbLava = gbTrans < 0.5 && gbCodeL >= 1.0 && gbCodeL <= 15.0;
        if (gbWater || gbLava) {
            int gbCode = int(gbWater ? gbCodeW : gbCodeL);
            vec2 gbBlk = floor(v_GbPos.xz - 0.001);
            vec2 gbLoc = clamp(v_GbPos.xz - gbBlk, 0.0, 1.0);
            float gbT = v_GbTime * 0.001;
            float gbD = 99.0;
            float gbAlong = 0.0;
            float gbSide = 0.0;
            if ((gbCode & 1) != 0) { float d = gbLoc.y * 16.0;         if (d < gbD) { gbD = d; gbAlong = floor(gbLoc.x * 16.0); gbSide = 1.0; } }
            if ((gbCode & 2) != 0) { float d = (1.0 - gbLoc.y) * 16.0; if (d < gbD) { gbD = d; gbAlong = floor(gbLoc.x * 16.0); gbSide = 2.0; } }
            if ((gbCode & 4) != 0) { float d = gbLoc.x * 16.0;         if (d < gbD) { gbD = d; gbAlong = floor(gbLoc.y * 16.0); gbSide = 3.0; } }
            if ((gbCode & 8) != 0) { float d = (1.0 - gbLoc.x) * 16.0; if (d < gbD) { gbD = d; gbAlong = floor(gbLoc.y * 16.0); gbSide = 4.0; } }
            // every block starts the 16-pixel foam strip at a different place, and the strip slowly drifts along the shore
            float gbBlkH = fract(sin(dot(gbBlk, vec2(12.9898, 78.233))) * 43758.5453);
            int gbCol = int(mod(gbAlong + floor(gbT * 1.0) + floor(gbBlkH * 16.0) + gbSide * 3.0, 16.0));
            int gbRow = int(floor(gbD));
            color.a /= max(v_Color.a, 0.5); // give back the alpha that carried the code
            if (gbRow < 4) {
                if (gbWater) {
                    int gbFr = int(mod(floor(gbT * 3.0), float(GB_WFRAMES)));
                    vec4 gbFc = GB_WFOAM[(gbFr * 4 + gbRow) * 16 + gbCol];
                    if (gbFc.a > 0.02) {
                        float gbLightN = clamp(max(v_Color.r, max(v_Color.g, v_Color.b)), 0.15, 1.0);
                        color.rgb = gbFc.rgb * gbLightN;
                        color.a = gbFc.a;
                    }
                } else {
                    int gbFr = int(mod(floor(gbT * 3.0), float(GB_LFRAMES)));
                    vec4 gbFc = GB_LFOAM[(gbFr * 4 + gbRow) * 16 + gbCol];
                    if (gbFc.a > 0.02) {
                        gbTexel.rgb = gbFc.rgb;
                        color.rgb = gbFc.rgb * v_Color.rgb;
                    }
                }
            }
        }
    }""";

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
        float gbAbE = floor(v_Color.a * 255.0 + 0.5);
        float gbLavaShore = step(1.0, 240.0 - gbAbE) * step(240.0 - gbAbE, 15.0) * (1.0 - gbBlended);
        float gbEmit = max(step(0.99, v_Color.a) * (1.0 - step(0.999, v_Color.a)), gbLavaShore); // tagged by the mixin
        // sculk dots: bright cyan, glow even in darkness
        float gbCyan = smoothstep(0.45, 0.60, min(gbTexel.g, gbTexel.b)) * (1.0 - smoothstep(0.30, 0.45, gbTexel.r));
        // amethyst CRYSTALS only (cutout pass); the amethyst block is opaque and stays plain
        float gbViolet = gbCutout * smoothstep(0.72, 0.85, gbPeak) * smoothstep(0.08, 0.14, gbTexel.r - gbTexel.g)
                       * smoothstep(-0.12, -0.03, gbTexel.b - gbTexel.r) * smoothstep(0.20, 0.30, gbTexel.b - gbTexel.g);
        float gbSolid = step(0.99, gbTexel.a) * (1.0 - gbBlended);
        // fire next to wood/leaves/wool: the mixin tagged the face (alpha 250/255, soul fire 248/255)
        float gbBurnO = step(0.975, v_Color.a) * (1.0 - step(0.985, v_Color.a));
        float gbBurnS = step(0.965, v_Color.a) * (1.0 - step(0.975, v_Color.a));
        float gbBurn = max(gbBurnO, gbBurnS) * gbSolid;
        vec3 gbQ = floor(v_GbPos * 16.0 + 0.002);
        float gbHs = fract(sin(dot(vec2(gbQ.y * 7.0 + 3.0, floor((gbQ.x + gbQ.z) * 0.5)), vec2(12.9898, 78.233))) * 43758.5453);
        float gbH2 = fract(gbHs * 17.31);
        float gbEmber = step(0.76, gbHs) * gbBurn;
        float gbChar = step(0.90, fract(gbHs * 3.7 + 0.31)) * (1.0 - step(0.76, gbHs)) * gbBurn;
        float gbFlick = 0.8 + 0.2 * sin(v_GbTime * 0.005 + gbHs * 40.0);
        vec3 gbHot = (gbBurnS > 0.5 ? mix(vec3(0.10, 0.60, 0.90), vec3(0.60, 0.95, 1.0), gbH2)
                                    : mix(vec3(1.0, 0.35, 0.04), vec3(1.0, 0.82, 0.25), gbH2)) * gbFlick;
        float gbStrength = max(gbEmit * smoothstep(0.35, 0.60, gbPeak), max(gbCyan, gbViolet)) * gbSolid;
        gbStrength = max(gbStrength, gbEmber);
        // graded mark: alpha = 0.3 + 0.4 * strength (smooth, so it does not flicker when mipmaps change the colours)
        fragColor.a = mix(fragColor.a, 0.3 + 0.4 * gbStrength, step(0.08, gbStrength));
        // glowing pixels and level-15 emitters: flat colour, no side shading, no fog
        fragColor.rgb = mix(fragColor.rgb, gbTexel.rgb, smoothstep(0.1, 0.5, gbStrength));
        fragColor.rgb = mix(fragColor.rgb * (1.0 - 0.7 * gbChar), gbHot, gbEmber);
    }""";
}
