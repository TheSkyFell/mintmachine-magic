package com.mintmachine.magic.soil;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Reinforced Blackout Glass (owner, 12-29: "a version that can't be broken by mobs using crushed obsidian and the
 * blackout glass"): Blackout Glass that withstands explosions like obsidian (creepers, ghasts, the Wither's skulls),
 * is in the wither_immune and dragon_immune tags, and refuses every entity but a player that asks to break it
 * (NeoForge's canEntityDestroy, which the Wither, the dragon and griefing mobs check). Players mine it with a pickaxe.
 */
public class ReinforcedBlackoutGlassBlock extends BlackoutGlassBlock {
    public static final MapCodec<ReinforcedBlackoutGlassBlock> CODEC = simpleCodec(ReinforcedBlackoutGlassBlock::new);

    public ReinforcedBlackoutGlassBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<ReinforcedBlackoutGlassBlock> codec() {
        return CODEC;
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return entity instanceof Player;
    }

    @Override
    protected int tooltipLines() {
        return 2;
    }
}
