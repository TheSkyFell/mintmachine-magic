package com.hollingsworth.arsnouveau.api.source;

import net.minecraft.core.BlockPos;

/** Stub of Ars Nouveau 1.21.1-5.14.0 (only what this mod uses). */
public interface ISpecialSourceProvider {
    ISourceTile getSource();

    boolean isValid();

    BlockPos getCurrentPos();
}
