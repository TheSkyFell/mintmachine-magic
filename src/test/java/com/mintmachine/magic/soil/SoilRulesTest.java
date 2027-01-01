package com.mintmachine.magic.soil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mintmachine.magic.soil.SoilRules.Facts;
import com.mintmachine.magic.soil.SoilRules.Kind;
import com.mintmachine.magic.soil.SoilRules.Outcome;

class SoilRulesTest {
    private static final SoilRules.Settings S = SoilRules.DEFAULTS;

    /** Spawning on, not Peaceful, a player near, dark, nobody around, a lucky roll. */
    private static Facts ok() {
        return new Facts(true, false, true, 0, 0, 0.0);
    }

    @Test
    void thePacksNumbersAreTheDefaults() {
        assertEquals(1.0, S.spawnChance());
        assertEquals(2.0, S.tries());
        assertEquals(32, S.playerRange());
        assertEquals(8, S.nearbyRadius());
        assertEquals(8, S.hexedCap());
        assertEquals(8, S.charmedCap());
        assertEquals(10, S.hexedStoppedLight());
        assertTrue(S.hexedBurns());
        assertTrue(S.stopTeleports());
    }

    @Test
    void onlyMobsOnTheSoilArePinned() {
        assertTrue(SoilRules.pinned(S, true, true));
        assertFalse(SoilRules.pinned(S, true, false));
        assertFalse(SoilRules.pinned(S, false, true));
        SoilRules.Settings free = new SoilRules.Settings(1.0, 2.0, 32, 8, 8, 8, 10, true, false);
        assertFalse(SoilRules.pinned(free, true, true));
    }

    @Test
    void bothSpawnWhenEverythingIsRight() {
        assertEquals(Outcome.SPAWNED, SoilRules.check(Kind.HEXED, S, ok()));
        assertEquals(Outcome.SPAWNED, SoilRules.check(Kind.CHARMED, S, ok()));
    }

    @Test
    void lightOfTenStopsHexedButNotCharmed() {
        Facts nine = new Facts(true, false, true, 9, 0, 0.0);
        Facts ten = new Facts(true, false, true, 10, 0, 0.0);
        Facts noon = new Facts(true, false, true, 15, 0, 0.0);
        assertEquals(Outcome.SPAWNED, SoilRules.check(Kind.HEXED, S, nine));
        assertEquals(Outcome.TOO_BRIGHT, SoilRules.check(Kind.HEXED, S, ten));
        assertEquals(Outcome.SPAWNED, SoilRules.check(Kind.CHARMED, S, noon));
    }

    @Test
    void noPlayerNoSpawn() {
        Facts alone = new Facts(true, false, false, 0, 0, 0.0);
        assertEquals(Outcome.NO_PLAYER, SoilRules.check(Kind.HEXED, S, alone));
        assertEquals(Outcome.NO_PLAYER, SoilRules.check(Kind.CHARMED, S, alone));
    }

    @Test
    void theCapCountsMobsOfTheSoilsKind() {
        Facts seven = new Facts(true, false, true, 0, 7, 0.0);
        Facts eight = new Facts(true, false, true, 0, 8, 0.0);
        assertEquals(Outcome.SPAWNED, SoilRules.check(Kind.HEXED, S, seven));
        assertEquals(Outcome.CROWDED, SoilRules.check(Kind.HEXED, S, eight));
        assertEquals(Outcome.CROWDED, SoilRules.check(Kind.CHARMED, S, eight));
    }

    @Test
    void peacefulStopsOnlyMonsters() {
        Facts peaceful = new Facts(true, true, true, 0, 0, 0.0);
        assertEquals(Outcome.PEACEFUL, SoilRules.check(Kind.HEXED, S, peaceful));
        assertEquals(Outcome.SPAWNED, SoilRules.check(Kind.CHARMED, S, peaceful));
    }

    @Test
    void theMobSpawningRuleStopsBoth() {
        Facts off = new Facts(false, false, true, 0, 0, 0.0);
        assertEquals(Outcome.OFF, SoilRules.check(Kind.HEXED, S, off));
        assertEquals(Outcome.OFF, SoilRules.check(Kind.CHARMED, S, off));
    }

    @Test
    void spawnChanceSkipsSomeTicks() {
        SoilRules.Settings half = new SoilRules.Settings(0.5, 2.0, 32, 8, 8, 8, 10, true, true);
        assertEquals(Outcome.SPAWNED, SoilRules.check(Kind.HEXED, half, new Facts(true, false, true, 0, 0, 0.49)));
        assertEquals(Outcome.UNLUCKY, SoilRules.check(Kind.HEXED, half, new Facts(true, false, true, 0, 0, 0.5)));
        SoilRules.Settings never = new SoilRules.Settings(0.0, 2.0, 32, 8, 8, 8, 10, true, true);
        assertEquals(Outcome.UNLUCKY, SoilRules.check(Kind.CHARMED, never, ok()));
    }

    /** Follows the chain from a random tick many times; its average length is the setting. */
    @Test
    void aRandomTickLeadsToAsManyTriesAsSet() {
        for (double tries : new double[] {1.0, 2.0, 3.5}) {
            SoilRules.Settings s = new SoilRules.Settings(1.0, tries, 32, 8, 8, 8, 10, true, true);
            Random random = new Random(7);
            int all = 0;
            for (int i = 0; i < 100_000; i++) {
                do {
                    all++;
                } while (SoilRules.again(s, random.nextDouble()));
            }
            assertEquals(tries, all / 100_000.0, 0.05);
        }
    }

    @Test
    void onlyHexedBurnsAndOnlyUnderTheDaytimeSky() {
        assertTrue(SoilRules.burns(Kind.HEXED, S, true, true));
        assertFalse(SoilRules.burns(Kind.HEXED, S, false, true));
        assertFalse(SoilRules.burns(Kind.HEXED, S, true, false));
        assertFalse(SoilRules.burns(Kind.CHARMED, S, true, true));
        SoilRules.Settings fireproof = new SoilRules.Settings(1.0, 2.0, 32, 8, 8, 8, 10, false, true);
        assertFalse(SoilRules.burns(Kind.HEXED, fireproof, true, true));
    }

    @Test
    void anEmptyFileGivesTheDefaultsAndTheWrittenFileReadsBack() {
        List<String> problems = new ArrayList<>();
        assertEquals(S, SoilRules.read(new JsonObject(), problems));
        assertEquals(S, SoilRules.read(SoilRules.toJson(S), problems));
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void badValuesKeepTheirDefaultsAndAreNamed() {
        List<String> problems = new ArrayList<>();
        JsonObject o = JsonParser.parseString("{\"spawn_chance\": 2, \"tries_per_random_tick\": 0, "
                + "\"player_range\": \"far\", "
                + "\"hexed_cap\": 4.5, \"hexed_stopped_by_light\": 7, \"hexed_burns_in_daylight\": 1}")
                .getAsJsonObject();
        SoilRules.Settings s = SoilRules.read(o, problems);
        assertEquals(S.spawnChance(), s.spawnChance());
        assertEquals(S.tries(), s.tries());
        assertEquals(S.playerRange(), s.playerRange());
        assertEquals(S.hexedCap(), s.hexedCap());
        assertEquals(7, s.hexedStoppedLight());
        assertTrue(s.hexedBurns());
        assertEquals(5, problems.size(), problems.toString());
    }
}
