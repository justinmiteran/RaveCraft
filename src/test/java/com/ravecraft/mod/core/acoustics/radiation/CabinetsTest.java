package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import org.junit.jupiter.api.Test;

class CabinetsTest {
	@Test
	void everyKindHasACabinet() {
		for (SpeakerKind kind : SpeakerKind.values()) {
			assertNotNull(Cabinets.of(kind), kind.name());
		}
	}

	@Test
	void homeCabinetsMatchTheirSizeAndDrivers() {
		assertEquals(2, Cabinets.of(SpeakerKind.BOOKSHELF).drivers().size());
		assertEquals(3, Cabinets.of(SpeakerKind.TOWER).drivers().size());
		assertEquals(1, Cabinets.of(SpeakerKind.HOME_SUB).drivers().size());
		assertEquals(0.125, Cabinets.of(SpeakerKind.HOME_SUB).drivers().get(0).radius(), 1e-9);
	}
}
