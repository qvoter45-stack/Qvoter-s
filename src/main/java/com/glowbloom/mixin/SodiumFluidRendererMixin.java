package com.glowbloom.mixin;

import net.caffeinemc.mods.sodium.client.model.color.ColorProvider;
import net.caffeinemc.mods.sodium.client.model.light.LightPipeline;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadViewMutable;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import com.glowbloom.config.GlowBloomConfig;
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
        if (fluidState.is(FluidTags.LAVA)) {
            Arrays.fill(this.brightness, 1.0f);
            int lavaAlpha = 254; // plain light-source tag
            if (dir == Direction.UP && GlowBloomConfig.get().lavaFoam && GlowBloomConfig.get().enabled) {
                int lcode = 0;
                if (glowbloom$notLava(level, pos.offset(0, 0, -1))) lcode |= 1;
                if (glowbloom$notLava(level, pos.offset(0, 0, 1))) lcode |= 2;
                if (glowbloom$notLava(level, pos.offset(-1, 0, 0))) lcode |= 4;
                if (glowbloom$notLava(level, pos.offset(1, 0, 0))) lcode |= 8;
                if (lcode != 0) {
                    lavaAlpha = 240 - lcode; // shore code, the shader reads it and also treats it as a light source
                }
            }
            for (int i = 0; i < 4; i++) {
                this.quadColors[i] = (this.quadColors[i] & 0x00FFFFFF) | (lavaAlpha << 24);
            }
            return;
        }
        if (dir == Direction.UP && fluidState.is(FluidTags.WATER)) {
            GlowBloomConfig cfg = GlowBloomConfig.get();
            if (!cfg.enabled || !cfg.foam) {
                return;
            }
            // Foam: a 4-bit code says on which sides (N=1, S=2, W=4, E=8) the neighbour is not water.
            // It is stored in the vertex alpha (255 - code); the terrain shader draws the foam band from it.
            int code = 0;
            if (glowbloom$notWater(level, pos.offset(0, 0, -1))) code |= 1;
            if (glowbloom$notWater(level, pos.offset(0, 0, 1))) code |= 2;
            if (glowbloom$notWater(level, pos.offset(-1, 0, 0))) code |= 4;
            if (glowbloom$notWater(level, pos.offset(1, 0, 0))) code |= 8;
            if (code != 0) {
                for (int i = 0; i < 4; i++) {
                    this.quadColors[i] = (this.quadColors[i] & 0x00FFFFFF) | ((255 - code) << 24);
                }
            }
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean glowbloom$notLava(LevelSlice level, BlockPos p) {
        return !level.getBlockState(p).getFluidState().is(FluidTags.LAVA);
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean glowbloom$notWater(LevelSlice level, BlockPos p) {
        return !level.getBlockState(p).getFluidState().is(FluidTags.WATER);
    }
}
