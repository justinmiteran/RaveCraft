package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.Dca;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.List;
import org.junit.jupiter.api.Test;


class HopGainTest {
	private static final DevicePos AT = new DevicePos(0, 0, 0);
	private static final AuxSettings PRE = AuxSettings.DEFAULT;
	private static final AuxSettings POST = AuxSettings.DEFAULT.withPreFader(false);
	private static final VoieSettings SENDING = VoieSettings.DEFAULT.withSend(0, 0);

	private static Hop hop(int side, boolean mono, HopOut out) {
		return new Hop(AT, 0, side, mono, out, AT, 0, out == HopOut.AUX ? 0 : -1, List.of());
	}

	private static double gain(VoieSettings voie, Hop hop, AuxSettings aux) {
		return HopGain.of(new HopSettings(voie, aux, MasterSettings.DEFAULT), hop);
	}

	@Test
	void preFaderAuxIgnoresFader() {
		Hop aux = hop(0, false, HopOut.AUX);
		double open = gain(SENDING, aux, PRE);
		assertTrue(open > 0);
		assertEquals(open, gain(SENDING.withFader(DbStep.OFF), aux, PRE), 1e-12);
	}

	@Test
	void postFaderAuxFollowsFader() {
		assertEquals(0, gain(SENDING.withFader(DbStep.OFF), hop(0, false, HopOut.AUX), POST));
	}

	@Test
	void muteKeepsPreFaderAux() {
		VoieSettings muted = SENDING.withMute(true);
		Hop aux = hop(0, false, HopOut.AUX);
		assertEquals(0, gain(muted, hop(0, false, HopOut.MASTER_L), PRE));
		assertEquals(0, gain(muted, aux, POST));
		assertEquals(gain(SENDING, aux, PRE), gain(muted, aux, PRE), 1e-12);
	}

	@Test
	void balanceFullLeftSilencesMasterRight() {
		VoieSettings left = VoieSettings.DEFAULT.withBalance(-10);
		assertEquals(0, gain(left, hop(1, false, HopOut.MASTER_R), PRE));
		assertEquals(1, gain(left, hop(0, false, HopOut.MASTER_L), PRE), 1e-12);
	}

	@Test
	void monoCopyFeedsBothMasters() {
		assertEquals(1, gain(VoieSettings.DEFAULT, hop(0, true, HopOut.MASTER_L), PRE), 1e-12);
		assertEquals(1, gain(VoieSettings.DEFAULT, hop(0, true, HopOut.MASTER_R), PRE), 1e-12);
	}

	@Test
	void noSendIsSilent() {
		assertEquals(0, gain(VoieSettings.DEFAULT, hop(0, false, HopOut.AUX), PRE));
	}

	private static double fader(VoieSettings voie) {
		return HopGain.fader(new HopSettings(voie, PRE, MasterSettings.DEFAULT));
	}

	@Test
	void faderIsSilentWhenMuted() {
		assertEquals(0, fader(VoieSettings.DEFAULT.withMute(true)));
	}

	@Test
	void faderFollowsTheFaderAlone() {
		VoieSettings voie = VoieSettings.DEFAULT.withFader(-6);
		assertEquals(DbStep.amplitude(-6), fader(voie), 1e-9);
		assertEquals(fader(voie), fader(voie.withBalance(-VoieSettings.MAX_BALANCE)), 1e-9);
	}

	/** The gain of an analog table's reverb. */
	private static double reverb(VoieSettings voie, Hop hop, MasterSettings master) {
		return HopGain.effect(new HopSettings(voie, PRE, master), hop, 0, master.returnDb());
	}

	private static final VoieSettings REV = VoieSettings.DEFAULT.withRev(0);

	@Test
	void reverbIsSilentWithSendOff() {
		assertEquals(0, reverb(VoieSettings.DEFAULT, hop(0, false, HopOut.MASTER_L), MasterSettings.DEFAULT));
	}

	@Test
	void reverbIgnoresTheBalance() {
		VoieSettings left = REV.withBalance(-VoieSettings.MAX_BALANCE);
		assertEquals(reverb(REV, hop(1, false, HopOut.MASTER_R), MasterSettings.DEFAULT),
				reverb(left, hop(1, false, HopOut.MASTER_R), MasterSettings.DEFAULT), 1e-9);
	}

