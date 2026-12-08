package com.ravecraft.mod.core.acoustics.debug.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.Vec;
import org.junit.jupiter.api.Test;

class BlockEntryTest {
	private static final Vec SOURCE = new Vec(0.5, 0.5, 0.5);

	@Test
	void entersFaceFacingSource() {
		assertEquals(new Vec(2, 0.5, 0.5), BlockEntry.of(SOURCE, new Vec(5.5, 0.5, 0.5), 2, 0, 0));
	}

	@Test
	void sourceInsideBlockIsEntry() {
		Vec inside = new Vec(2.5, 0.5, 0.5);
		assertEquals(inside, BlockEntry.of(inside, new Vec(5.5, 0.5, 0.5), 2, 0, 0));
	}

	@Test
	void axisAlignedSegmentIgnoresFlatAxes() {
		assertEquals(new Vec(0.5, 3, 0.5), BlockEntry.of(SOURCE, new Vec(0.5, 5.5, 0.5), 0, 3, 0));
	}

	@Test
	void blockBehindListenerClampsToListener() {
		Vec listener = new Vec(1.5, 0.5, 0.5);
		assertEquals(listener, BlockEntry.of(SOURCE, listener, 5, 0, 0));
	}
}
