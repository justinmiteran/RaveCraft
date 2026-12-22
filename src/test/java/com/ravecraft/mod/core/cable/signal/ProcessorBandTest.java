package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.dsp.Limiter;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.OutputChannel;
import org.junit.jupiter.api.Test;

class ProcessorBandTest {
	private static final DevicePos FIRST = new DevicePos(1, 0, 0);
	private static final DevicePos SECOND = new DevicePos(2, 0, 0);

	@Test
	void thenKeepsTheNarrowestBand() {
		ProcessorBand first = ProcessorBand.of(FIRST, 0, ProcessorOutput.fresh(ProcessorSource.BOTH).withLowCutHz(100)
				.withLimiter(Limiter.DEFAULT.withOn(true).withThreshold(-6)));
		ProcessorBand second = ProcessorBand.of(SECOND, 2, ProcessorOutput.fresh(ProcessorSource.A).withLowCutHz(50)
				.withHighCutHz(120).withLimiter(Limiter.DEFAULT.withOn(true).withThreshold(-3)));
		ProcessorBand both = first.then(second);
		assertEquals(100, both.lowCutHz());
		assertEquals(120, both.highCutHz());
		assertEquals(-6, both.limitDb());
		assertTrue(both.limiting());
		assertTrue(both.mono());
		assertEquals(SECOND, both.processor());
		assertEquals(2, both.output());
	}

	@Test
	void noneIsAbsentAndThenGivesTheNext() {
		ProcessorBand band = ProcessorBand.of(FIRST, 1, ProcessorOutput.fresh(ProcessorSource.A));
		assertFalse(ProcessorBand.NONE.present());
		assertEquals(-1, ProcessorBand.NONE.output());
		assertEquals(band, ProcessorBand.NONE.then(band));
		assertEquals(band, band.then(ProcessorBand.NONE));
		assertFalse(band.mono());
	}

	@Test
	void aMonoBandPlaysBothChannels() {
		ProcessorBand mono = new ProcessorBand(new DevicePos(0, 0, 0), 0, 0, 100, 0, false, true);
		assertEquals(OutputChannel.BOTH, mono.channel(OutputChannel.LEFT));
		assertEquals(OutputChannel.RIGHT, ProcessorBand.NONE.channel(OutputChannel.RIGHT));
	}
}
