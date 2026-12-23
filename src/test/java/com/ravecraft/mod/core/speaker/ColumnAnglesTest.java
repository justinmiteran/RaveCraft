package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ColumnAnglesTest {
	@Test
	void cumulativeRunsDown() {
		assertEquals(List.of(0, 1, 3, 6), ColumnAngles.cumulative(List.of(0, 1, 2, 3)));
	}

	@Test
	void stepsAreClamped() {
		assertEquals(0, ColumnAngles.degrees(-1));
		assertEquals(10, ColumnAngles.degrees(9));
	}

	@ParameterizedTest
	@CsvSource({"0, 0", "4, 0", "5, 1", "14, 1", "20, 2", "70, 3"})
	void theAimTakesTheNearestBucketUpToTheLast(int cumulativeDeg, int bucket) {
		assertEquals(bucket, ColumnAngles.aimBucket(cumulativeDeg, 10, 3));
	}
}
