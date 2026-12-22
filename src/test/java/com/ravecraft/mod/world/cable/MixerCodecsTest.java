package com.ravecraft.mod.world.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.Compressor;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.Gate;
import com.ravecraft.mod.core.mixer.Limiter;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.ReverbType;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class MixerCodecsTest {
	private static final MixerSettings SET = MixerSettings.DEFAULT
			.withVoie(1, VoieSettings.DEFAULT.withGain(6).withLowCut(true).withSend(2, -12).withMute(true))
			.withAux(0, AuxSettings.DEFAULT.withLevel(-3).withPreFader(false))
			.withMaster(MasterSettings.DEFAULT.withLevel(-9));
	private static final MixerSettings REVERB = SET.withVoie(0, VoieSettings.DEFAULT.withRev(-4))
			.withMaster(new MasterSettings(-2, ReverbType.PLATE, -5, OutputProcessing.DEFAULT, List.of()));

	@Test
	void savedSettingsReadBack() {
		var saved = MixerCodecs.SETTINGS.encodeStart(JsonOps.INSTANCE, SET).getOrThrow();
		assertEquals(SET, MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, saved).getOrThrow());
	}

	@Test
	void missingFieldsReadAsDefaults() {
		assertEquals(MixerSettings.DEFAULT, MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow());
	}

	@Test
	void sentSettingsReadBack() {
		ByteBuf buf = Unpooled.buffer();
		MixerCodecs.SETTINGS_STREAM.encode(buf, SET);
		assertEquals(SET, MixerCodecs.SETTINGS_STREAM.decode(buf));
	}

	@Test
	void anOversizedItemStillEncodes() {
		MixerSettings big = new MixerSettings(Collections.nCopies(12, VoieSettings.DEFAULT),
				Collections.nCopies(12, AuxSettings.DEFAULT), List.of(), MasterSettings.DEFAULT, List.of());
		ByteBuf buf = Unpooled.buffer();
		MixerCodecs.SETTINGS_STREAM.encode(buf, big);
		assertEquals(8, MixerCodecs.SETTINGS_STREAM.decode(buf).voies().size());
	}

	@Test
	void reverbSettingsRoundTrip() {
		var saved = MixerCodecs.SETTINGS.encodeStart(JsonOps.INSTANCE, REVERB).getOrThrow();
		assertEquals(REVERB, MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, saved).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		MixerCodecs.SETTINGS_STREAM.encode(buf, REVERB);
		assertEquals(REVERB, MixerCodecs.SETTINGS_STREAM.decode(buf));
	}

	@Test
	void processingRoundTrips() {
		VoieProcessing processing = new VoieProcessing(120, new Gate(true, -30, 20),
				new Compressor(true, -12, 85, 3, 400, 6), List.of(new EqBand(60, 5, 90, false), new EqBand(300, -4, 250, false),
						new EqBand(3000, 2, 400, false), new EqBand(12_000, -7, 50, false)), 0);
		MixerSettings set = SET.withVoie(0, VoieSettings.DEFAULT.withProcessing(processing));
		var saved = MixerCodecs.SETTINGS.encodeStart(JsonOps.INSTANCE, set).getOrThrow();
		assertEquals(set, MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, saved).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		MixerCodecs.SETTINGS_STREAM.encode(buf, set);
		assertEquals(set, MixerCodecs.SETTINGS_STREAM.decode(buf));
	}

	@Test
	void outputsRoundTrip() {
		OutputProcessing aux = new OutputProcessing(List.of(new EqBand(60, 5, 90, false), new EqBand(300, -4, 250, false),
				new EqBand(3000, 2, 400, false), new EqBand(12_000, -7, 50, false)), new Limiter(true, -12, 400));
		OutputProcessing master = aux.withLimiter(new Limiter(true, -30, 60));
		MixerSettings set = MixerSettings.defaults(MixerModel.DIGITAL)
				.withAux(0, new AuxSettings(-3, false, aux, List.of()))
				.withMatrix(0, new MatrixSettings(-1, -2, List.of(-3, -4, -5, -6, -7, -8, -9, -10)))
				.withMaster(new MasterSettings(-2, ReverbType.PLATE, -5, master, List.of()));
		var saved = MixerCodecs.SETTINGS.encodeStart(JsonOps.INSTANCE, set).getOrThrow();
		assertEquals(set, MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, saved).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		MixerCodecs.SETTINGS_STREAM.encode(buf, set);
		assertEquals(set, MixerCodecs.SETTINGS_STREAM.decode(buf));
	}

	@Test
	void effectsRoundTrip() {
		MixerSettings set = MixerSettings.defaults(MixerModel.DIGITAL)
				.withVoie(0, VoieSettings.DEFAULT.withEffect(15, -7))
				.withAux(0, AuxSettings.DEFAULT.withEffect(14, -8))
				.withEffect(0, new EffectSettings(EffectKind.DELAY, ReverbType.PLATE, 512, 63, -9));
		var saved = MixerCodecs.SETTINGS.encodeStart(JsonOps.INSTANCE, set).getOrThrow();
		assertEquals(set, MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, saved).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		MixerCodecs.SETTINGS_STREAM.encode(buf, set);
		assertEquals(set, MixerCodecs.SETTINGS_STREAM.decode(buf));
	}

	@Test
	void anOldSaveReadsWithFreshEffects() {
		MixerSettings read = MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, oldSave(null)).getOrThrow().fit(MixerModel.DIGITAL);
		assertEquals(List.of(EffectSettings.fresh(0), EffectSettings.fresh(1)), read.effects());
		assertEquals(VoieSettings.DEFAULT.effectDb(), read.voies().getFirst().effectDb());
	}

	@Test
	void anOldSaveReadsWithFreshOutputs() {
		MixerSettings read = MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, oldSave(null)).getOrThrow().fit(MixerModel.DIGITAL);
		assertEquals(OutputProcessing.DEFAULT, read.master().processing());
		assertEquals(OutputProcessing.DEFAULT, read.auxes().getFirst().processing());
		assertEquals(List.of(MatrixSettings.DEFAULT), read.matrices());
	}

	private static JsonObject oldSave(String reverb) {
		JsonObject voie = new JsonObject();
		voie.addProperty("gain", 3);
		JsonArray voies = new JsonArray();
		voies.add(voie);
		JsonObject master = new JsonObject();
		master.addProperty("level", -6);
		if (reverb != null) {
			master.addProperty("reverb", reverb);
		}
		JsonObject saved = new JsonObject();
		saved.add("voies", voies);
		saved.add("master", master);
		return saved;
	}

	@Test
	void oldSaveReadsWithReverbDefaults() {
		MixerSettings read = MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, oldSave(null)).getOrThrow();
		assertEquals(DbStep.OFF, read.voies().get(0).revDb());
		assertEquals(MasterSettings.DEFAULT.withLevel(-6), read.master());
	}

	@Test
	void anOldVoieReadsWithAFreshProcessing() {
		MixerSettings read = MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, oldSave(null)).getOrThrow();
		assertEquals(VoieProcessing.DEFAULT, read.voies().getFirst().processing());
	}

	@Test
	void unknownReverbReadsAsRoom() {
		MixerSettings read = MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, oldSave("cave")).getOrThrow();
		assertEquals(ReverbType.ROOM, read.master().reverb());
	}

	@Test
	void dcaRoundTrip() {
		MixerSettings set = MixerSettings.defaults(MixerModel.DIGITAL)
				.withVoie(1, VoieSettings.DEFAULT.withProcessing(VoieProcessing.DEFAULT.withDca(1, true).withDca(3, true)))
				.withMaster(MasterSettings.DEFAULT.withDca(0, -7).withDca(3, DbStep.OFF));
		var saved = MixerCodecs.SETTINGS.encodeStart(JsonOps.INSTANCE, set).getOrThrow();
		assertEquals(set, MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, saved).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		MixerCodecs.SETTINGS_STREAM.encode(buf, set);
		assertEquals(set, MixerCodecs.SETTINGS_STREAM.decode(buf));
	}
}
