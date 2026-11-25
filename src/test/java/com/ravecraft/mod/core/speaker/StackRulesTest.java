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
}
