package com.glowbloom.mixin;

import com.glowbloom.config.GlowBloomConfig;
import com.glowbloom.util.BurnTags;
import com.glowbloom.util.OverlayBlocks;
import net.caffeinemc.mods.sodium.client.model.light.LightMode;
import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.caffeinemc.mods.sodium.client.render.model.SodiumShadeMode;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.Blocks;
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
    protected BlockAndTintGetter level;

    @Shadow
    protected BlockPos pos;

    @Shadow
    @Final
    protected QuadLightData quadLightData;

    @Inject(method = "shadeQuad", at = @At("RETURN"), require = 0)
    private void glowbloom$tagEmitters(MutableQuadViewImpl quad, LightMode lightMode, boolean emissive,
                                       SodiumShadeMode shadeMode, CallbackInfo ci) {
        GlowBloomConfig cfg = GlowBloomConfig.get();
        boolean stateEmitter = this.state != null && this.state.getLightEmission() >= cfg.minEmission
                && !(cfg.overlayReplacesAuto && OverlayBlocks.has(this.state));
        if (!emissive && !stateEmitter) {
            glowbloom$tagBurning(quad);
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

    /**
     * A face of wood / leaves / wool that touches fire is tagged (vertex alpha 250/255, soul fire 248/255);
     * the terrain shader paints glowing embers and char on it.
     */
    @org.spongepowered.asm.mixin.Unique
    private void glowbloom$tagBurning(MutableQuadViewImpl quad) {
        GlowBloomConfig cfg = GlowBloomConfig.get();
        if (!cfg.enabled || !cfg.burn || this.state == null || this.level == null || this.pos == null) {
            return;
        }
        Direction face = quad.sodium$getLightFace();
        if (face == null) {
            return;
        }
        // cheapest test first: almost every neighbour is not fire
        BlockState nb = this.level.getBlockState(this.pos.relative(face));
        if (!nb.is(BlockTags.FIRE)) {
            return;
        }
        BlockState st = this.state;
        boolean burns = st.is(BurnTags.LOGS_THAT_BURN) || st.is(BlockTags.PLANKS) || st.is(BlockTags.LEAVES)
                || st.is(BlockTags.WOOL) || st.is(BlockTags.WOODEN_STAIRS) || st.is(BlockTags.WOODEN_SLABS)
                || st.is(BlockTags.WOODEN_FENCES);
        if (!burns) {
            return;
        }
        int alpha = nb.is(Blocks.SOUL_FIRE) ? 248 : 250;
        for (int i = 0; i < 4; i++) {
            quad.setColor(i, (quad.baseColor(i) & 0x00FFFFFF) | (alpha << 24));
        }
    }
}
