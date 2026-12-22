package com.ravecraft.mod.core.acoustics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DeviceProfileTest {
	@Test
	void narrowedKeepsTheTighterCut() {
		DeviceProfile tighterLow = DeviceProfile.RUBBER_TOP.narrowed(100, 0);
		assertEquals(100, tighterLow.lowCutHz());
		assertEquals(0, tighterLow.highCutHz());

		DeviceProfile addedHigh = DeviceProfile.RUBBER_TOP.narrowed(50, 5000);
		assertEquals(70, addedHigh.lowCutHz());
		assertEquals(5000, addedHigh.highCutHz());
	}

	@Test
	void narrowedKeepsItsOwnHighCutUnlessTheNewOneIsLower() {
		assertEquals(120, DeviceProfile.RUBBER_SUB.narrowed(0, 5000).highCutHz());
		assertEquals(80, DeviceProfile.RUBBER_SUB.narrowed(0, 80).highCutHz());
	}

	@Test
	void narrowedByNothingIsEqual() {
		assertEquals(DeviceProfile.RUBBER_TOP, DeviceProfile.RUBBER_TOP.narrowed(0, 0));
		assertEquals(DeviceProfile.RUBBER_SUB.narrowed(30, 100), DeviceProfile.RUBBER_SUB.narrowed(30, 100));
	}
}
