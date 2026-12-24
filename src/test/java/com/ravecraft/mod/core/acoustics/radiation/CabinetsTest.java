package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.dsp.Decibels;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CabinetsTest {
	@Test
	void everyKindHasACabinet() {
		for (SpeakerKind kind : SpeakerKind.values()) {
			assertNotNull(Cabinets.of(kind), kind.name());
		}
	}

	@Test
	void theBlockHoldsTwoModulesOneAboveTheOther() {
		Cabinet block = Cabinets.of(SpeakerKind.LINE_ARRAY);
		assertEquals(1, block.width(), 1e-9);
		assertEquals(1, block.height(), 1e-9);
		List<Driver> drivers = block.drivers();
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
	void theBlockIsWideAcrossAndNarrowUpAndDown() {
		RadiationPattern block = RadiationPattern.of(Cabinets.of(SpeakerKind.LINE_ARRAY));
		BandGains axis = block.at(0, 0);
		BandGains across = block.at(30, 0);
		BandGains down = block.at(0, -30);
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

	@ParameterizedTest
	@CsvSource({"RAVE_SUB, 2, 1, 1, 3", "RAVE_MID, 1, 1, 0.875, 2", "RAVE_HIGH, 2, 0.5, 0.6875, 5"})
	void raveCabinetsMatchTheirSizeAndDrivers(SpeakerKind kind, double width, double height, double depth, int drivers) {
		Cabinet cabinet = Cabinets.of(kind);
		assertEquals(width, cabinet.width(), 1e-9);
		assertEquals(height, cabinet.height(), 1e-9);
		assertEquals(depth, cabinet.depth(), 1e-9);
		assertEquals(drivers, cabinet.drivers().size());
		assertEquals(0, cabinet.drivers().stream().mapToDouble(Driver::right).sum(), 1e-9);
		assertEquals(0, cabinet.drivers().stream().mapToDouble(Driver::up).sum(), 1e-9);
	}
}
