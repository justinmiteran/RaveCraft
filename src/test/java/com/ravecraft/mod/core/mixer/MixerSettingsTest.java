package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.dsp.Limiter;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;



class MixerSettingsTest {
	@Test
	void clampsEveryField() {
		VoieSettings voie = new VoieSettings(99, false, 40, -40, 16, 50, List.of(99), false, 99, 99,
				VoieProcessing.DEFAULT, List.of(99));
		assertEquals(20, voie.gainDb());
		assertEquals(15, voie.lowDb());
		assertEquals(-15, voie.midDb());
		assertEquals(15, voie.highDb());
		assertEquals(10, voie.balance());
		assertEquals(DbStep.MAX, voie.sends().get(0));
		assertEquals(VoieSettings.MAX_SENDS, voie.sends().size());
		assertEquals(DbStep.OFF, voie.sends().get(1));
		assertEquals(DbStep.MAX, voie.faderDb());
		assertEquals(VoieSettings.MAX_EFFECTS, voie.effectDb().size());
		assertEquals(DbStep.MAX, voie.effectDb().getFirst());
		assertEquals(DbStep.OFF, voie.effectDb().get(1));
		assertEquals(DbStep.OFF, AuxSettings.DEFAULT.withLevel(-200).levelDb());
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
				VoieSettings.DEFAULT), List.of(), List.of(), MasterSettings.DEFAULT, List.of());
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
	void fitKeepsTheOutputsTreatmentsOfADigitalBlock() {
		OutputProcessing limited = OutputProcessing.DEFAULT.withLimiter(Limiter.DEFAULT.withOn(true));
		MixerSettings set = MixerSettings.defaults(MixerModel.DIGITAL)
				.withAux(0, AuxSettings.DEFAULT.withLevel(-4).withProcessing(limited))
				.withMaster(MasterSettings.DEFAULT.withLevel(-5).withProcessing(limited))
				.withMatrix(0, MatrixSettings.DEFAULT.withLevel(-6)).withMatrix(1, MatrixSettings.DEFAULT);
		assertEquals(set, set.fit(MixerModel.DIGITAL));
		assertEquals(List.of(MatrixSettings.DEFAULT.withLevel(-6)), set.matrices());
		MixerSettings analog = set.fit(MixerModel.ANALOG);
		assertEquals(List.of(), analog.matrices());
		assertEquals(AuxSettings.DEFAULT.withLevel(-4), analog.auxes().getFirst());
		assertEquals(MasterSettings.DEFAULT.withLevel(-5), analog.master());
	}

	@Test
	void fitGivesEachModelItsEffects() {
		EffectSettings hall = EffectSettings.fresh(0).withReverb(ReverbType.HALL);
		VoieSettings voie = VoieSettings.DEFAULT.withEffect(3, -6);
		AuxSettings aux = AuxSettings.DEFAULT.withEffect(3, -6);
		MixerSettings saved = new MixerSettings(List.of(voie), List.of(aux), List.of(), MasterSettings.DEFAULT,
				List.of(hall));
		MixerSettings digital = saved.fit(MixerModel.DIGITAL);
		assertEquals(List.of(hall, EffectSettings.fresh(1)), digital.effects());
		assertEquals(-6, digital.voies().getFirst().effectDb().get(3));
		assertEquals(-6, digital.auxes().getFirst().effectDb().get(3));
		MixerSettings analog = saved.fit(MixerModel.ANALOG);
		assertEquals(List.of(), analog.effects());
		assertEquals(VoieSettings.DEFAULT, analog.voies().getFirst());
		assertEquals(AuxSettings.DEFAULT, analog.auxes().getFirst());
	}

	@Test
	void anEffectOutOfRangeIsIgnored() {
		MixerSettings digital = MixerSettings.defaults(MixerModel.DIGITAL);
		assertEquals(digital, digital.withEffect(2, EffectSettings.fresh(0)));
		assertEquals(EffectSettings.fresh(0), digital.withEffect(1, EffectSettings.fresh(0)).effects().get(1));
		assertEquals(VoieSettings.DEFAULT, VoieSettings.DEFAULT.withEffect(VoieSettings.MAX_EFFECTS, 0));
		assertEquals(AuxSettings.DEFAULT, AuxSettings.DEFAULT.withEffect(-1, 0));
	}

	@Test
	void withMethodsReplaceOneField() {
		MixerSettings settings = MixerSettings.DEFAULT.withVoie(1, VoieSettings.DEFAULT.withSend(3, -10).withMute(true))
				.withAux(0, AuxSettings.DEFAULT.withLevel(-3)).withMaster(MasterSettings.DEFAULT.withLevel(-7));
		assertEquals(-10, settings.voies().get(1).sends().get(3));
		assertEquals(true, settings.voies().get(1).mute());
		assertEquals(VoieSettings.DEFAULT, settings.voies().get(0));
		assertEquals(-3, settings.auxes().get(0).levelDb());
		assertEquals(-7, settings.master().levelDb());
	}

	@Test
	void settingsKeepAtMostEightVoiesAndAux() {
		MixerSettings big = new MixerSettings(Collections.nCopies(12, VoieSettings.DEFAULT),
				Collections.nCopies(12, AuxSettings.DEFAULT), Collections.nCopies(12, MatrixSettings.DEFAULT),
				MasterSettings.DEFAULT, Collections.nCopies(12, EffectSettings.fresh(0)));
		assertEquals(8, big.effects().size());
		assertEquals(8, big.voies().size());
		assertEquals(8, big.auxes().size());
		assertEquals(8, big.matrices().size());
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

	@Test
	void aVoieJoinsSeveralDca() {
		VoieProcessing both = VoieProcessing.DEFAULT.withDca(0, true).withDca(3, true);
		assertEquals(List.of(true, false, false, true), IntStream.range(0, Dca.COUNT).mapToObj(both::inDca).toList());
		assertEquals(VoieProcessing.DEFAULT, both.withDca(0, false).withDca(3, false));
		assertEquals(both, both.withCutHz(100).withCutHz(both.cutHz()));
	}

	@Test
	void aDcaOutOfRangeChangesNothing() {
		VoieProcessing all = new VoieProcessing(VoieProcessing.FRESH_CUT, Gate.DEFAULT, Compressor.DEFAULT, List.of(), -1);
		assertEquals(Dca.ALL, all.dcas());
		assertEquals(VoieProcessing.DEFAULT, VoieProcessing.DEFAULT.withDca(4, true).withDca(-1, true));
		assertFalse(all.inDca(4) || all.inDca(-1));
		assertEquals(MasterSettings.DEFAULT, MasterSettings.DEFAULT.withDca(4, -6).withDca(-1, -6));
	}

	@Test
	void dcaLevelsAreAlwaysFour() {
		assertEquals(List.of(0, 0, 0, 0), withDcas(List.of()).dcaDb());
		assertEquals(List.of(DbStep.MAX, DbStep.OFF, -1, -2), withDcas(List.of(99, -99, -1, -2, -3, -4)).dcaDb());
		assertEquals(List.of(0, 0, -6, 0), MasterSettings.DEFAULT.withDca(2, -6).withLevel(-3).dcaDb());
	}

	private static MasterSettings withDcas(List<Integer> levels) {
		return new MasterSettings(0, ReverbType.ROOM, 0, OutputProcessing.DEFAULT, levels);
	}
}
