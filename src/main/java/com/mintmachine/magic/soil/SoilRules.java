package com.mintmachine.magic.soil;

import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The plain-Java parts of Hexed and Charmed Soil (tested without the game), modelled on Mob Grinding Utils' Dreadful
 * and Delightful Dirt but named apart from them: each spawns this biome's mobs on top, Hexed its monsters and Charmed
 * its animals, while a player is near and until enough of them stand around it. Hexed Soil stops in bright light and
 * burns back to plain dirt under the daytime sky.
 */
public final class SoilRules {
    private SoilRules() {}

    public enum Kind {
        HEXED, CHARMED
    }

    /** Why a try didn't spawn anything (or {@link #SPAWNED}). */
    public enum Outcome {
        SPAWNED, OFF, PEACEFUL, NO_PLAYER, TOO_BRIGHT, CROWDED, NOTHING_FITS, CANCELLED, UNLUCKY
    }

    /**
     * @param spawnChance       chance that a try goes ahead (0 to 1)
     * @param tries             tries for each random tick, on average (1 to 20)
     * @param playerRange       a player has to be within this many blocks (0: no player needed)
     * @param nearbyRadius      mobs of the soil's kind within this many blocks count toward its cap
     * @param hexedCap          Hexed Soil stops while this many monsters are near
     * @param charmedCap        Charmed Soil stops while this many animals are near
     * @param hexedStoppedLight light (block or sky, at the spawn spot) at or above which Hexed Soil stops
     * @param hexedBurns        Hexed Soil turns to dirt when a random tick finds it under the daytime sky
     * @param stopTeleports     mobs standing on either soil can't teleport (endermen, shulkers, chorus fruit)
     */
    public record Settings(double spawnChance, double tries, int playerRange, int nearbyRadius, int hexedCap,
            int charmedCap, int hexedStoppedLight, boolean hexedBurns, boolean stopTeleports) {
        public int cap(Kind kind) {
            return kind == Kind.HEXED ? hexedCap : charmedCap;
        }
    }

    public static final Settings DEFAULTS = new Settings(1.0, 2.0, 32, 8, 8, 8, 10, true, true);

    /** What one random tick finds around the block. */
    public record Facts(boolean spawningOn, boolean peaceful, boolean playerNear, int light, int nearby,
            double roll) {}

    /**
     * True if this try is followed by another one a little later. Chances are such that a random tick leads to
     * {@code tries} tries on average, itself included. {@code roll} is a random number from 0 to 1.
     */
    public static boolean again(Settings s, double roll) {
        return roll < 1.0 - 1.0 / s.tries();
    }

    /** True if a mob standing on either soil is kept from teleporting (players never are). */
    public static boolean pinned(Settings s, boolean isMob, boolean onSoil) {
        return s.stopTeleports() && isMob && onSoil;
    }

    /** True if Hexed Soil under the open sky by day turns to dirt. Charmed Soil never does. */
    public static boolean burns(Kind kind, Settings s, boolean isDay, boolean seesSky) {
        return kind == Kind.HEXED && s.hexedBurns() && isDay && seesSky;
    }

    /**
     * {@link Outcome#SPAWNED} if a mob may be spawned now (the mob itself still has to fit on top), otherwise the first
     * rule that stops it. {@code roll} is a random number from 0 to 1.
     */
    public static Outcome check(Kind kind, Settings s, Facts f) {
        if (!f.spawningOn()) {
            return Outcome.OFF;
        }
        if (kind == Kind.HEXED && f.peaceful()) {
            return Outcome.PEACEFUL;
        }
        if (f.roll() >= s.spawnChance()) {
            return Outcome.UNLUCKY;
        }
        if (!f.playerNear()) {
            return Outcome.NO_PLAYER;
        }
        if (kind == Kind.HEXED && f.light() >= s.hexedStoppedLight()) {
            return Outcome.TOO_BRIGHT;
        }
        if (f.nearby() >= s.cap(kind)) {
            return Outcome.CROWDED;
        }
        return Outcome.SPAWNED;
    }

    /** Reads the settings; a missing or wrongly typed value keeps its default and is named in {@code problems}. */
    public static Settings read(JsonObject o, List<String> problems) {
        Settings d = DEFAULTS;
        double chance = number(o, "spawn_chance", d.spawnChance(), problems);
        if (chance < 0 || chance > 1) {
            problems.add("spawn_chance should be from 0 to 1");
            chance = d.spawnChance();
        }
        double tries = number(o, "tries_per_random_tick", d.tries(), problems);
        if (tries < 1 || tries > 20) {
            problems.add("tries_per_random_tick should be from 1 to 20");
            tries = d.tries();
        }
        return new Settings(chance, tries,
                whole(o, "player_range", d.playerRange(), 0, 256, problems),
                whole(o, "nearby_radius", d.nearbyRadius(), 1, 64, problems),
                whole(o, "hexed_cap", d.hexedCap(), 0, 256, problems),
                whole(o, "charmed_cap", d.charmedCap(), 0, 256, problems),
                whole(o, "hexed_stopped_by_light", d.hexedStoppedLight(), 0, 16, problems),
                bool(o, "hexed_burns_in_daylight", d.hexedBurns(), problems),
                bool(o, "mobs_on_soil_cant_teleport", d.stopTeleports(), problems));
    }

    public static JsonObject toJson(Settings s) {
        JsonObject o = new JsonObject();
        o.addProperty("spawn_chance", s.spawnChance());
        o.addProperty("tries_per_random_tick", s.tries());
        o.addProperty("player_range", s.playerRange());
        o.addProperty("nearby_radius", s.nearbyRadius());
        o.addProperty("hexed_cap", s.hexedCap());
        o.addProperty("charmed_cap", s.charmedCap());
        o.addProperty("hexed_stopped_by_light", s.hexedStoppedLight());
        o.addProperty("hexed_burns_in_daylight", s.hexedBurns());
        o.addProperty("mobs_on_soil_cant_teleport", s.stopTeleports());
        return o;
    }

    private static double number(JsonObject o, String key, double fallback, List<String> problems) {
        JsonElement e = value(o, key);
        if (e == null) {
            return fallback;
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            return e.getAsDouble();
        }
        problems.add(key + " should be a number");
        return fallback;
    }

    private static int whole(JsonObject o, String key, int fallback, int min, int max, List<String> problems) {
        double v = number(o, key, fallback, problems);
        if (v != Math.rint(v) || v < min || v > max) {
            problems.add(key + " should be a whole number from " + min + " to " + max);
            return fallback;
        }
        return (int) v;
    }

    private static boolean bool(JsonObject o, String key, boolean fallback, List<String> problems) {
        JsonElement e = value(o, key);
        if (e == null) {
            return fallback;
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) {
            return e.getAsBoolean();
        }
        problems.add(key + " should be true or false");
        return fallback;
    }

    /** The value at {@code key}; a missing key or JSON null gives null (the default). */
    private static JsonElement value(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? null : e;
    }
}
