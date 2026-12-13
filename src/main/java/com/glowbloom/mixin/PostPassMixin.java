package com.glowbloom.mixin;

import com.glowbloom.config.GlowBloomConfig;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.UniformValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;
import java.util.Map;

/** Lets the settings menu change the bloom uniforms without editing the post_effect JSON. */
@Mixin(PostPass.class)
public abstract class PostPassMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static Map<String, List<UniformValue>> glowbloom$tune(Map<String, List<UniformValue>> groups) {
        return GlowBloomConfig.tune(groups);
    }
}
