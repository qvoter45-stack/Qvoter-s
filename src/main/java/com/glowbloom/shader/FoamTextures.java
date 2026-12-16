package com.glowbloom.shader;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Foam textures: 16 pixels wide (along the shore), 4 rows per frame (row 0 touches the shore), frames stacked
 * downwards. A pixel with alpha 0 is not drawn. config/glowbloom/<name>.png overrides the one in the mod, so the
 * textures can be redrawn and applied with F3+T, without rebuilding the mod.
 */
public final class FoamTextures {
    private static final Logger LOGGER = LoggerFactory.getLogger("glowbloom");
    private static final int MAX_FRAMES = 16;

    private FoamTextures() {}

    /** GLSL declarations of GB_WFOAM / GB_LFOAM and their frame counts. */
    public static String glsl() {
        return block("GB_WFOAM", "GB_WFRAMES", "water_foam") + "\n" + block("GB_LFOAM", "GB_LFRAMES", "lava_foam");
    }

    private static String block(String arr, String frames, String name) {
        BufferedImage img = load(name);
        int f = 1;
        if (img != null) {
            f = img.getHeight() / 4;
        }
        StringBuilder sb = new StringBuilder();
        int n = 16 * 4 * f;
        sb.append("const int ").append(frames).append(" = ").append(f).append(";\n");
        sb.append("const vec4 ").append(arr).append("[").append(n).append("] = vec4[").append(n).append("](");
        for (int i = 0; i < n; i++) {
            int x = i % 16;
            int y = i / 16; // row inside the whole image: frame * 4 + row
            int argb = img == null ? 0 : img.getRGB(x, y);
            float a = ((argb >>> 24) & 255) / 255f;
            float r = ((argb >> 16) & 255) / 255f;
            float g = ((argb >> 8) & 255) / 255f;
            float b = (argb & 255) / 255f;
            if (i > 0) {
                sb.append(',');
            }
            sb.append(String.format(Locale.ROOT, "vec4(%.4f,%.4f,%.4f,%.4f)", r, g, b, a));
        }
        sb.append(");");
        return sb.toString();
    }

    private static BufferedImage load(String name) {
        try {
            Path cfgDir = FabricLoader.getInstance().getConfigDir().resolve("glowbloom");
            Path cfg = cfgDir.resolve(name + ".png");
            if (!Files.exists(cfg)) {
                // first run: put the default next to the config so it can be edited
                try (InputStream in = jar(name)) {
                    if (in != null) {
                        Files.createDirectories(cfgDir);
                        Files.copy(in, cfg);
                    }
                } catch (Exception ignored) {
                    // best effort
                }
            }
            BufferedImage img = null;
            String source = "none";
            if (Files.exists(cfg)) {
                img = ImageIO.read(cfg.toFile());
                source = "config";
            }
            if (!valid(img)) {
                if (img != null) {
                    LOGGER.warn("[glowbloom] {}.png in config is invalid (need width 16, height = 4 * frames); using the built-in one", name);
                }
                try (InputStream in = jar(name)) {
                    img = in == null ? null : ImageIO.read(in);
                    source = "mod";
                }
            }
            if (!valid(img)) {
                return null;
            }
            LOGGER.info("[glowbloom] foam texture {}: {} frame(s), from {}", name, img.getHeight() / 4, source);
            return img;
        } catch (Exception e) {
            LOGGER.warn("[glowbloom] could not load foam texture {}: {}", name, e.toString());
            return null;
        }
    }

    private static boolean valid(BufferedImage img) {
        return img != null && img.getWidth() == 16 && img.getHeight() >= 4 && img.getHeight() % 4 == 0
                && img.getHeight() / 4 <= MAX_FRAMES;
    }

    private static InputStream jar(String name) throws Exception {
        var mod = FabricLoader.getInstance().getModContainer("glowbloom");
        if (mod.isEmpty()) {
            return null;
        }
        var path = mod.get().findPath("assets/glowbloom/foam/" + name + ".png");
        return path.isPresent() ? Files.newInputStream(path.get()) : null;
    }
}
