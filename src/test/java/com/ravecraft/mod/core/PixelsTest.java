package com.ravecraft.mod.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PixelsTest {
	@Test
	void aBlockIsSixteenPixels() {
		assertEquals(16, Pixels.PER_BLOCK);
		assertEquals(0.0625, Pixels.ONE);
		assertEquals(1.0, Pixels.of(16));
	}

	@Test
	void convertsFractionsOfAPixel() {
		assertEquals(0.09375, Pixels.of(1.5));
		assertEquals(-0.125, Pixels.of(-2));
	}
}
