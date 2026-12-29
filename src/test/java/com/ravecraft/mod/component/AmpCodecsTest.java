package com.ravecraft.mod.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

class AmpCodecsTest {
	@Test
	void oldAmpShapeLoadsUnchanged() {
		AmpSettings settings = AmpCodecs.SETTINGS.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{\"on\":true,\"mode\":\"bridged\",\"gain_a\":-3,\"gain_b\":-7}")).getOrThrow();
		assertEquals(AmpMode.BRIDGED, settings.mode(0));
		assertEquals(-3, settings.gain(0));
		assertEquals(-7, settings.gain(1));
		assertEquals(AmpMode.STEREO, settings.mode(1));
		AmpTrips trips = AmpCodecs.TRIPS.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"a\":true}")).getOrThrow();
		assertTrue(trips.channel(0));
		assertFalse(trips.channel(1));
		assertFalse(trips.channel(2));
		// a field at its default is left out, so the two-channel amp sets both its gains
		AmpSettings twoChannels = AmpSettings.DEFAULT.withGain(0, -1).withGain(1, -2);
		JsonObject saved = AmpCodecs.SETTINGS.encodeStart(JsonOps.INSTANCE, twoChannels).getOrThrow().getAsJsonObject();
		assertEquals(-1, saved.get("gain_a").getAsInt());
		assertEquals(-2, saved.get("gain_b").getAsInt());
		assertFalse(saved.has("gain_c"));
		assertFalse(saved.has("mode_cd"));
	}

	@Test
	void fourChannelsSurviveSavingAndSending() {
		AmpSettings settings = new AmpSettings(false, List.of(AmpMode.PARALLEL, AmpMode.BRIDGED), List.of(-1, -2, -3, -4));
		assertEquals(settings, AmpCodecs.SETTINGS.parse(JsonOps.INSTANCE,
				AmpCodecs.SETTINGS.encodeStart(JsonOps.INSTANCE, settings).getOrThrow()).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		AmpCodecs.SETTINGS_STREAM.encode(buf, settings);
		assertEquals(settings, AmpCodecs.SETTINGS_STREAM.decode(buf));
		AmpTrips trips = AmpTrips.NONE.with(3);
		assertEquals(trips, AmpCodecs.TRIPS.parse(JsonOps.INSTANCE,
				AmpCodecs.TRIPS.encodeStart(JsonOps.INSTANCE, trips).getOrThrow()).getOrThrow());
	}
}
