package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.mixer.ScreenPixels.Master;
import com.ravecraft.mod.core.mixer.ScreenPixels.Pixel;
import com.ravecraft.mod.core.mixer.ScreenPixels.Voie;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Voie 1, on the left facing the table, is on the high columns. */
class ScreenPixelsTest {
	private static final int GREEN = 0x50BE50;
	private static final int YELLOW = 0xE6C83C;
	private static final int RED = 0xE23A2C;
	private static final Voie SILENT = new Voie(VoieSettings.DEFAULT, 0);

	private static List<Integer> rows(List<Pixel> pixels, int x) {
		return pixels.stream().filter(pixel -> pixel.x() == x).map(Pixel::y).sorted().toList();
	}

	@Test
	void silenceLightsNoMeter() {
		List<Pixel> pixels = ScreenPixels.of(SILENT, SILENT);
		assertEquals(List.of(14, 13, 12, 7, 6, 5), pixels.stream().map(Pixel::x).toList());
		assertTrue(pixels.stream().allMatch(pixel -> pixel.y() == 6), "flat curves");
	}

	@Test
	void aMeterLightsFromTheBottom() {
		List<Pixel> full = ScreenPixels.of(new Voie(VoieSettings.DEFAULT, 1), SILENT);
		for (int x : new int[] {9, 10}) {
			List<Integer> colors = full.stream().filter(pixel -> pixel.x() == x).map(Pixel::color).toList();
			assertEquals(List.of(3, 4, 5, 6, 7, 8, 9), rows(full, x));
			assertEquals(List.of(GREEN, GREEN, GREEN, GREEN, YELLOW, YELLOW, RED), colors);
		}
		float low = 0.05f;
		List<Pixel> partial = ScreenPixels.of(SILENT, new Voie(VoieSettings.DEFAULT, low));
		List<Integer> lit = IntStream.range(0, MeterScale.lit(low, 7)).map(row -> row + 3).boxed().toList();
		assertEquals(lit, rows(partial, 2));
		assertEquals(lit, rows(partial, 3));
		assertEquals(List.of(), rows(partial, 9));
	}

	@Test
	void theCurveFollowsTheEqualizer() {
		VoieProcessing fresh = VoieProcessing.DEFAULT;
		VoieSettings settings = VoieSettings.DEFAULT.withProcessing(fresh.withBand(0, EqBand.fresh(0).withGain(15))
				.withBand(3, EqBand.fresh(3).withGain(-15)));
		List<Pixel> pixels = ScreenPixels.of(new Voie(settings, 0), SILENT);
		assertEquals(List.of(9), rows(pixels, 14));
		assertEquals(List.of(6), rows(pixels, 13));
		assertEquals(List.of(3), rows(pixels, 12));
	}

	@Test
	void theMasterShowsItsTwoSides() {
		List<Pixel> pixels = ScreenPixels.of(SILENT, new Master(1, 0));
		assertEquals(7, rows(pixels, 3).size());
		assertEquals(List.of(), rows(pixels, 2));
		assertTrue(pixels.stream().noneMatch(pixel -> pixel.x() >= 5 && pixel.x() <= 7), "no curve");
	}
}
