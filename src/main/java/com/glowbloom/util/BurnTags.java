package com.glowbloom.util;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/** Tag keys built from ids, so they compile whatever the Java constants are called. */
public final class BurnTags {
    public static final TagKey<Block> LOGS_THAT_BURN =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("minecraft", "logs_that_burn"));

    private BurnTags() {}
}
