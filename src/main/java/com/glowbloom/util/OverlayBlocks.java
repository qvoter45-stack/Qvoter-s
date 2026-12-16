package com.glowbloom.util;

import net.minecraft.world.level.block.state.BlockState;

/** Blocks that have hand-drawn glow overlays; for them the automatic per-pixel glow can be switched off. */
public final class OverlayBlocks {
    private OverlayBlocks() {}

    public static boolean has(BlockState state) {
        String id = state.getBlock().getDescriptionId();
        return id.contains("copper_bulb")
                || id.equals("block.minecraft.crying_obsidian")
                || id.equals("block.minecraft.furnace")
                || id.equals("block.minecraft.jack_o_lantern")
                || id.equals("block.minecraft.redstone_lamp")
                || id.equals("block.minecraft.respawn_anchor")
                || id.equals("block.minecraft.sculk_catalyst");
    }
}
