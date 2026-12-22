package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.dsp.Limiter;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;


class OutputProcessingTest {
	private static final int LOW = -100_000;
	private static final int HIGH = 100_000;

	@Test
	void clampsEveryField() {
		assertEquals(new Limiter(true, -60, 20), new Limiter(true, LOW, LOW));
		assertEquals(new Limiter(true, 0, 1000), new Limiter(true, HIGH, HIGH));
		assertEquals(new Limiter(false, -3, 150), Limiter.DEFAULT);
		MatrixSettings low = new MatrixSettings(LOW, LOW, List.of(LOW));
		assertEquals(DbStep.OFF, low.levelDb());
		assertEquals(DbStep.OFF, low.masterDb());
		MatrixSettings high = new MatrixSettings(HIGH, HIGH, List.of(HIGH));
		assertEquals(DbStep.MAX, high.levelDb());
		assertEquals(DbStep.MAX, high.masterDb());
		assertEquals(DbStep.MAX, high.auxDb().getFirst());
	}

	@Test
	void alwaysFourBands() {
		OutputProcessing none = new OutputProcessing(List.of(), Limiter.DEFAULT);
		assertEquals(OutputProcessing.DEFAULT, none);
		assertEquals(List.of(100, 400, 2000, 8000), none.bands().stream().map(EqBand::hz).toList());
		OutputProcessing six = new OutputProcessing(Collections.nCopies(6, EqBand.fresh(0)), Limiter.DEFAULT);
		assertEquals(List.of(true, false, false, true), six.bands().stream().map(EqBand::shelf).toList());
	}

	@Test
	void aFreshMatrixPlaysTheMaster() {
		assertEquals(new MatrixSettings(0, 0, Collections.nCopies(8, DbStep.OFF)), MatrixSettings.DEFAULT);
		assertEquals(VoieSettings.MAX_SENDS, new MatrixSettings(0, 0, List.of()).auxDb().size());
	}

	@Test
	void withMethodsReplaceOneField() {
		EqBand band = EqBand.fresh(1).withGain(3);
		OutputProcessing set = OutputProcessing.DEFAULT.withBand(1, band).withBand(9, band)
				.withLimiter(Limiter.DEFAULT.withOn(true).withThreshold(-8).withRelease(300));
		assertEquals(new OutputProcessing(List.of(EqBand.fresh(0), band, EqBand.fresh(2), EqBand.fresh(3)),
				new Limiter(true, -8, 300)), set);
		MatrixSettings matrix = MatrixSettings.DEFAULT.withLevel(-1).withMaster(-2).withAux(1, -4).withAux(9, -5);
		assertEquals(new MatrixSettings(-1, -2, List.of(DbStep.OFF, -4)), matrix);
		assertEquals(new AuxSettings(-3, false, set, List.of()),
				AuxSettings.DEFAULT.withLevel(-3).withPreFader(false).withProcessing(set));
	}
}
