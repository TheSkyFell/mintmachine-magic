package com.mintmachine.magic.gates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class GateRulesTest {
    @Test
    void theOwnersNumbersAreTheDefaults() {
        assertEquals(40_000, GateRules.AETHER_DEFAULTS.sourceCost());
        assertEquals("astralsorcery:attune_player", GateRules.AETHER_DEFAULTS.advancement());
        assertEquals(1_000_000, GateRules.UNDERGARDEN_DEFAULTS.manaCost());
        assertFalse(GateRules.UNDERGARDEN_DEFAULTS.useUpLighter());
        assertEquals("undergarden:undergarden/catalyst", GateRules.UNDERGARDEN_DEFAULTS.advancement());
    }

    @Test
    void anEmptyFileGivesTheDefaults() {
        List<String> problems = new ArrayList<>();
        assertEquals(GateRules.AETHER_DEFAULTS, GateRules.aether(new JsonObject(), problems));
        assertEquals(GateRules.UNDERGARDEN_DEFAULTS, GateRules.undergarden(new JsonObject(), problems));
        assertTrue(problems.isEmpty());
    }

    @Test
    void theWrittenFileReadsBackTheSame() {
        List<String> problems = new ArrayList<>();
        assertEquals(GateRules.AETHER_DEFAULTS,
                GateRules.aether(GateRules.toJson(GateRules.AETHER_DEFAULTS), problems));
        assertEquals(GateRules.UNDERGARDEN_DEFAULTS,
                GateRules.undergarden(GateRules.toJson(GateRules.UNDERGARDEN_DEFAULTS), problems));
        assertTrue(problems.isEmpty());
    }

    @Test
    void wrongTypesKeepTheDefaultAndAreNamed() {
        JsonObject o = JsonParser.parseString(
                "{\"mana_cost\": \"lots\", \"pool_radius\": 12, \"use_up_lighter\": 1, \"advancement\": [1]}")
                .getAsJsonObject();
        List<String> problems = new ArrayList<>();
        GateRules.UndergardenSettings s = GateRules.undergarden(o, problems);
        assertEquals(1_000_000, s.manaCost());
        assertEquals(12, s.poolRadius());
        assertFalse(s.useUpLighter());
        assertEquals("undergarden:undergarden/catalyst", s.advancement());
        assertEquals(List.of("mana_cost should be a number", "use_up_lighter should be true or false",
                "advancement should be text"), problems);
    }

    @Test
    void negativeCostsCountAsOff() {
        List<String> problems = new ArrayList<>();
        JsonObject o = JsonParser.parseString("{\"source_cost\": -5, \"jar_radius\": -1}").getAsJsonObject();
        GateRules.AetherSettings s = GateRules.aether(o, problems);
        assertEquals(0, s.sourceCost());
        assertEquals(0, s.jarRadius());
    }

    @Test
    void messagesReadWell() {
        assertEquals("The portal needs 40,000 Source in Source Jars within 8 blocks (12,500 there).",
                GateRules.shortOf(40_000, "Source", "Source Jars", 8, 12_500));
        assertEquals("The Aether is closed to you until you attune to a constellation at the Attunement Altar.",
                GateRules.closed("The Aether", GateRules.AETHER_DEFAULTS.hint()));
    }

    @Test
    void onePlayerIsToldAtMostOncePerGap() {
        GateRules.Limiter limiter = new GateRules.Limiter(2_000);
        UUID a = new UUID(0, 1);
        UUID b = new UUID(0, 2);
        assertTrue(limiter.allow(a, 10_000));
        assertFalse(limiter.allow(a, 11_000));
        assertTrue(limiter.allow(b, 11_000));
        assertTrue(limiter.allow(a, 12_000));
    }
}
