package com.glowbloom.mixin;

import net.caffeinemc.mods.sodium.client.model.color.ColorProvider;
import net.caffeinemc.mods.sodium.client.model.light.LightPipeline;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadViewMutable;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/** Lava is a light source: flat, fully bright, tagged for the glow shader. Sodium 0.9.3 / MC 26.3. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
public abstract class SodiumFluidRendererMixin {
    @Shadow
    @Final
    private int[] quadColors;

    @Shadow
    @Final
    private float[] brightness;

    @Inject(method = "updateQuad", at = @At("RETURN"), require = 0)
    private void glowbloom$flatLava(ModelQuadViewMutable quad, LevelSlice level, BlockPos pos, LightPipeline lighter,
                                    Direction dir, ModelQuadFacing facing, float brightness,
                                    ColorProvider<FluidState> colorProvider, FluidState fluidState, CallbackInfo ci) {
        if (!fluidState.is(FluidTags.LAVA)) {
            return;
        }
        Arrays.fill(this.brightness, 1.0f);
        for (int i = 0; i < 4; i++) {
            this.quadColors[i] = (this.quadColors[i] & 0x00FFFFFF) | 0xFE000000;
        }
    }
}
