package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.ravecraft.mod.core.cable.MixerModel;

class MixerSettingsTest {
	@Test
	void clampsEveryField() {
		VoieSettings voie = new VoieSettings(99, false, 40, -40, 16, 50, List.of(99), false, 99, 99,
				VoieProcessing.DEFAULT);
		assertEquals(20, voie.gainDb());
		assertEquals(15, voie.lowDb());
		assertEquals(-15, voie.midDb());
		assertEquals(15, voie.highDb());
		assertEquals(10, voie.balance());
		assertEquals(DbStep.MAX, voie.sends().get(0));
		assertEquals(VoieSettings.MAX_SENDS, voie.sends().size());
		assertEquals(DbStep.OFF, voie.sends().get(1));
		assertEquals(DbStep.MAX, voie.faderDb());
		assertEquals(DbStep.OFF, new AuxSettings(-200, true).levelDb());
		assertEquals(DbStep.MAX, MasterSettings.DEFAULT.withLevel(50).levelDb());
	}

	@Test
	void offIsSilent() {
		assertEquals(0, DbStep.amplitude(DbStep.OFF));
		assertEquals(1, DbStep.amplitude(0), 1e-9);
		assertEquals(Math.pow(10, -6 / 20.0), DbStep.amplitude(-6), 1e-9);
	}

	@Test
	void fitPadsAndCuts() {
		MixerSettings three = new MixerSettings(List.of(VoieSettings.DEFAULT, VoieSettings.DEFAULT.withFader(-5),
				VoieSettings.DEFAULT), List.of(), MasterSettings.DEFAULT);
		MixerSettings fitted = three.fit(MixerModel.ANALOG);
		assertEquals(2, fitted.voies().size());
		assertEquals(-5, fitted.voies().get(1).faderDb());
		assertEquals(List.of(AuxSettings.DEFAULT), fitted.auxes());
		assertEquals(MixerSettings.defaults(MixerModel.ANALOG), MixerSettings.DEFAULT);
	}

	@Test
	void fitDropsWhatTheModelCannotShow() {
		VoieProcessing compressed = VoieProcessing.DEFAULT.withComp(Compressor.DEFAULT.withOn(true));
		VoieSettings voie = VoieSettings.DEFAULT.withLow(6).withMid(5).withHigh(4).withProcessing(compressed);
		MixerSettings both = MixerSettings.DEFAULT.withVoie(0, voie);
		assertEquals(voie.withProcessing(VoieProcessing.DEFAULT), both.fit(MixerModel.ANALOG).voies().getFirst());
		assertEquals(voie.withLow(0).withMid(0).withHigh(0), both.fit(MixerModel.DIGITAL).voies().getFirst());
	}

	@Test
	void withMethodsReplaceOneField() {
		MixerSettings settings = MixerSettings.DEFAULT.withVoie(1, VoieSettings.DEFAULT.withSend(3, -10).withMute(true))
				.withAux(0, new AuxSettings(-3, false)).withMaster(MasterSettings.DEFAULT.withLevel(-7));
		assertEquals(-10, settings.voies().get(1).sends().get(3));
		assertEquals(true, settings.voies().get(1).mute());
		assertEquals(VoieSettings.DEFAULT, settings.voies().get(0));
		assertEquals(-3, settings.auxes().get(0).levelDb());
		assertEquals(-7, settings.master().levelDb());
	}

	@Test
	void settingsKeepAtMostEightVoiesAndAux() {
		MixerSettings big = new MixerSettings(Collections.nCopies(12, VoieSettings.DEFAULT),
				Collections.nCopies(12, AuxSettings.DEFAULT), MasterSettings.DEFAULT);
		assertEquals(8, big.voies().size());
		assertEquals(8, big.auxes().size());
	}

	@Test
	void aFreshVoieSendsNothingToTheReverb() {
		assertEquals(DbStep.OFF, VoieSettings.DEFAULT.revDb());
		assertEquals(-6, VoieSettings.DEFAULT.withRev(-6).revDb());
	}

	@Test
	void aFreshMasterIsARoomAtZeroReturn() {
		assertEquals(ReverbType.ROOM, MasterSettings.DEFAULT.reverb());
		assertEquals(0, MasterSettings.DEFAULT.returnDb());
		assertEquals(ReverbType.HALL, ReverbType.byId("hall"));
		assertEquals(ReverbType.ROOM, ReverbType.byId("cave"));
		assertEquals(ReverbType.PLATE, ReverbType.byIndex(99));
	}
}
