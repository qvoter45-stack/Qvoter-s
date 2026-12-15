package com.glowbloom.mixin;

import com.glowbloom.fog.FogBlend;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void glowbloom$biomeFog(Camera camera, int renderDistanceInChunks, DeltaTracker deltaTracker,
                                    float darkenWorldAmount, ClientLevel level, CallbackInfoReturnable<FogData> cir) {
        if (camera.getFluidInCamera() != FogType.NONE) {
            return; // underwater / lava / powder snow keep their own fog
        }
        Vec3 p = camera.position();
        String id = level.getBiome(BlockPos.containing(p.x, p.y, p.z)).getRegisteredName();
        FogBlend.apply(cir.getReturnValue(), id);
    }
}
