package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.ReverbType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EffectReturnsTest {
	private static final DevicePos A = new DevicePos(0, 0, 0);
	private static final DevicePos B = new DevicePos(1, 0, 0);
	private static final DevicePos C = new DevicePos(2, 0, 0);
	private static final List<DevicePos> TABLE = List.of(A, B, C);
	private static final Hop MASTER = new Hop(A, 0, 0, false, HopOut.MASTER_L, C, 0, -1, List.of());
	private static final Hop AUX = new Hop(A, 0, 0, false, HopOut.AUX, B, 0, 1, List.of());

	private final Map<DevicePos, MixerSettings> blocks = new HashMap<>();

	private static MixerSettings digital(int returnDb) {
		MixerSettings fresh = MixerSettings.defaults(MixerModel.DIGITAL);
		return fresh.withEffect(0, EffectSettings.fresh(0).withReturn(returnDb))
				.withEffect(1, EffectSettings.fresh(1).withReturn(returnDb - 1));
	}

	private List<EffectReturn> of(Hop tap) {
		return EffectReturns.of(tap, TABLE, at -> blocks.getOrDefault(at, MixerSettings.DEFAULT));
	}

	private void digitalTable() {
		blocks.putAll(Map.of(A, digital(-1), B, digital(-3), C, digital(-5)));
	}

	@Test
	void numberedLeftToRight() {
		digitalTable();
		assertEquals(List.of(new EffectReturn(A, 0, digital(-1).effects().get(0), -1),
				new EffectReturn(A, 1, digital(-1).effects().get(1), -2),
				new EffectReturn(B, 0, digital(-3).effects().get(0), -3),
				new EffectReturn(B, 1, digital(-3).effects().get(1), -4),
				new EffectReturn(C, 0, digital(-5).effects().get(0), -5),
				new EffectReturn(C, 1, digital(-5).effects().get(1), -6)), of(MASTER));
	}

	@Test
	void anAuxReturnsItsOwnLevels() {
		digitalTable();
		blocks.put(B, digital(-3).withAux(0, AuxSettings.DEFAULT.withEffect(0, -9).withEffect(5, -12)));
		assertEquals(List.of(-9, DbStep.OFF, DbStep.OFF, DbStep.OFF, DbStep.OFF, -12),
				of(AUX).stream().map(EffectReturn::returnDb).toList());
	}

	@Test
	void anAnalogTableHasItsReverb() {
		blocks.put(C, MixerSettings.DEFAULT
				.withMaster(MasterSettings.DEFAULT.withReverb(ReverbType.HALL).withReturn(-4)));
		EffectReturn master = of(MASTER).getFirst();
		assertEquals(1, of(MASTER).size());
		assertEquals(ReverbType.HALL, master.effect().reverb());
		assertEquals(-4, master.returnDb());
		assertEquals(List.of(DbStep.OFF), of(AUX).stream().map(EffectReturn::returnDb).toList());
	}

	@Test
	void aMissingBlockKeepsItsPlaces() {
		digitalTable();
		blocks.remove(B);
		assertEquals(List.of(-1, -2, DbStep.OFF, DbStep.OFF, -5, -6),
				of(MASTER).stream().map(EffectReturn::returnDb).toList());
		assertEquals(B, of(MASTER).get(3).block());
	}
}
