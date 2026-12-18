package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuxSeatsTest {
	private static final DevicePos M = new DevicePos(0, 0, 0);
	private static final DevicePos N = new DevicePos(9, 0, 0);
	private static final int OFF = DbStep.OFF;

	private static List<Integer> remap(List<Integer> sends, AuxSeats.Seat voie, Map<AuxSeats.Seat, Integer> index) {
		return AuxSeats.remap(VoieSettings.DEFAULT.withSends(sends).sends(), voie, index, 1).subList(0, 3);
	}

	@Test
	void aBlockAddedOnTheLeftShiftsTheSends() {
		Map<AuxSeats.Seat, Integer> index = Map.of(new AuxSeats.Seat(M, 0), 1, new AuxSeats.Seat(M, 1), 2);
		assertEquals(List.of(OFF, -6, OFF), remap(List.of(-6, OFF), new AuxSeats.Seat(M, 1), index));
	}

	@Test
	void aSendToABlockThatLeftIsDropped() {
		Map<AuxSeats.Seat, Integer> index = Map.of(new AuxSeats.Seat(M, 1), 0);
		assertEquals(List.of(-3, OFF, OFF), remap(List.of(-6, -3), new AuxSeats.Seat(M, 1), index));
	}

	@Test
	void aSplitTableRenumbersItsRightPieceFromZero() {
		Map<AuxSeats.Seat, Integer> index = Map.of(new AuxSeats.Seat(M, 2), 0, new AuxSeats.Seat(M, 3), 1);
		assertEquals(List.of(-1, -2, OFF), remap(List.of(OFF, OFF, -1, -2), new AuxSeats.Seat(M, 3), index));
	}

	@Test
	void effectsMoveTwoByTwo() {
		List<Integer> sends = VoieSettings.DEFAULT.withEffects(List.of(-4, -8)).effectDb();
		Map<AuxSeats.Seat, Integer> index = Map.of(new AuxSeats.Seat(M, 0), 1);
		assertEquals(VoieSettings.DEFAULT.withEffects(List.of(OFF, OFF, -4, -8)).effectDb(),
				AuxSeats.remap(sends, new AuxSeats.Seat(M, 0), index, 2));
	}

	@Test
	void seatsOfAnotherTableAreIgnored() {
		Map<AuxSeats.Seat, Integer> index = Map.of(new AuxSeats.Seat(N, 0), 0, new AuxSeats.Seat(M, 0), 1);
		assertEquals(List.of(OFF, -6, OFF), remap(List.of(-6), new AuxSeats.Seat(M, 0), index));
	}

	@Test
	void reseatMovesSendsReturnsAndSources() {
		MixerSettings block = MixerSettings.defaults(MixerModel.DIGITAL).withMaster(MasterSettings.DEFAULT.withLevel(-9));
		MixerSettings old = block.withVoie(0, VoieSettings.DEFAULT.withSend(0, -1).withEffect(1, -2))
				.withAux(0, AuxSettings.DEFAULT.withEffect(0, -3)).withMatrix(0, MatrixSettings.DEFAULT.withAux(0, -4));
		MixerSettings moved = block.withVoie(0, VoieSettings.DEFAULT.withSend(1, -1).withEffect(3, -2))
				.withAux(0, AuxSettings.DEFAULT.withEffect(2, -3)).withMatrix(0, MatrixSettings.DEFAULT.withAux(1, -4));
		Map<AuxSeats.Seat, Integer> index = Map.of(new AuxSeats.Seat(M, 0), 1);
		assertEquals(moved, AuxSeats.reseat(old, new AuxSeats.Seat(M, 0), index, MixerModel.DIGITAL));
	}
}
