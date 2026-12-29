package com.mintmachine.magic.dirt;

import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The plain-Java parts of Dreadful and Delightful Dirt (tested without the game), after Mob Grinding Utils' blocks of
 * the same names: each spawns this biome's mobs on top, Dreadful its monsters and Delightful its animals, while a player
 * is near and until enough of them stand around it. Dreadful Dirt stops in bright light and burns back to plain dirt
 * under the daytime sky.
 */
public final class DirtRules {
    private DirtRules() {}

    public enum Kind {
        DREADFUL, DELIGHTFUL
    }

    /** Why a try didn't spawn anything (or {@link #SPAWNED}). */
    public enum Outcome {
        SPAWNED, OFF, PEACEFUL, NO_PLAYER, TOO_BRIGHT, CROWDED, NOTHING_FITS, CANCELLED, UNLUCKY
    }

    /**
     * @param spawnChance          chance that a random tick tries to spawn (0 to 1)
     * @param playerRange          a player has to be within this many blocks (0: no player needed)
     * @param nearbyRadius         mobs of the dirt's kind within this many blocks count toward its cap
     * @param dreadfulCap          Dreadful Dirt stops while this many monsters are near
     * @param delightfulCap        Delightful Dirt stops while this many animals are near
     * @param dreadfulStoppedLight light (block or sky, at the spawn spot) at or above which Dreadful Dirt stops
     * @param dreadfulBurns        Dreadful Dirt turns to dirt when a random tick finds it under the daytime sky
     */
    public record Settings(double spawnChance, int playerRange, int nearbyRadius, int dreadfulCap, int delightfulCap,
            int dreadfulStoppedLight, boolean dreadfulBurns) {
        public int cap(Kind kind) {
            return kind == Kind.DREADFUL ? dreadfulCap : delightfulCap;
        }
    }

    public static final Settings DEFAULTS = new Settings(1.0, 32, 8, 8, 8, 10, true);

    /** What one random tick finds around the block. */
    public record Facts(boolean spawningOn, boolean peaceful, boolean playerNear, int light, int nearby,
            double roll) {}

    /** True if Dreadful Dirt under the open sky by day turns to dirt. Delightful Dirt never does. */
    public static boolean burns(Kind kind, Settings s, boolean isDay, boolean seesSky) {
        return kind == Kind.DREADFUL && s.dreadfulBurns() && isDay && seesSky;
    }

    /**
     * {@link Outcome#SPAWNED} if a mob may be spawned now (the mob itself still has to fit on top), otherwise the first
     * rule that stops it. {@code roll} is a random number from 0 to 1.
     */
    public static Outcome check(Kind kind, Settings s, Facts f) {
        if (!f.spawningOn()) {
            return Outcome.OFF;
        }
        if (kind == Kind.DREADFUL && f.peaceful()) {
            return Outcome.PEACEFUL;
        }
        if (f.roll() >= s.spawnChance()) {
            return Outcome.UNLUCKY;
        }
        if (!f.playerNear()) {
            return Outcome.NO_PLAYER;
        }
        if (kind == Kind.DREADFUL && f.light() >= s.dreadfulStoppedLight()) {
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
        return new Settings(chance,
                whole(o, "player_range", d.playerRange(), 0, 256, problems),
                whole(o, "nearby_radius", d.nearbyRadius(), 1, 64, problems),
                whole(o, "dreadful_cap", d.dreadfulCap(), 0, 256, problems),
                whole(o, "delightful_cap", d.delightfulCap(), 0, 256, problems),
                whole(o, "dreadful_stopped_by_light", d.dreadfulStoppedLight(), 0, 16, problems),
                bool(o, "dreadful_burns_in_daylight", d.dreadfulBurns(), problems));
    }

    public static JsonObject toJson(Settings s) {
        JsonObject o = new JsonObject();
        o.addProperty("spawn_chance", s.spawnChance());
        o.addProperty("player_range", s.playerRange());
        o.addProperty("nearby_radius", s.nearbyRadius());
        o.addProperty("dreadful_cap", s.dreadfulCap());
        o.addProperty("delightful_cap", s.delightfulCap());
        o.addProperty("dreadful_stopped_by_light", s.dreadfulStoppedLight());
        o.addProperty("dreadful_burns_in_daylight", s.dreadfulBurns());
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
