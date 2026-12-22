package com.ravecraft.mod.core.processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.mixer.Limiter;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessorSettingsTest {
	private static final ProcessorOutput OUT = ProcessorSettings.DEFAULT.output(0);

	@Test
	void defaultsFollowTheSpec() {
		ProcessorSource[] sources = {ProcessorSource.A, ProcessorSource.B, ProcessorSource.A, ProcessorSource.B};
		for (int i = 0; i < ProcessorSettings.OUTPUTS; i++) {
			assertEquals(new ProcessorOutput(sources[i], ProcessorOutput.CUT_OFF, ProcessorOutput.CUT_OFF, 0, false,
					Limiter.DEFAULT), ProcessorSettings.DEFAULT.output(i));
		}
		assertFalse(Limiter.DEFAULT.on());
	}

	@Test
	void aSourceTakesItsInputs() {
		assertTrue(ProcessorSource.A.takes(0));
		assertFalse(ProcessorSource.A.takes(1));
		assertFalse(ProcessorSource.B.takes(0));
		assertTrue(ProcessorSource.B.takes(1));
		assertTrue(ProcessorSource.BOTH.takes(0));
		assertTrue(ProcessorSource.BOTH.takes(1));
	}

	@Test
	void cutsAreClampedOrOff() {
		assertEquals(20, OUT.withLowCutHz(5).lowCutHz());
		assertEquals(500, OUT.withLowCutHz(900).lowCutHz());
		assertEquals(0, OUT.withLowCutHz(0).lowCutHz());
		assertEquals(0, OUT.withLowCutHz(-7).lowCutHz());
		assertEquals(20, OUT.withHighCutHz(5).highCutHz());
		assertEquals(100, OUT.withHighCutHz(100).highCutHz());
		assertEquals(20000, OUT.withHighCutHz(30000).highCutHz());
		assertEquals(0, OUT.withHighCutHz(0).highCutHz());
		assertEquals(0, OUT.withHighCutHz(-7).highCutHz());
	}

	@Test
	void gainIsClamped() {
		assertEquals(6, OUT.withGain(12).gain());
		assertEquals(ProcessorOutput.GAIN_OFF, OUT.withGain(-99).gain());
		assertEquals(Double.NEGATIVE_INFINITY, OUT.withGain(ProcessorOutput.GAIN_OFF).gainDb());
	}

	@Test
	void thresholdIsClampedToMinus30() {
		assertEquals(-30, OUT.withLimiter(new Limiter(true, -60, 150)).limiter().thresholdDb());
	}

	@Test
	void levelIsCappedByTheLimiter() {
		ProcessorOutput loud = OUT.withGain(6);
		assertEquals(-1.0, loud.withLimiter(new Limiter(true, -1, 150)).levelDb());
		assertEquals(6.0, loud.withLimiter(new Limiter(false, -1, 150)).levelDb());
	}

	@Test
	void presetsFillTheBand() {
		ProcessorOutput set = OUT.withSource(ProcessorSource.B).withLowCutHz(40).withHighCutHz(5000).withMuted(true);
		assertEquals(set.withLowCutHz(100).withHighCutHz(0), set.with(ProcessorPreset.TOPS));
		assertEquals(set.withSource(ProcessorSource.BOTH).withLowCutHz(0).withHighCutHz(100),
				set.with(ProcessorPreset.SUBS));
	}

	@Test
	void outputIndexOutsideRangeThrows() {
		assertThrows(IllegalArgumentException.class, () -> ProcessorSettings.DEFAULT.with(4, OUT));
		assertThrows(IllegalArgumentException.class, () -> ProcessorSettings.DEFAULT.output(-1));
	}

	@Test
	void withReplacesOneOutput() {
		ProcessorSettings changed = ProcessorSettings.DEFAULT.with(2, OUT.withMuted(true));
		assertTrue(changed.output(2).muted());
		assertFalse(changed.output(0).muted());
	}

	@Test
	void listIsCopied() {
		List<ProcessorOutput> outputs = new ArrayList<>(ProcessorSettings.DEFAULT.outputs());
		ProcessorSettings settings = new ProcessorSettings(outputs);
		outputs.clear();
		assertEquals(ProcessorSettings.OUTPUTS, settings.outputs().size());
		assertThrows(UnsupportedOperationException.class, () -> settings.outputs().clear());
		assertThrows(IllegalArgumentException.class, () -> new ProcessorSettings(List.of(OUT, OUT, OUT)));
	}
}
