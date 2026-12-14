package com.glowbloom.config;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.FloatSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Settings screen (needs YetAnotherConfigLib + Mod Menu to open). */
public final class GlowBloomScreen {
    private GlowBloomScreen() {}

    public static Screen create(Screen parent) {
        GlowBloomConfig cfg = GlowBloomConfig.get();
        GlowBloomConfig def = new GlowBloomConfig();

        Option<Boolean> enabled = Option.<Boolean>createBuilder()
                .name(Component.literal("Увімкнено"))
                .description(OptionDescription.of(Component.literal("Вмикає й вимикає весь bloom.")))
                .binding(def.enabled, () -> cfg.enabled, v -> cfg.enabled = v)
                .controller(TickBoxControllerBuilder::create)
                .build();

        Option<Float> intensity = slider("Сила світіння",
                "Загальна сила bloom. Менше значення дає чіткіші пікселі.",
                def.intensity, () -> cfg.intensity, v -> cfg.intensity = v, 0.0f, 3.0f, 0.05f);

        Option<Float> spread = slider("Розмиття (радіус)",
                "Наскільки далеко розходиться ореол. 0 - тільки вузьке сяйво.",
                def.spread, () -> cfg.spread, v -> cfg.spread = v, 0.0f, 2.0f, 0.05f);

        Option<Float> boost = slider("Яскравість джерел (руди, лава, глоустоун)",
                "Наскільки яскраво світні пікселі потрапляють у bloom.",
                def.sourceBoost, () -> cfg.sourceBoost, v -> cfg.sourceBoost = v, 0.3f, 3.0f, 0.05f);

        Option<Integer> minEmission = Option.<Integer>createBuilder()
                .name(Component.literal("Мін. світіння блока для плоского вигляду"))
                .description(OptionDescription.of(Component.literal(
                        "Блоки, що світять на цей рівень або яскравіше, малюються яскраво й без бокового затінення. 3 охоплює магму, 15 - лише найяскравіші.")))
                .binding(def.minEmission, () -> cfg.minEmission, v -> cfg.minEmission = v)
                .controller(o -> IntegerSliderControllerBuilder.create(o).range(1, 15).step(1))
                .build();

        Option<Boolean> foam = Option.<Boolean>createBuilder()
                .name(Component.literal("Піна на воді"))
                .description(OptionDescription.of(Component.literal("Біла піна біля берега. Після зміни чанки перебудовуються.")))
                .binding(def.foam, () -> cfg.foam, v -> cfg.foam = v)
                .controller(TickBoxControllerBuilder::create)
                .build();

        Option<Float> foamWidth = slider("Ширина піни",
                "Наскільки широка смуга піни біля берега.",
                def.foamWidth, () -> cfg.foamWidth, v -> cfg.foamWidth = v, 0.3f, 1.0f, 0.05f);

        Option<Float> fallback = slider("Світіння яскравих предметів",
                "Запасний режим для яскравих речей, які не позначені як світні. 0 - вимкнено.",
                def.fallback, () -> cfg.fallback, v -> cfg.fallback = v, 0.0f, 1.0f, 0.05f);

        return YetAnotherConfigLib.createBuilder()
                .title(Component.literal("GlowBloom"))
                .category(ConfigCategory.createBuilder()
                        .name(Component.literal("Bloom"))
                        .option(enabled)
                        .option(intensity)
                        .option(spread)
                        .option(boost)
                        .option(minEmission)
                        .option(fallback)
                        .option(foam)
                        .option(foamWidth)
                        .build())
                .save(() -> {
                    cfg.save();
                    // the uniforms are read when the post effect is built, so reload resources to apply
                    Minecraft.getInstance().reloadResourcePacks();
                })
                .build()
                .generateScreen(parent);
    }

    private static Option<Float> slider(String name, String desc, float def,
                                        java.util.function.Supplier<Float> getter,
                                        java.util.function.Consumer<Float> setter,
                                        float min, float max, float step) {
        return Option.<Float>createBuilder()
                .name(Component.literal(name))
                .description(OptionDescription.of(Component.literal(desc)))
                .binding(def, getter, setter)
                .controller(o -> FloatSliderControllerBuilder.create(o).range(min, max).step(step))
                .build();
    }
}
