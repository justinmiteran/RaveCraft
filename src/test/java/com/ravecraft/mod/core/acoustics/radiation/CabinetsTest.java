package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class CabinetsTest {
	@Test
	void everyKindHasACabinet() {
		for (SpeakerKind kind : SpeakerKind.values()) {
			assertNotNull(Cabinets.of(kind), kind.name());
		}
	}

	@Test
	void theModuleIsAFlatBoxWithAHornBetweenTwoWoofers() {
		Cabinet module = Cabinets.of(SpeakerKind.LINE_ARRAY);
		assertEquals(1, module.width(), 1e-9);
		assertEquals(0.5, module.height(), 1e-9);
		assertEquals(3, module.drivers().size());
		Driver horn = Cabinets.of(SpeakerKind.MOLDED_TOP).drivers().get(1);
		assertEquals(horn.radius(), module.drivers().get(1).radius(), 1e-9);
		assertEquals(horn.lowHz(), module.drivers().get(1).lowHz(), 1e-9);
		assertEquals(-module.drivers().get(0).right(), module.drivers().get(2).right(), 1e-9);
		assertEquals(0.13, module.drivers().get(0).radius(), 1e-9);
	}

	@Test
	void theFestivalSubStacksTwoWoofers() {
		List<Driver> woofers = Cabinets.of(SpeakerKind.FESTIVAL_SUB).drivers();
		assertEquals(2, woofers.size());
		assertEquals(-woofers.get(0).up(), woofers.get(1).up(), 1e-9);
		assertEquals(0.23, woofers.get(0).radius(), 1e-9);
	}

	@Test
	void homeCabinetsMatchTheirSizeAndDrivers() {
		assertEquals(2, Cabinets.of(SpeakerKind.BOOKSHELF).drivers().size());
		assertEquals(3, Cabinets.of(SpeakerKind.TOWER).drivers().size());
		assertEquals(1, Cabinets.of(SpeakerKind.HOME_SUB).drivers().size());
		assertEquals(0.125, Cabinets.of(SpeakerKind.HOME_SUB).drivers().get(0).radius(), 1e-9);
	}
}
