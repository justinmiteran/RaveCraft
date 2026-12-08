package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StackRulesTest {
	@ParameterizedTest
	@CsvSource({"RUBBER_TOP, GROUND, true", "RUBBER_TOP, TOP, true", "MOLDED_TOP, SUB, true", "RUBBER_TOP, STAND, true",
			"RUBBER_SUB, GROUND, true", "MOLDED_SUB, SUB, true", "RUBBER_SUB, TOP, false", "MOLDED_SUB, STAND, false",
			"RUBBER_TOP, NONE, false", "RUBBER_SUB, NONE, false"})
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
	@CsvSource({"RUBBER_TOP, TOP", "MOLDED_SUB, SUB", "BOOKSHELF, NONE", "TOWER, NONE", "HOME_SUB, NONE"})
	void whatASpeakerOffersAbove(SpeakerKind kind, StackRules.Support offered) {
		assertEquals(offered, StackRules.supportOf(kind));
	}

	@ParameterizedTest
	@CsvSource({"TOWER, true", "HOME_SUB, true", "BOOKSHELF, false", "RUBBER_SUB, false", "MOLDED_TOP, false"})
	void groundOnlySpeakers(SpeakerKind kind, boolean groundOnly) {
		assertEquals(groundOnly, StackRules.groundOnly(kind));
	}
}
