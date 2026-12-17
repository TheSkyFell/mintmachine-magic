package com.hollingsworth.arsnouveau.api.util;

import java.util.List;

import com.hollingsworth.arsnouveau.api.source.ISpecialSourceProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Stub of Ars Nouveau 1.21.1-5.14.0 (only what this mod uses). */
public class SourceUtil {
    /** Source Jars (and other Source providers) holding any Source within {@code range} blocks of {@code pos}. */
    public static List<ISpecialSourceProvider> canTakeSource(BlockPos pos, Level world, int range) {
        throw new AssertionError("stub");
    }

    /**
     * Takes {@code source} from the providers within {@code range} of {@code pos}, from as many as it needs, with Ars
     * Nouveau's Source particles flying to {@code particlesTo}; all or nothing (null if there isn't enough).
     */
    public static List<ISpecialSourceProvider> takeSourceMultipleWithParticles(BlockPos pos, BlockPos particlesTo,
            Level level, int range, int source) {
        throw new AssertionError("stub");
    }
}