	@Test
	void reverbIsSilentWhenMuted() {
		assertEquals(0, reverb(REV.withMute(true), hop(0, false, HopOut.MASTER_L), MasterSettings.DEFAULT));
	}

	@Test
	void anEffectComesBackIntoAnAux() {
		HopSettings with = new HopSettings(SENDING, AuxSettings.DEFAULT.withLevel(-3), MasterSettings.DEFAULT,
				List.of(DbStep.OFF, -4));
		Hop aux = hop(0, false, HopOut.AUX);
		assertEquals(DbStep.amplitude(-12) / 2, HopGain.effect(with, aux, 1, -5), 1e-9);
		assertEquals(DbStep.amplitude(-12), HopGain.effect(with, hop(0, true, HopOut.AUX), 1, -5), 1e-9);
		assertEquals(0, HopGain.effect(with, aux, 1, DbStep.OFF));
	}

	@Test
	void anEffectPastTheSendsIsSilent() {
		HopSettings with = new HopSettings(REV, PRE, MasterSettings.DEFAULT);
		assertEquals(0, HopGain.effect(with, hop(0, false, HopOut.MASTER_L), 1, 0));
	}

	@Test
	void reverbFollowsFaderSendReturnAndMaster() {
		VoieSettings voie = VoieSettings.DEFAULT.withFader(-6).withRev(-6);
		assertEquals(DbStep.amplitude(-12), reverb(voie, hop(0, false, HopOut.MASTER_L), MasterSettings.DEFAULT), 1e-9);
		assertEquals(DbStep.amplitude(-18), reverb(voie, hop(0, false, HopOut.MASTER_L), MasterSettings.DEFAULT.withReturn(-3).withLevel(-3)), 1e-9);
	}

	@Test
	void aMatrixGainIsTheSumOfItsTaps() {
		Hop matrix = new Hop(AT, 0, 0, false, HopOut.MATRIX_L, AT, 0, -1, List.of(AT));
		HopSettings sent = new HopSettings(SENDING, PRE, MasterSettings.DEFAULT);
		MatrixSettings mix = MatrixSettings.DEFAULT.withMaster(-20).withAux(0, 0);
		assertEquals(0.1 + 0.5, HopGain.through(matrix, hop -> sent, mix), 1e-9);
		assertEquals(0.5, HopGain.through(hop(0, false, HopOut.AUX), hop -> sent, mix), 1e-9);
		assertThrows(IllegalArgumentException.class, () -> gain(SENDING, matrix, PRE));
	}

	/** A voie sent to the first Aux and the first effect, under a DCA at -6 dB when {@code dca}. */
	private static HopSettings commanded(AuxSettings aux, boolean dca) {
		double level = dca ? Dca.amplitude(1, List.of(-6, 0, 0, 0)) : 1;
		return new HopSettings(SENDING.withFader(-3), aux, MasterSettings.DEFAULT, List.of(0), level);
	}

	@Test
	void aDcaLowersTheMasterAndPostFaderAuxes() {
		for (HopOut out : List.of(HopOut.MASTER_L, HopOut.AUX)) {
			Hop hop = hop(0, false, out);
			assertEquals(HopGain.of(commanded(POST, false), hop) * DbStep.amplitude(-6),
					HopGain.of(commanded(POST, true), hop), 1e-9);
		}
	}

	@Test
	void aPreFaderAuxIgnoresTheDca() {
		Hop aux = hop(0, false, HopOut.AUX);
		assertEquals(0.5, HopGain.of(commanded(PRE, true), aux), 1e-9);
	}

	@Test
	void aDcaLowersTheEffectSends() {
		assertEquals(DbStep.amplitude(-9), HopGain.effect(commanded(PRE, true), hop(0, false, HopOut.MASTER_L), 0, 0), 1e-9);
	}

	@Test
	void theMeterFollowsTheDca() {
		assertEquals(DbStep.amplitude(-9), HopGain.fader(commanded(PRE, true)), 1e-9);
	}
}
