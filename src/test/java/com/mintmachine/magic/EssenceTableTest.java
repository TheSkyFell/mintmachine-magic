package com.mintmachine.magic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

class EssenceTableTest {
    @Test
    void defaultsMatchThePack() {
        StringBuilder problems = new StringBuilder();
        Map<String, EssenceTable.Essence> t = EssenceTable.parse(EssenceTable.defaults(), problems);
        assertEquals("", problems.toString());
        assertEquals(22, t.size());
        assertEquals(new EssenceTable.Essence("aureal", 120), t.get("forbidden_arcanus:aureal_bottle"));
        assertEquals(new EssenceTable.Essence("aureal", 100), t.get("forbidden_arcanus:splash_aureal_bottle"));
        assertEquals(new EssenceTable.Essence("aureal", 9), t.get("ars_nouveau:source_gem"));
        assertEquals(new EssenceTable.Essence("blood", 500), t.get("enchanted:demonic_blood"));
    }

    @Test
    void badEntriesAreLeftOutAndReported() {
        StringBuilder problems = new StringBuilder();
        Map<String, EssenceTable.Essence> t = EssenceTable.parse(JsonParser.parseString(
                "{\"essences\":{\"a:b\":{\"type\":\"AUREAL\",\"amount\":3},\"a:c\":{\"type\":\"mana\",\"amount\":3},"
                + "\"a:d\":{\"type\":\"souls\",\"amount\":0}}}")
                .getAsJsonObject(), problems);
        assertEquals(Map.of("a:b", new EssenceTable.Essence("aureal", 3)), t);
        assertTrue(problems.toString().contains("a:c"));
        assertTrue(problems.toString().contains("a:d"));
        assertFalse(problems.toString().contains("a:b"));
    }

    @Test
    void namesForTheTooltip() {
        assertEquals("Aureal", EssenceTable.displayName("aureal"));
        assertEquals("Experience", EssenceTable.displayName("EXPERIENCE"));
    }

    @Test
    void wrongKindsOfValueAreReportedNotThrown() {
        StringBuilder problems = new StringBuilder();
        Map<String, EssenceTable.Essence> t = EssenceTable.parse(JsonParser.parseString(("{'essences':{"
                + "'w:text':{'type':'souls','amount':'ten'},'w:object':{'type':{},'amount':2},"
                + "'w:list':{'type':'blood','amount':[2]},'w:null':{'type':null,'amount':2},"
                + "'w:half':{'type':'blood','amount':1.5},'w:huge':{'type':'blood','amount':1e12},"
                + "'w:bool':{'type':'blood','amount':true},"
                + "'ok:string_number':{'type':'souls','amount':'4'},'ok:float_whole':{'type':'blood','amount':5.0}"
                + "}}").replace('\'', '"')).getAsJsonObject(), problems);
        assertEquals(Map.of("ok:string_number", new EssenceTable.Essence("souls", 4),
                "ok:float_whole", new EssenceTable.Essence("blood", 5)), t);
        for (String id : new String[] {"w:text", "w:object", "w:list", "w:null", "w:half", "w:huge", "w:bool"}) {
            assertTrue(problems.toString().contains(id + ":"), id);
        }
    }

    @Test
    void essencesMustBeAnObject() {
        StringBuilder problems = new StringBuilder();
        assertEquals(Map.of(),
                EssenceTable.parse(JsonParser.parseString("{\"essences\":[1]}").getAsJsonObject(), problems));
        assertTrue(problems.toString().contains("essences"));
    }
}
