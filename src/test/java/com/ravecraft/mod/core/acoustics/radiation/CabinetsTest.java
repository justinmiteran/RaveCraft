package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.dsp.Decibels;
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
	void theBlockHoldsTwoModulesOneAboveTheOther() {
		Cabinet module = Cabinets.of(SpeakerKind.LINE_ARRAY);
		assertEquals(1, module.width(), 1e-9);
		assertEquals(1, module.height(), 1e-9);
		List<Driver> drivers = module.drivers();
		List<Driver> lower = drivers.subList(0, drivers.size() / 2);
		List<Driver> upper = drivers.subList(drivers.size() / 2, drivers.size());
		assertEquals(lower.size(), upper.size());
		assertEquals(-lower.get(0).right(), lower.get(1).right(), 1e-9);
		assertEquals(0.13, lower.get(0).radius(), 1e-9);
		assertEquals(-0.25, lower.get(0).up(), 1e-9);
		List<Driver> slot = lower.subList(2, lower.size());
		assertTrue(slot.size() > 2);
		assertTrue(slot.stream().allMatch(driver -> driver.right() == 0 && driver.up() < 0));
		for (int i = 0; i < lower.size(); i++) {
			assertEquals(lower.get(i).right(), upper.get(i).right(), 1e-9);
			assertEquals(0.5, upper.get(i).up() - lower.get(i).up(), 1e-9);
			assertEquals(lower.get(i).radius(), upper.get(i).radius(), 1e-9);
		}
	}

	@Test
	void theModuleIsWideAcrossAndNarrowUpAndDown() {
		RadiationPattern module = RadiationPattern.of(Cabinets.of(SpeakerKind.LINE_ARRAY));
		BandGains axis = module.at(0, 0);
		BandGains across = module.at(30, 0);
		BandGains down = module.at(0, -30);
		assertTrue(Decibels.fromAmplitude(across.mid() / axis.mid()) > -2);
		assertTrue(Decibels.fromAmplitude(across.high() / axis.high()) > -2);
		assertTrue(Decibels.fromAmplitude(down.mid() / axis.mid()) < -5);
		assertTrue(Decibels.fromAmplitude(down.high() / axis.high()) < -5);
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
