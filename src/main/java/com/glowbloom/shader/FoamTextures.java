package com.glowbloom.shader;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Foam textures: 16 pixels wide (along the shore), 4 rows per frame (row 0 touches the shore), frames stacked
 * downwards. A pixel with alpha 0 is not drawn. config/glowbloom/NAME.png overrides the one in the mod, so the
 * textures can be redrawn and applied with F3+T, without rebuilding the mod.
 *
 * The picture is turned into a tiny GLSL table: a palette of up to 7 colours and 3 bits per pixel
 * (two 32-bit words per row), which is far cheaper for the GPU than a 16x16x4 colour array.
 */
public final class FoamTextures {
    private static final Logger LOGGER = LoggerFactory.getLogger("glowbloom");
    private static final int MAX_FRAMES = 16;
    private static final Map<String, String> CACHE = new HashMap<>();
    private static long cacheKey = Long.MIN_VALUE;

    private FoamTextures() {}

    /** GLSL declarations for the requested foams (P = water, L = lava). */
    public static synchronized String glsl(boolean water, boolean lava) {
        long key = stamp("water_foam") * 31 + stamp("lava_foam");
        if (key != cacheKey) {
            CACHE.clear();
            cacheKey = key;
        }
        String id = (water ? "W" : "") + (lava ? "L" : "");
        return CACHE.computeIfAbsent(id, k -> {
            StringBuilder sb = new StringBuilder();
            if (water) {
                sb.append(block("W", "water_foam")).append('\n');
            }
            if (lava) {
                sb.append(block("L", "lava_foam")).append('\n');
            }
            return sb.toString();
        });
    }

    private static long stamp(String name) {
        try {
            Path p = FabricLoader.getInstance().getConfigDir().resolve("glowbloom").resolve(name + ".png");
            return Files.exists(p) ? Files.getLastModifiedTime(p).toMillis() ^ Files.size(p) : 0L;
        } catch (Exception e) {
            return 0L;
        }
    }

    private static String block(String p, String name) {
        BufferedImage img = load(name);
        int frames = img == null ? 1 : img.getHeight() / 4;
        int rows = frames * 4;
        List<Integer> palette = new ArrayList<>(); // argb
        int[][] idx = new int[rows][16];
        if (img != null) {
            Map<Integer, Integer> counts = new LinkedHashMap<>();
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < 16; x++) {
                    int argb = img.getRGB(x, y);
                    if (((argb >>> 24) & 255) > 4) {
                        counts.merge(argb, 1, Integer::sum);
                    }
                }
            }
            Map<Integer, Integer> remap = quantize(counts, 7, palette);
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < 16; x++) {
                    int argb = img.getRGB(x, y);
                    idx[y][x] = ((argb >>> 24) & 255) > 4 ? remap.get(argb) + 1 : 0;
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("const int GB_").append(p).append("FRAMES = ").append(frames).append(";\n");
        sb.append("const vec4 GB_").append(p).append("PAL[8] = vec4[8](vec4(0.0,0.0,0.0,0.0)");
        for (int i = 0; i < 7; i++) {
            if (i < palette.size()) {
                int c = palette.get(i);
                sb.append(String.format(Locale.ROOT, ",vec4(%.4f,%.4f,%.4f,%.4f)",
                        ((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, ((c >>> 24) & 255) / 255f));
            } else {
                sb.append(",vec4(0.0,0.0,0.0,0.0)");
            }
        }
        sb.append(");\n");
        sb.append("const uint GB_").append(p).append("ROW[").append(rows * 2).append("] = uint[").append(rows * 2).append("](");
        for (int y = 0; y < rows; y++) {
            long a = 0;
            long b = 0;
            for (int x = 0; x < 16; x++) {
                if (x < 10) {
                    a |= (long) idx[y][x] << (3 * x);
                } else {
                    b |= (long) idx[y][x] << (3 * (x - 10));
                }
            }
            if (y > 0) {
                sb.append(',');
            }
            sb.append(a).append("u,").append(b).append('u');
        }
        sb.append(");");
        return sb.toString();
    }

    /** Reduces the colours to at most {@code max}, merging the closest pair; fills {@code palette}, returns argb -> palette index. */
    private static Map<Integer, Integer> quantize(Map<Integer, Integer> counts, int max, List<Integer> palette) {
        List<int[]> cl = new ArrayList<>(); // {argb, count}
        Map<Integer, Integer> owner = new HashMap<>(); // original argb -> index in cl
        for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
            owner.put(e.getKey(), cl.size());
            cl.add(new int[]{e.getKey(), e.getValue()});
        }
        boolean[] dead = new boolean[cl.size()];
        int alive = cl.size();
        int[] parent = new int[cl.size()];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        while (alive > max) {
            int bi = -1, bj = -1;
            long best = Long.MAX_VALUE;
            for (int i = 0; i < cl.size(); i++) {
                if (dead[i]) continue;
                for (int j = i + 1; j < cl.size(); j++) {
                    if (dead[j]) continue;
                    long d = dist(cl.get(i)[0], cl.get(j)[0]);
                    if (d < best) { best = d; bi = i; bj = j; }
                }
            }
            int[] x = cl.get(bi);
            int[] y = cl.get(bj);
            int n = x[1] + y[1];
            int merged = 0;
            for (int sh = 0; sh <= 24; sh += 8) {
                int v = (int) Math.round((((x[0] >>> sh) & 255) * (double) x[1] + ((y[0] >>> sh) & 255) * (double) y[1]) / n);
                merged |= (v & 255) << sh;
            }
            x[0] = merged;
            x[1] = n;
            dead[bj] = true;
            parent[bj] = bi;
            alive--;
        }
        Map<Integer, Integer> slot = new HashMap<>();
        for (int i = 0; i < cl.size(); i++) {
            if (!dead[i]) {
                slot.put(i, palette.size());
                palette.add(cl.get(i)[0]);
            }
        }
        Map<Integer, Integer> result = new HashMap<>();
        for (Map.Entry<Integer, Integer> e : owner.entrySet()) {
            int r = e.getValue();
            while (parent[r] != r) {
                r = parent[r];
            }
            result.put(e.getKey(), slot.get(r));
        }
        return result;
    }

    private static long dist(int a, int b) {
        long d = 0;
        for (int sh = 0; sh <= 24; sh += 8) {
            long t = ((a >>> sh) & 255) - ((b >>> sh) & 255);
            d += t * t;
        }
        return d;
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
