package com.mintmachine.magic.gates;

import com.hollingsworth.arsnouveau.api.source.ISpecialSourceProvider;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Ars Nouveau's Source Jars, kept in their own class so nothing touches Ars Nouveau when it isn't installed. */
final class ArsSource {
    private ArsSource() {}

    /**
     * Takes {@code cost} Source from the jars within {@code radius} blocks of {@code pos}, from as many as it needs,
     * with Ars Nouveau's Source particles flowing to the portal; all or nothing.
     */
    static boolean take(Level level, BlockPos pos, int radius, int cost) {
        return SourceUtil.takeSourceMultipleWithParticles(pos, pos, level, radius, cost) != null;
    }

    /** The Source the jars within {@code radius} blocks hold together. */
    static long have(Level level, BlockPos pos, int radius) {
        long total = 0;
        for (ISpecialSourceProvider p : SourceUtil.canTakeSource(pos, level, radius)) {
            total += Math.max(0, p.getSource().getSource());
        }
        return total;
    }
}
