package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StackRulesTest {
	@ParameterizedTest
	@CsvSource({"RUBBER_TOP, GROUND, true", "RUBBER_TOP, TOP, true", "MOLDED_TOP, SUB, true", "RUBBER_TOP, STAND, true",
			"RUBBER_SUB, GROUND, true", "MOLDED_SUB, SUB, true", "RUBBER_SUB, TOP, false", "MOLDED_SUB, STAND, false",
			"RUBBER_TOP, NONE, false", "RUBBER_SUB, NONE, false",
			"FESTIVAL_SUB, GROUND, true", "FESTIVAL_SUB, SUB, true", "FESTIVAL_SUB, FESTIVAL_SUB, true",
			"FESTIVAL_SUB, TOP, false", "FESTIVAL_SUB, LINE_ARRAY, false", "FESTIVAL_SUB, STAND, false",
			"RUBBER_SUB, FESTIVAL_SUB, true", "RUBBER_SUB, LINE_ARRAY, false", "RUBBER_TOP, FESTIVAL_SUB, true",
			"RUBBER_TOP, LINE_ARRAY, true", "BOOKSHELF, FESTIVAL_SUB, true", "BOOKSHELF, LINE_ARRAY, true",
			"TOWER, FESTIVAL_SUB, false", "HOME_SUB, LINE_ARRAY, false"})
	void whatStandsOnWhat(SpeakerKind kind, StackRules.Support below, boolean accepted) {
		assertEquals(accepted, StackRules.accepts(kind, below));
	}

	@ParameterizedTest
	@CsvSource({"BOOKSHELF, GROUND, true", "BOOKSHELF, TOP, true", "BOOKSHELF, SUB, true", "BOOKSHELF, STAND, true",
			"BOOKSHELF, NONE, false", "TOWER, GROUND, true", "TOWER, SUB, false", "TOWER, TOP, false",
			"TOWER, STAND, false", "HOME_SUB, GROUND, true", "HOME_SUB, SUB, false", "HOME_SUB, STAND, false"})
	void homeSpeakersStandWhereTheSpecSays(SpeakerKind kind, StackRules.Support below, boolean ok) {
		assertEquals(ok, StackRules.accepts(kind, below));
	}

	@ParameterizedTest
	@CsvSource({"RUBBER_TOP, TOP", "MOLDED_SUB, SUB", "BOOKSHELF, NONE", "TOWER, NONE", "HOME_SUB, NONE",
			"FESTIVAL_SUB, FESTIVAL_SUB", "LINE_ARRAY, LINE_ARRAY", "RAVE_SUB, SUB", "RAVE_MID, TOP", "RAVE_HIGH, NONE"})
	void whatASpeakerOffersAbove(SpeakerKind kind, StackRules.Support offered) {
		assertEquals(offered, StackRules.supportOf(kind));
	}

	@ParameterizedTest
	@CsvSource({"FESTIVAL_SUB, true", "LINE_ARRAY, true", "GROUND, false", "SUB, false", "TOP, false", "STAND, false",
			"NONE, false"})
	void lineArrayStandsOnlyOnFestivalSubOrLineArray(StackRules.Support below, boolean accepted) {
		assertEquals(accepted, StackRules.accepts(SpeakerKind.LINE_ARRAY, below));
	}

	@Test
	void festivalSubIsASub() {
		assertTrue(StackRules.isSub(SpeakerKind.FESTIVAL_SUB));
		assertFalse(StackRules.isSub(SpeakerKind.LINE_ARRAY));
	}

	@ParameterizedTest
	@CsvSource({"TOWER, true", "HOME_SUB, true", "BOOKSHELF, false", "RUBBER_SUB, false", "MOLDED_TOP, false"})
	void groundOnlySpeakers(SpeakerKind kind, boolean groundOnly) {
		assertEquals(groundOnly, StackRules.groundOnly(kind));
	}

	@ParameterizedTest
	@CsvSource({"GROUND, true, true", "SUB, true, true", "FESTIVAL_SUB, true, true", "TOP, false, true",
			"STAND, false, false", "LINE_ARRAY, false, false", "NONE, false, false"})
	void raveSpeakersStandOnTheGroundASubOrATop(StackRules.Support below, boolean sub, boolean midAndHigh) {
		assertEquals(sub, StackRules.accepts(SpeakerKind.RAVE_SUB, below));
		assertEquals(midAndHigh, StackRules.accepts(SpeakerKind.RAVE_MID, below));
		assertEquals(midAndHigh, StackRules.accepts(SpeakerKind.RAVE_HIGH, below));
	}
}
