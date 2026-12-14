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
            for (int i = 0; i < 4; i++) {
                this.quadColors[i] = (this.quadColors[i] & 0x00FFFFFF) | 0xFE000000;
            }
            return;
        }
        if (dir == Direction.UP && fluidState.is(FluidTags.WATER)) {
            GlowBloomConfig cfg = GlowBloomConfig.get();
            if (!cfg.enabled || !cfg.foam) {
                return;
            }
            // Foam: every corner of the top face that touches something other than water gets a "shore" value.
            // It is stored in the vertex alpha (255 = none, down to ~231 = full) and interpolated over the quad;
            // the terrain shader turns it into a ragged white band.
            int drop = Math.round(cfg.foamWidth * 24.0f);
            for (int i = 0; i < 4; i++) {
                int dx = quad.sodium$getX(i) > 0.5f ? 1 : -1;
                int dz = quad.sodium$getZ(i) > 0.5f ? 1 : -1;
                boolean shore = glowbloom$notWater(level, pos.offset(dx, 0, 0))
                        || glowbloom$notWater(level, pos.offset(0, 0, dz))
                        || glowbloom$notWater(level, pos.offset(dx, 0, dz));
                if (shore) {
                    int alpha = 255 - drop;
                    this.quadColors[i] = (this.quadColors[i] & 0x00FFFFFF) | (alpha << 24);
                }
            }
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean glowbloom$notWater(LevelSlice level, BlockPos p) {
        return !level.getBlockState(p).getFluidState().is(FluidTags.WATER);
    }
}
