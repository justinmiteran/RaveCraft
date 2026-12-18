package com.ravecraft.mod.world.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.ReverbType;
import com.ravecraft.mod.core.mixer.VoieSettings;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class MixerCodecsTest {
	private static final MixerSettings SET = MixerSettings.DEFAULT
			.withVoie(1, VoieSettings.DEFAULT.withGain(6).withLowCut(true).withSend(2, -12).withMute(true))
			.withAux(0, new AuxSettings(-3, false))
			.withMaster(MasterSettings.DEFAULT.withLevel(-9));
	private static final MixerSettings REVERB = SET.withVoie(0, VoieSettings.DEFAULT.withRev(-4))
			.withMaster(new MasterSettings(-2, ReverbType.PLATE, -5));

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
				Collections.nCopies(12, AuxSettings.DEFAULT), MasterSettings.DEFAULT);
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
		assertEquals(new MasterSettings(-6, ReverbType.ROOM, 0), read.master());
	}

	@Test
	void unknownReverbReadsAsRoom() {
		MixerSettings read = MixerCodecs.SETTINGS.parse(JsonOps.INSTANCE, oldSave("cave")).getOrThrow();
		assertEquals(ReverbType.ROOM, read.master().reverb());
	}
}
