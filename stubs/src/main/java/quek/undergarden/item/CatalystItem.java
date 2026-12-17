package quek.undergarden.item;

import java.util.Optional;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.LevelAccessor;
import quek.undergarden.block.portal.UndergardenPortalShape;

/** Stub of The Undergarden 1.21.1-0.9.7 (only what this mod uses). */
public class CatalystItem extends Item {
    public CatalystItem(Item.Properties properties) {
        super(properties);
        throw new AssertionError("stub");
    }

    /** The frame around {@code pos} along {@code axis}, or the other axis, that passes {@code shape}. */
    public static Optional<UndergardenPortalShape> findPortalShape(LevelAccessor accessor, BlockPos pos,
            Predicate<UndergardenPortalShape> shape, Direction.Axis axis) {
        throw new AssertionError("stub");
    }
}
