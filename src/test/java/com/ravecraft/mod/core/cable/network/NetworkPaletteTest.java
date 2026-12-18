package com.ravecraft.mod.core.cable.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NetworkPaletteTest {
	private static final int COLOUR = 0xFF123456;

	@Test
	void noOutputIsTeal() {
		assertEquals(NetworkPalette.TEAL, NetworkPalette.outputColour(ChainPlace.NONE));
	}

	@Test
	void outputTwoIsBlue() {
		assertEquals(NetworkPalette.BLUE, NetworkPalette.outputColour(new ChainPlace(2, 3)));
	}

	@Test
	void otherOutputsAreOrange() {
		assertEquals(NetworkPalette.ORANGE, NetworkPalette.outputColour(new ChainPlace(1, 0)));
	}

	@Test
	void withAlphaKeepsColour() {
		assertEquals(0x40123456, NetworkPalette.withAlpha(COLOUR, 0x40));
	}

	@Test
	void aimedBoxIsStrongest() {
		assertEquals(new NetworkPalette.Box(COLOUR, 5f, 0x70123456), NetworkPalette.box(COLOUR, true, true));
	}

	@Test
	void litBoxIsFilled() {
		assertEquals(new NetworkPalette.Box(COLOUR, 4f, 0x40123456), NetworkPalette.box(COLOUR, true, false));
	}

	@Test
	void fadedBoxIsDim() {
		assertEquals(new NetworkPalette.Box(0x50123456, 2f, 0x10123456), NetworkPalette.box(COLOUR, false, false));
	}

	@Test
	void litWireIsOpaqueAndWide() {
		assertEquals(new NetworkPalette.Stroke(0xFF, 4f), NetworkPalette.wire(true));
	}

	@Test
	void fadedWireIsDimAndThin() {
		assertEquals(new NetworkPalette.Stroke(0x50, 2f), NetworkPalette.wire(false));
	}
}
