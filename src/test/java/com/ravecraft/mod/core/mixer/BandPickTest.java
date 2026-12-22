package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.mixer.BandPick.Point;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class BandPickTest {
	private static final List<Point> POINTS = List.of(new Point(10, 10), new Point(20, 10), new Point(20, 10),
			new Point(60, 40));

	@Test
	void theNearestPointIsPicked() {
		assertEquals(OptionalInt.of(0), BandPick.nearest(POINTS, 13, 10));
		assertEquals(OptionalInt.of(1), BandPick.nearest(POINTS, 18, 11));
	}

	@Test
	void theFirstOfTwoOnTheSameSpot() {
		assertEquals(OptionalInt.of(1), BandPick.nearest(POINTS, 20, 10));
	}

	@Test
	void nothingFarFromEveryPoint() {
		assertEquals(OptionalInt.empty(), BandPick.nearest(POINTS, 40, 25));
		assertEquals(OptionalInt.empty(), BandPick.nearest(POINTS, 67, 40));
		assertEquals(OptionalInt.of(3), BandPick.nearest(POINTS, 66, 40));
	}
}
