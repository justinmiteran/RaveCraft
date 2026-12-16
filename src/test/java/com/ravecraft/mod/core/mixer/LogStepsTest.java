package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

class LogStepsTest {
	static List<LogSteps> scales() {
		return List.of(LogSteps.CUT, LogSteps.HZ, LogSteps.Q, LogSteps.RATIO, LogSteps.RELEASE);
	}

	@ParameterizedTest
	@MethodSource("scales")
	void everyStepReadsBack(LogSteps scale) {
		for (int step = 0; step <= scale.count(); step++) {
			assertEquals(step, scale.step(scale.value(step)), "step " + step);
		}
		assertEquals(scale.min(), scale.value(0));
		assertEquals(scale.max(), scale.value(scale.count()));
	}
}
