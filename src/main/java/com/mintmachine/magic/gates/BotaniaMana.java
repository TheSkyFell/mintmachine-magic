package com.mintmachine.magic.gates;

import java.util.List;

import com.mintmachine.magic.twilight.TwilightPortal;
import com.mintmachine.magic.twilight.TwilightRules;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import velrondevs.botania.api.mana.ManaPool;

/** Botania's Mana Pools, kept in their own class so nothing touches Botania when it isn't installed. */
final class BotaniaMana {
    private BotaniaMana() {}

    /**
     * Takes {@code cost} mana from the Mana Pools within {@code radius} blocks of {@code pos}, fullest first; all or
     * nothing. Returns -1 when it was taken, otherwise the mana the pools hold together.
     */
    static long take(Level level, BlockPos pos, int radius, long cost) {
        List<ManaPool> pools = TwilightPortal.pools(level, pos, radius);
        int[] mana = new int[pools.size()];
        long have = 0;
        for (int i = 0; i < mana.length; i++) {
            mana[i] = Math.max(0, pools.get(i).getCurrentMana());
            have += mana[i];
        }
        int[] take = TwilightRules.drain(mana, cost);
        if (take == null) {
            return have;
        }
        for (int i = 0; i < take.length; i++) {
            if (take[i] > 0) {
                pools.get(i).receiveMana(-take[i]);
            }
        }
        return -1;
    }
}
