package com.aetherteam.aether.block.portal;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;

/** Stub of The Aether 1.21.1-1.5.10 (only what this mod uses). */
public class AetherPortalShape {
    public AetherPortalShape(LevelAccessor level, BlockPos bottomLeft, Direction.Axis axis) {
        throw new AssertionError("stub");
    }

    /** A frame of {@code aether:aether_portal_blocks} around {@code bottomLeft} with nothing inside yet. */
    public static Optional<AetherPortalShape> findEmptyAetherPortalShape(LevelAccessor level, BlockPos bottomLeft,
            Direction.Axis axis) {
        throw new AssertionError("stub");
    }

    public boolean isValid() {
        throw new AssertionError("stub");
    }

    public void createPortalBlocks() {
        throw new AssertionError("stub");
    }
}
