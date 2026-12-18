package com.ravecraft.mod.core.cable.network;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChainPlaceTest {
	@Test
	void earlierPlacesOfTheSameOutputLeadToALaterOne() {
		ChainPlace target = new ChainPlace(1, 3);
		assertTrue(new ChainPlace(1, 1).leadsTo(target));
		assertTrue(new ChainPlace(1, 3).leadsTo(target));
		assertFalse(new ChainPlace(1, 4).leadsTo(target));
	}

	@Test
	void anotherOutputNeverLeads() {
		assertFalse(new ChainPlace(2, 1).leadsTo(new ChainPlace(1, 3)));
	}

	@Test
	void noPlaceLeadsNowhereAndIsLedToByNothing() {
		assertFalse(ChainPlace.NONE.leadsTo(new ChainPlace(1, 1)));
		assertFalse(new ChainPlace(1, 1).leadsTo(ChainPlace.NONE));
		assertFalse(ChainPlace.NONE.leadsTo(ChainPlace.NONE));
	}
}
