package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.audio.mix.MixMembers.Mix;
import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.HopOut;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MixMembersTest {
	private static final DevicePos TABLE = new DevicePos(0, 0, 0);
	private static final BusKey MASTER = new BusKey(TABLE, HopOut.MASTER_L, 0);
	private static final BusKey AUX_1 = new BusKey(TABLE, HopOut.AUX, 0);
	private static final BusKey AUX_2 = new BusKey(TABLE, HopOut.AUX, 1);

	private static Mix mix(int number, boolean sounding, BusKey... buses) {
		return new Mix(number, sounding, Set.of(buses));
	}

	@Test
	void mixesSharingABusMerge() {
		assertEquals(Map.of(2, 1), MixMembers.merges(List.of(mix(1, true, MASTER), mix(2, true, MASTER, AUX_1))));
	}

	@Test
	void aChainOfSharedBusesMergesIntoOne() {
		assertEquals(Map.of(2, 1, 3, 1), MixMembers.merges(
				List.of(mix(1, true, MASTER), mix(3, true, AUX_1), mix(2, true, MASTER, AUX_1))));
	}

	@Test
	void theSoundingMixStays() {
		assertEquals(Map.of(1, 2), MixMembers.merges(List.of(mix(1, false, MASTER), mix(2, true, MASTER))));
	}

	@Test
	void separateAuxesStayApart() {
		assertEquals(Map.of(), MixMembers.merges(List.of(mix(1, true, AUX_1), mix(2, true, AUX_2), mix(3, true))));
	}

	@Test
	void baseAlignsTheBlocksHeard() {
		assertEquals(33, MixMembers.base(40, 7));
	}
}
