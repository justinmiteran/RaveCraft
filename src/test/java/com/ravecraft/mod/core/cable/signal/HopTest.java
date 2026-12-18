package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;
import org.junit.jupiter.api.Test;

class HopTest {
	private static final DevicePos LEFT = new DevicePos(0, 0, 0);
	private static final DevicePos MASTER = new DevicePos(1, 0, 0);
	private static final List<DevicePos> TABLE = List.of(LEFT, MASTER);

	private static Hop matrix(HopOut out, boolean mono) {
		return new Hop(LEFT, 1, 0, mono, out, LEFT, 0, -1, TABLE);
	}

	private static Hop master(HopOut out, boolean mono) {
		return new Hop(LEFT, 1, 0, mono, out, MASTER, 0, -1, List.of());
	}

	private static Hop aux(int send, boolean mono) {
		return new Hop(LEFT, 1, 0, mono, HopOut.AUX, TABLE.get(send), 0, send, List.of());
	}

	@Test
	void aStereoVoieTapsItsOwnMasterSide() {
		assertEquals(List.of(master(HopOut.MASTER_L, false), aux(0, false), aux(1, false)),
				matrix(HopOut.MATRIX_L, false).taps());
		assertEquals(List.of(aux(0, false), aux(1, false)), matrix(HopOut.MATRIX_R, false).taps());
	}

	@Test
	void aMonoVoieTapsBothSides() {
		assertEquals(List.of(master(HopOut.MASTER_L, true), aux(0, true), aux(1, true)),
				matrix(HopOut.MATRIX_L, true).taps());
		assertEquals(List.of(master(HopOut.MASTER_R, true), aux(0, true), aux(1, true)),
				matrix(HopOut.MATRIX_R, true).taps());
	}

	@Test
	void anotherHopIsItsOwnTap() {
		assertEquals(List.of(aux(0, true)), aux(0, true).taps());
		assertEquals(List.of(master(HopOut.MASTER_L, true)), master(HopOut.MASTER_L, true).taps());
	}

	private static Hop knowing(Hop hop) {
		return new Hop(hop.voieBlock(), hop.voie(), hop.side(), hop.monoCopy(), hop.out(), hop.outBlock(),
				hop.outSlot(), hop.send(), TABLE);
	}

	@Test
	void bareForgetsTheTableButForAMatrix() {
		assertEquals(aux(0, true), knowing(aux(0, true)).bare());
		assertEquals(master(HopOut.MASTER_L, false), knowing(master(HopOut.MASTER_L, false)).bare());
		assertEquals(TABLE, matrix(HopOut.MATRIX_L, true).bare().table());
	}

	@Test
	void tapsAreBare() {
		assertEquals(List.of(aux(1, false)), knowing(aux(1, false)).taps());
	}
}
