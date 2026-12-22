package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.dsp.Limiter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;


class LogStepsTest {
	static List<LogSteps> scales() {
		return List.of(LogSteps.CUT, LogSteps.HZ, LogSteps.Q, LogSteps.RATIO, LogSteps.RELEASE, LogSteps.TIME);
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

	@Test
	void aFreshSettingIsOnAStep() {
		assertOnAStep(LogSteps.CUT, VoieProcessing.DEFAULT.cutHz());
		assertOnAStep(LogSteps.RATIO, Compressor.DEFAULT.ratioTenths());
		assertOnAStep(LogSteps.RELEASE, Compressor.DEFAULT.releaseMs());
		assertOnAStep(LogSteps.RELEASE, Limiter.DEFAULT.releaseMs());
		assertOnAStep(LogSteps.TIME, EffectSettings.fresh(1).timeMs());
		for (EqBand band : VoieProcessing.DEFAULT.bands()) {
			assertOnAStep(LogSteps.HZ, band.hz());
			assertOnAStep(LogSteps.Q, band.qHundredths());
		}
	}

	private static void assertOnAStep(LogSteps scale, int value) {
		assertEquals(value, scale.value(scale.step(value)));
	}
}
