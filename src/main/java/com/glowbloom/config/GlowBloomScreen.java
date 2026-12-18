package com.glowbloom.config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.LabelOption;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.ColorControllerBuilder;
import dev.isxander.yacl3.api.controller.FloatSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Settings screen (needs YetAnotherConfigLib + Mod Menu to open). */
public final class GlowBloomScreen {
    private GlowBloomScreen() {}

    /** Settings that need the resource reload / chunk rebuild; fog does not. */
    private static int visualHash(GlowBloomConfig c) {
        return Objects.hash(c.enabled, c.intensity, c.spread, c.sourceBoost, c.minEmission, c.fallback, c.foam, c.burn, c.lavaFoam, c.overlayReplacesAuto);
    }

    public static Screen create(Screen parent) {
        GlowBloomConfig cfg = GlowBloomConfig.get();
        GlowBloomConfig def = new GlowBloomConfig();
        int before = visualHash(cfg);

        // ---------------- Bloom ----------------
        Option<Boolean> enabled = tick("Увімкнено", "Вмикає й вимикає весь ефект.", def.enabled, () -> cfg.enabled, v -> cfg.enabled = v);
        Option<Float> intensity = slider("Сила світіння",
                "Загальна сила bloom. Менше значення дає чіткіші пікселі.",
                def.intensity, () -> cfg.intensity, v -> cfg.intensity = v, 0.0f, 3.0f, 0.05f);
        Option<Float> spread = slider("Розмиття (радіус)",
                "Наскільки далеко розходиться ореол. 0 - тільки вузьке сяйво.",
                def.spread, () -> cfg.spread, v -> cfg.spread = v, 0.0f, 2.0f, 0.05f);
        Option<Float> boost = slider("Яскравість джерел (руди, лава, глоустоун)",
                "Наскільки яскраво світні пікселі потрапляють у bloom (ця яскравість може бути у кілька разів вищою за біле). Більше значення дає більший і яскравіший ореол.",
                def.sourceBoost, () -> cfg.sourceBoost, v -> cfg.sourceBoost = v, 0.5f, 10.0f, 0.1f);
        Option<Integer> minEmission = Option.<Integer>createBuilder()
                .name(Component.literal("Мін. світіння блока для плоского вигляду"))
                .description(OptionDescription.of(Component.literal(
                        "Блоки, що світять на цей рівень або яскравіше, мають яскраві пікселі без бокового затінення. 3 охоплює магму, 15 - лише найяскравіші.")))
                .binding(def.minEmission, () -> cfg.minEmission, v -> cfg.minEmission = v)
                .controller(o -> IntegerSliderControllerBuilder.create(o).range(1, 15).step(1))
                .build();
        Option<Float> fallback = slider("Світіння яскравих предметів",
                "Запасний режим для яскравих речей, які не позначені як світні. 0 - вимкнено.",
                def.fallback, () -> cfg.fallback, v -> cfg.fallback = v, 0.0f, 1.0f, 0.05f);

        ConfigCategory bloom = ConfigCategory.createBuilder()
                .name(Component.literal("Bloom"))
                .option(enabled).option(intensity).option(spread).option(boost).option(minEmission).option(fallback)
                .build();

        // ---------------- Water and fire ----------------
        Option<Boolean> foam = tick("Піна на воді",
                "Піна біля берега. Текстура: config/glowbloom/water_foam.png (після зміни F3+T). Чанки перебудовуються.",
                def.foam, () -> cfg.foam, v -> cfg.foam = v);
        Option<Boolean> lavaFoam = tick("Край лави (кірка)",
                "Намальований край біля берега лави. Текстура: config/glowbloom/lava_foam.png (F3+T після зміни).",
                def.lavaFoam, () -> cfg.lavaFoam, v -> cfg.lavaFoam = v);
        Option<Boolean> replace = tick("Накладки замінюють авто-світіння",
                "Для блоків з намальованою накладкою (мідні лампи, піч, гарбуз...) світяться лише намальовані пікселі.",
                def.overlayReplacesAuto, () -> cfg.overlayReplacesAuto, v -> cfg.overlayReplacesAuto = v);
        Option<Boolean> burn = tick("Підпалини від вогню",
                "Коли вогонь торкається дерева, листя чи вовни, на сусідній грані з'являється жар і обвуглені плями.",
                def.burn, () -> cfg.burn, v -> cfg.burn = v);

        ConfigCategory world = ConfigCategory.createBuilder()
                .name(Component.literal("Вода і вогонь"))
                .option(foam).option(lavaFoam).option(burn).option(replace)
                .build();

        // ---------------- Fog by biome ----------------
        ConfigCategory.Builder fog = ConfigCategory.createBuilder()
                .name(Component.literal("Туман за біомом"))
                .option(tick("Туман за біомом",
                        "Вмикає свій колір і густоту туману в біомах, де його увімкнено нижче. Застосовується одразу.",
                        def.fogEnabled, () -> cfg.fogEnabled, v -> cfg.fogEnabled = v));

        String current = currentBiomeId();
        if (current != null) {
            fog.group(biomeGroup(cfg, current, "Поточний біом: " + current, false));
        } else {
            fog.option(LabelOption.create(Component.literal("Зайди у світ, щоб налаштувати біом, у якому ти стоїш.")));
        }
        for (String name : BiomeFog.ALL) {
            fog.group(biomeGroup(cfg, "minecraft:" + name, name, true));
        }

        return YetAnotherConfigLib.createBuilder()
                .title(Component.literal("GlowBloom"))
                .category(bloom)
                .category(world)
                .category(fog.build())
                .save(() -> {
                    cfg.save();
                    // the bloom uniforms are read when the post effect is built, and foam/fire are baked into
                    // the chunk meshes, so those need a resource reload; fog changes apply immediately
                    if (visualHash(cfg) != before) {
                        Minecraft.getInstance().reloadResourcePacks();
                    }
                })
                .build()
                .generateScreen(parent);
    }

