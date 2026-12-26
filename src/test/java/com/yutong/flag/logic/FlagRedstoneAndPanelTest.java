package com.yutong.flag.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlagRedstoneAndPanelTest {
    @Test
    void actionsHaveStableIdsAndNonMotionEdgesDropNumericInput() {
        assertSame(FlagRedstoneAction.NONE, FlagRedstoneAction.fromId(-4));
        assertSame(FlagRedstoneAction.MOVE_DOWN, FlagRedstoneAction.fromId(2));
        FlagRedstoneAction move = FlagRedstoneAction.MOVE_UP;
        assertTrue(move.needsPlan());
        FlagRedstoneRule.Edge none = new FlagRedstoneRule.Edge(FlagRedstoneAction.NONE, 19.0D, 4.0D);
        assertEquals(0.0D, none.distance());
        assertEquals(0.0D, none.duration());
        assertFalse(FlagRedstoneAction.STOP.needsPlan());
        FlagRedstoneRule empty = new FlagRedstoneRule(null, null);
        assertEquals(FlagRedstoneAction.NONE, empty.rising().action());
        assertEquals(FlagRedstoneAction.NONE, empty.falling().action());
        assertEquals(0.0D, empty.rising().distance());
    }

    @Test
    void risingAndFallingEdgesKeepIndependentValues() {
        FlagRedstoneRule rule = new FlagRedstoneRule(
                new FlagRedstoneRule.Edge(FlagRedstoneAction.MOVE_UP, 3.5D, 1.25D),
                new FlagRedstoneRule.Edge(FlagRedstoneAction.MOVE_DOWN, 7.0D, 2.5D));
        assertEquals(3.5D, rule.rising().distance());
        assertEquals(1.25D, rule.rising().duration());
        assertEquals(7.0D, rule.falling().distance());
        assertEquals(2.5D, rule.falling().duration());
        assertNotEquals(rule.rising(), rule.falling());
    }

    @Test
    void onlyZeroCrossingsTriggerAndIntermediateLevelsNeverRetrigger() {
        FlagRedstoneRule rule = new FlagRedstoneRule(
                new FlagRedstoneRule.Edge(FlagRedstoneAction.MOVE_UP, 3.5D, 1.25D),
                new FlagRedstoneRule.Edge(FlagRedstoneAction.MOVE_DOWN, 7.0D, 2.5D));
        assertEquals(FlagRedstoneAction.MOVE_UP, rule.triggeredAction(0, 1));
        assertEquals(FlagRedstoneAction.MOVE_UP, rule.triggeredAction(0, 15));
        assertEquals(FlagRedstoneAction.NONE, rule.triggeredAction(0, 0), "unpowered is the baseline");
        assertEquals(FlagRedstoneAction.NONE, rule.triggeredAction(15, 15), "steady power never retriggers");
        assertEquals(FlagRedstoneAction.NONE, rule.triggeredAction(15, 7), "a drop that stays nonzero is not a falling edge");
        assertEquals(FlagRedstoneAction.NONE, rule.triggeredAction(7, 13), "a rise that started nonzero is not a rising edge");
        assertEquals(FlagRedstoneAction.MOVE_DOWN, rule.triggeredAction(13, 0));
        assertEquals(7.0D, rule.triggeredEdge(13, 0).distance());
        assertEquals(2.5D, rule.triggeredEdge(13, 0).duration());
        assertEquals(3.5D, rule.triggeredEdge(0, 1).distance());
        assertEquals(FlagRedstoneRule.Edge.NONE, rule.triggeredEdge(15, 7));
        assertEquals(FlagRedstoneRule.Edge.NONE, rule.triggeredEdge(0, 0));
    }

    @Test
    void guiDraftKeepsBothIndependentRulesAndRawText() {
        FlagRedstoneRule initial = new FlagRedstoneRule(
                new FlagRedstoneRule.Edge(FlagRedstoneAction.MOVE_UP, 5.0D, 2.5D),
                new FlagRedstoneRule.Edge(FlagRedstoneAction.STOP, 99.0D, 12.0D));
        FlagGuiDraft draft = new FlagGuiDraft(FlagTransform.IDENTITY, initial);
        assertEquals("5", draft.risingDistance());
        assertEquals("2.5", draft.risingDuration());
        assertEquals("0", draft.fallingDistance());
        FlagRedstoneRule parsed = draft.parseRedstoneRule();
        assertNotNull(parsed);
        assertEquals(FlagRedstoneAction.MOVE_UP, parsed.rising().action());
        assertEquals(5.0D, parsed.rising().distance());
        assertEquals(FlagRedstoneAction.STOP, parsed.falling().action());
        draft.setFallingDistance("8.25");
        draft.setFallingDuration("3");
        draft.cycleFallingAction();
        assertEquals(FlagRedstoneAction.NONE, FlagRedstoneAction.fromId(draft.fallingAction()));
        assertEquals(0.0D, draft.parseRedstoneRule().falling().distance(), "inactive actions never submit hidden numeric fields");
        assertEquals("8.25", draft.fallingDistance(), "raw input stays staged when another action is selected");
        draft.setRisingDistance(".");
        assertNull(draft.parseRedstoneRule());
        draft.setRisingDistance("5");
        assertNotNull(draft.parseRedstoneRule());
        assertEquals("5", draft.risingDistance(), "server replies never regenerate raw input");
    }

}
