package com.ravecraft.mod.world.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class MixerCodecsTest {
	private static final MixerSettings SET = MixerSettings.DEFAULT
			.withVoie(1, VoieSettings.DEFAULT.withGain(6).withLowCut(true).withSend(2, -12).withMute(true))
			.withAux(0, new AuxSettings(-3, false))
			.withMaster(new MasterSettings(-9));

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
}
