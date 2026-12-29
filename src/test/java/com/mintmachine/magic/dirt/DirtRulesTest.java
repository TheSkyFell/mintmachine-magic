package com.mintmachine.magic.dirt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mintmachine.magic.dirt.DirtRules.Facts;
import com.mintmachine.magic.dirt.DirtRules.Kind;
import com.mintmachine.magic.dirt.DirtRules.Outcome;

class DirtRulesTest {
    private static final DirtRules.Settings S = DirtRules.DEFAULTS;

    /** Spawning on, not Peaceful, a player near, dark, nobody around, a lucky roll. */
    private static Facts ok() {
        return new Facts(true, false, true, 0, 0, 0.0);
    }

    @Test
    void thePacksNumbersAreTheDefaults() {
        assertEquals(1.0, S.spawnChance());
        assertEquals(32, S.playerRange());
        assertEquals(8, S.nearbyRadius());
        assertEquals(8, S.dreadfulCap());
        assertEquals(8, S.delightfulCap());
        assertEquals(10, S.dreadfulStoppedLight());
        assertTrue(S.dreadfulBurns());
    }

    @Test
    void bothSpawnWhenEverythingIsRight() {
        assertEquals(Outcome.SPAWNED, DirtRules.check(Kind.DREADFUL, S, ok()));
        assertEquals(Outcome.SPAWNED, DirtRules.check(Kind.DELIGHTFUL, S, ok()));
    }

    @Test
    void lightOfTenStopsDreadfulButNotDelightful() {
        Facts nine = new Facts(true, false, true, 9, 0, 0.0);
        Facts ten = new Facts(true, false, true, 10, 0, 0.0);
        Facts noon = new Facts(true, false, true, 15, 0, 0.0);
        assertEquals(Outcome.SPAWNED, DirtRules.check(Kind.DREADFUL, S, nine));
        assertEquals(Outcome.TOO_BRIGHT, DirtRules.check(Kind.DREADFUL, S, ten));
        assertEquals(Outcome.SPAWNED, DirtRules.check(Kind.DELIGHTFUL, S, noon));
    }

    @Test
    void noPlayerNoSpawn() {
        Facts alone = new Facts(true, false, false, 0, 0, 0.0);
        assertEquals(Outcome.NO_PLAYER, DirtRules.check(Kind.DREADFUL, S, alone));
        assertEquals(Outcome.NO_PLAYER, DirtRules.check(Kind.DELIGHTFUL, S, alone));
    }

    @Test
    void theCapCountsMobsOfTheDirtsKind() {
        Facts seven = new Facts(true, false, true, 0, 7, 0.0);
        Facts eight = new Facts(true, false, true, 0, 8, 0.0);
        assertEquals(Outcome.SPAWNED, DirtRules.check(Kind.DREADFUL, S, seven));
        assertEquals(Outcome.CROWDED, DirtRules.check(Kind.DREADFUL, S, eight));
        assertEquals(Outcome.CROWDED, DirtRules.check(Kind.DELIGHTFUL, S, eight));
    }

    @Test
    void peacefulStopsOnlyMonsters() {
        Facts peaceful = new Facts(true, true, true, 0, 0, 0.0);
        assertEquals(Outcome.PEACEFUL, DirtRules.check(Kind.DREADFUL, S, peaceful));
        assertEquals(Outcome.SPAWNED, DirtRules.check(Kind.DELIGHTFUL, S, peaceful));
    }

    @Test
    void theMobSpawningRuleStopsBoth() {
        Facts off = new Facts(false, false, true, 0, 0, 0.0);
        assertEquals(Outcome.OFF, DirtRules.check(Kind.DREADFUL, S, off));
        assertEquals(Outcome.OFF, DirtRules.check(Kind.DELIGHTFUL, S, off));
    }

    @Test
    void spawnChanceSkipsSomeTicks() {
        DirtRules.Settings half = new DirtRules.Settings(0.5, 32, 8, 8, 8, 10, true);
        assertEquals(Outcome.SPAWNED, DirtRules.check(Kind.DREADFUL, half, new Facts(true, false, true, 0, 0, 0.49)));
        assertEquals(Outcome.UNLUCKY, DirtRules.check(Kind.DREADFUL, half, new Facts(true, false, true, 0, 0, 0.5)));
        DirtRules.Settings never = new DirtRules.Settings(0.0, 32, 8, 8, 8, 10, true);
        assertEquals(Outcome.UNLUCKY, DirtRules.check(Kind.DELIGHTFUL, never, ok()));
    }

    @Test
    void onlyDreadfulBurnsAndOnlyUnderTheDaytimeSky() {
        assertTrue(DirtRules.burns(Kind.DREADFUL, S, true, true));
        assertFalse(DirtRules.burns(Kind.DREADFUL, S, false, true));
        assertFalse(DirtRules.burns(Kind.DREADFUL, S, true, false));
        assertFalse(DirtRules.burns(Kind.DELIGHTFUL, S, true, true));
        DirtRules.Settings fireproof = new DirtRules.Settings(1.0, 32, 8, 8, 8, 10, false);
        assertFalse(DirtRules.burns(Kind.DREADFUL, fireproof, true, true));
    }

    @Test
    void anEmptyFileGivesTheDefaultsAndTheWrittenFileReadsBack() {
        List<String> problems = new ArrayList<>();
        assertEquals(S, DirtRules.read(new JsonObject(), problems));
        assertEquals(S, DirtRules.read(DirtRules.toJson(S), problems));
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void badValuesKeepTheirDefaultsAndAreNamed() {
        List<String> problems = new ArrayList<>();
        JsonObject o = JsonParser.parseString("{\"spawn_chance\": 2, \"player_range\": \"far\", "
                + "\"dreadful_cap\": 4.5, \"dreadful_stopped_by_light\": 7, \"dreadful_burns_in_daylight\": 1}")
                .getAsJsonObject();
        DirtRules.Settings s = DirtRules.read(o, problems);
        assertEquals(S.spawnChance(), s.spawnChance());
        assertEquals(S.playerRange(), s.playerRange());
        assertEquals(S.dreadfulCap(), s.dreadfulCap());
        assertEquals(7, s.dreadfulStoppedLight());
        assertTrue(s.dreadfulBurns());
        assertEquals(4, problems.size(), problems.toString());
    }
}
