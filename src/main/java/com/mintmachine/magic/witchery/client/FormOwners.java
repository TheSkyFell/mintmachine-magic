package com.mintmachine.magic.witchery.client;

import java.lang.reflect.Method;

import com.mintmachine.magic.MagicBalance;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Finds the player behind one of Witchery's (Just Another Witchery Remake) stand-in mobs. In wolf or werewolf form,
 * Witchery draws each player as a wolf or werewolf it keeps aside for them (never added to the level), through its
 * TransformationHandler: isWolf/getWolfEntity and isWerewolf/getWerewolf. Called by reflection, as Witchery's jar
 * can't be built against here; if those methods are ever gone, this logs once and finds nobody.
 */
final class FormOwners {
    private FormOwners() {}

    private static final String HANDLER = "dev.sterner.witchery.feature.transformation.TransformationHandler";

    private static Method isWolf;
    private static Method wolfOf;
    private static Method isWerewolf;
    private static Method werewolfOf;
    private static boolean looked;
    private static boolean broken;

    /** The player this stand-in wolf is drawing, or null if it's an ordinary wolf. */
    static Player wolfOwner(Entity standIn) {
        return find() ? owner(standIn, isWolf, wolfOf) : null;
    }

    /** The player this stand-in werewolf is drawing, or null if it's an ordinary werewolf. */
    static Player werewolfOwner(Entity standIn) {
        return find() ? owner(standIn, isWerewolf, werewolfOf) : null;
    }

    private static boolean find() {
        if (!looked) {
            looked = true;
            try {
                Class<?> handler = Class.forName(HANDLER);
                isWolf = handler.getMethod("isWolf", Player.class);
                wolfOf = handler.getMethod("getWolfEntity", Player.class);
                isWerewolf = handler.getMethod("isWerewolf", Player.class);
                werewolfOf = handler.getMethod("getWerewolf", Player.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                fail(e);
            }
        }
        return !broken;
    }

    private static Player owner(Entity standIn, Method is, Method of) {
        // Stand-ins are never in the level, so ordinary mobs cost one check
        if (standIn.isAddedToLevel()) {
            return null;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        try {
            for (AbstractClientPlayer player : level.players()) {
                if ((boolean) is.invoke(null, player) && of.invoke(null, player) == standIn) {
                    return player;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
        return null;
    }

    private static void fail(Throwable e) {
        if (!broken) {
            broken = true;
            MagicBalance.LOG.error("[Magic Balance] Witchery's transformation lookup failed ({}); wolf and werewolf "
                    + "forms won't show held items", e.toString());
        }
    }
}
