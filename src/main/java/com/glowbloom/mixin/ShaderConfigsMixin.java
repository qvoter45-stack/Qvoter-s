package com.glowbloom.mixin;

import com.glowbloom.shader.SodiumShaderPatcher;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderManager.Configs.class)
public abstract class ShaderConfigsMixin {
    @Inject(method = "getShader", at = @At("RETURN"), cancellable = true)
    private void glowbloom$patchSodium(Identifier id, ShaderType type, CallbackInfoReturnable<String> cir) {
        String src = cir.getReturnValue();
        if (src == null) {
            return;
        }
        String patched = SodiumShaderPatcher.patch(id.toString(), type.name(), src);
        if (patched != src) {
            cir.setReturnValue(patched);
        }
    }
}
