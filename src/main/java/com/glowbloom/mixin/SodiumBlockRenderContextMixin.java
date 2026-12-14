package com.glowbloom.mixin;

import com.glowbloom.config.GlowBloomConfig;
import net.caffeinemc.mods.sodium.client.model.light.LightMode;
import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.caffeinemc.mods.sodium.client.render.model.SodiumShadeMode;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * Light-emitting blocks (light level 3+ by default, configurable) and quads with light_emission 15 are drawn completely flat:
 * full-bright lightmap, no ambient occlusion and no side shading.
 * Written against Sodium 0.9.3 for Minecraft 26.3; if the target is missing the mixin is simply skipped.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext", remap = false)
public abstract class SodiumBlockRenderContextMixin {
    @Shadow
    protected BlockState state;

    @Shadow
    @Final
    protected QuadLightData quadLightData;

    @Inject(method = "shadeQuad", at = @At("RETURN"), require = 0)
    private void glowbloom$tagEmitters(MutableQuadViewImpl quad, LightMode lightMode, boolean emissive,
                                       SodiumShadeMode shadeMode, CallbackInfo ci) {
        boolean stateEmitter = this.state != null && this.state.getLightEmission() >= GlowBloomConfig.get().minEmission;
        if (!emissive && !stateEmitter) {
            return;
        }
        if (emissive) {
            // light_emission model overlays (ores): flat and fully bright
            Arrays.fill(this.quadLightData.br, 1.0f);
        }
        for (int i = 0; i < 4; i++) {
            if (emissive) {
                quad.setLight(i, LightCoordsUtil.FULL_BRIGHT);
            }
            // tag: vertex alpha 254/255, the terrain shader reads it as "light source"; the shader then
            // makes only the bright pixels (embers, lamp glass, ore specks) glow and flat
            quad.setColor(i, (quad.baseColor(i) & 0x00FFFFFF) | 0xFE000000);
        }
    }
}
