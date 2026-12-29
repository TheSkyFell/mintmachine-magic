package com.mintmachine.magic.soil;

import java.util.List;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Blackout Glass (owner, 12-29: a glass "that blocks light", named apart from Chipped's Leaded Glass): clear to see
 * through, but it lets no light past, block light or sky light, like vanilla Tinted Glass. So a farm of Hexed Soil can be
 * watched through it and stays dark, and the soil under it never sees the sky.
 */
public class BlackoutGlassBlock extends TransparentBlock {
    public static final MapCodec<BlackoutGlassBlock> CODEC = simpleCodec(BlackoutGlassBlock::new);

    public BlackoutGlassBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends BlackoutGlassBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getMaxLightLevel();
    }

    /** How many tooltip lines (block.mintmachine_magic.&lt;id&gt;.tooltip.1, .2, ...) this glass has. */
    protected int tooltipLines() {
        return 1;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines,
            TooltipFlag flag) {
        for (int i = 1; i <= tooltipLines(); i++) {
            lines.add(Component.translatable(getDescriptionId() + ".tooltip." + i).withStyle(ChatFormatting.GRAY));
        }
    }
}
