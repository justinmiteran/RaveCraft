package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;

class HopGainTest {
	private static final DevicePos AT = new DevicePos(0, 0, 0);
	private static final AuxSettings PRE = AuxSettings.DEFAULT;
	private static final AuxSettings POST = AuxSettings.DEFAULT.withPreFader(false);
	private static final VoieSettings SENDING = VoieSettings.DEFAULT.withSend(0, 0);

	private static Hop hop(int side, boolean mono, HopOut out) {
		return new Hop(AT, 0, side, mono, out, AT, 0, out == HopOut.AUX ? 0 : -1, List.of());
	}

	private static double gain(VoieSettings voie, Hop hop, AuxSettings aux) {
		return HopGain.of(voie, hop, aux, MasterSettings.DEFAULT);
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

	@Test
	void faderIsSilentWhenMuted() {
		assertEquals(0, HopGain.fader(VoieSettings.DEFAULT.withMute(true)));
	}

	@Test
	void faderFollowsTheFaderAlone() {
		VoieSettings voie = VoieSettings.DEFAULT.withFader(-6);
		assertEquals(DbStep.amplitude(-6), HopGain.fader(voie), 1e-9);
		assertEquals(HopGain.fader(voie), HopGain.fader(voie.withBalance(-VoieSettings.MAX_BALANCE)), 1e-9);
	}

	private static final VoieSettings REV = VoieSettings.DEFAULT.withRev(0);

	@Test
	void reverbIsSilentWithSendOff() {
		assertEquals(0, HopGain.reverb(VoieSettings.DEFAULT, hop(0, false, HopOut.MASTER_L), MasterSettings.DEFAULT));
	}

	@Test
	void reverbIgnoresTheBalance() {
		VoieSettings left = REV.withBalance(-VoieSettings.MAX_BALANCE);
		assertEquals(HopGain.reverb(REV, hop(1, false, HopOut.MASTER_R), MasterSettings.DEFAULT),
				HopGain.reverb(left, hop(1, false, HopOut.MASTER_R), MasterSettings.DEFAULT), 1e-9);
	}

	@Test
	void reverbIsSilentWhenMuted() {
		assertEquals(0, HopGain.reverb(REV.withMute(true), hop(0, false, HopOut.MASTER_L), MasterSettings.DEFAULT));
	}

	@Test
	void auxHopsSendNoReverb() {
		assertEquals(0, HopGain.reverb(REV, hop(0, false, HopOut.AUX), MasterSettings.DEFAULT));
	}

	@Test
	void reverbFollowsFaderSendReturnAndMaster() {
		VoieSettings voie = VoieSettings.DEFAULT.withFader(-6).withRev(-6);
		assertEquals(DbStep.amplitude(-12), HopGain.reverb(voie, hop(0, false, HopOut.MASTER_L),
				MasterSettings.DEFAULT), 1e-9);
		assertEquals(DbStep.amplitude(-18), HopGain.reverb(voie, hop(0, false, HopOut.MASTER_L),
				MasterSettings.DEFAULT.withReturn(-3).withLevel(-3)), 1e-9);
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
}