    private static String currentBiomeId() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return null;
        }
        try {
            return mc.level.getBiome(mc.player.blockPosition()).getRegisteredName();
        } catch (Exception e) {
            return null;
        }
    }

    private static OptionGroup biomeGroup(GlowBloomConfig cfg, String id, String title, boolean collapsed) {
        BiomeFog bf = cfg.biomeFog.computeIfAbsent(id, BiomeFog::defaults);
        BiomeFog def = BiomeFog.defaults(id);

        Option<Boolean> on = tick("Свій туман", "Увімкнути власний туман у цьому біомі.",
                def.enabled, () -> bf.enabled, v -> bf.enabled = v);
        Option<Color> color = Option.<Color>createBuilder()
                .name(Component.literal("Колір туману"))
                .description(OptionDescription.of(Component.literal("Колір, у який забарвлюється туман.")))
                .binding(new Color(def.color), () -> new Color(bf.color), v -> bf.color = v.getRGB() & 0xFFFFFF)
                .controller(o -> ColorControllerBuilder.create(o).allowAlpha(false))
                .build();
        Option<Float> density = slider("Густота",
                "1 - як у грі, 2 - туман починається вдвічі ближче.",
                def.density, () -> bf.density, v -> bf.density = v, 1.0f, 5.0f, 0.1f);
        Option<Float> strength = slider("Сила кольору",
                "Скільки кольору біома замінює звичайний колір туману.",
                def.strength, () -> bf.strength, v -> bf.strength = v, 0.0f, 1.0f, 0.05f);

        return OptionGroup.createBuilder()
                .name(Component.literal(title))
                .collapsed(collapsed)
                .option(on).option(color).option(density).option(strength)
                .build();
    }

    private static Option<Boolean> tick(String name, String desc, boolean def, Supplier<Boolean> getter, Consumer<Boolean> setter) {
        return Option.<Boolean>createBuilder()
                .name(Component.literal(name))
                .description(OptionDescription.of(Component.literal(desc)))
                .binding(def, getter, setter)
                .controller(TickBoxControllerBuilder::create)
                .build();
    }

    private static Option<Float> slider(String name, String desc, float def, Supplier<Float> getter,
                                        Consumer<Float> setter, float min, float max, float step) {
        return Option.<Float>createBuilder()
                .name(Component.literal(name))
                .description(OptionDescription.of(Component.literal(desc)))
                .binding(def, getter, setter)
                .controller(o -> FloatSliderControllerBuilder.create(o).range(min, max).step(step))
                .build();
    }
}
