package com.ravecraft.mod.core.sockets;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CompassTest {
	@Test
	void mainPoints() {
		assertEquals(Compass.NORTH, Compass.of(0, -5));
		assertEquals(Compass.EAST, Compass.of(5, 0));
		assertEquals(Compass.SOUTH, Compass.of(0, 5));
		assertEquals(Compass.WEST, Compass.of(-5, 0));
	}

	@Test
	void diagonals() {
		assertEquals(Compass.NORTH_EAST, Compass.of(3, -3));
		assertEquals(Compass.SOUTH_WEST, Compass.of(-3, 3));
		assertEquals(Compass.SOUTH_EAST, Compass.of(3, 3));
		assertEquals(Compass.NORTH_WEST, Compass.of(-3, -3));
	}

	@Test
	void nearlyEastStaysEast() {
		assertEquals(Compass.EAST, Compass.of(5, -1));
	}

	@Test
	void sameColumnIsVertical() {
		assertEquals(Compass.VERTICAL, Compass.of(0, 0));
	}

	@Test
	void idIsLowercase() {
		assertEquals("north_east", Compass.NORTH_EAST.id());
	}
}
