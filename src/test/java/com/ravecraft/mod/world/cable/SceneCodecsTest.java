package com.ravecraft.mod.world.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.Compressor;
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
import com.ravecraft.mod.core.mixer.Scene;
import com.ravecraft.mod.core.mixer.Scenes;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class SceneCodecsTest {
	private static final List<Integer> LEVELS = Collections.nCopies(VoieSettings.MAX_EFFECTS, -60);
	private static final List<EqBand> BANDS = Collections.nCopies(VoieProcessing.BANDS, new EqBand(20_000, -15, 1000, true));
	private static final Scenes LARGEST = new Scenes(Collections.nCopies(Scenes.COUNT, largest()));

	/** A scene of eight digital blocks, with nothing at its default. */
	private static Scene largest() {
		OutputProcessing out = new OutputProcessing(BANDS, new Limiter(true, -30, 1000));
		VoieProcessing treated = new VoieProcessing(400, new Gate(true, -60, 60), new Compressor(true, -60, 200, 100, 1000, 20),
				BANDS, -1);
		VoieSettings voie = new VoieSettings(-20, true, -15, -15, -15, -10, LEVELS, true, -60, -60, treated, LEVELS);
		MasterSettings master = new MasterSettings(-60, ReverbType.HALL, -60, out, LEVELS);
		MixerSettings block = new MixerSettings(Collections.nCopies(MixerModel.DIGITAL.voies(), voie),
				Collections.nCopies(MixerModel.DIGITAL.auxes(), new AuxSettings(-60, false, out, LEVELS)),
				Collections.nCopies(MixerModel.DIGITAL.matrices(), new MatrixSettings(-60, -60, LEVELS)), master,
				Collections.nCopies(MixerModel.DIGITAL.effects(), new EffectSettings(EffectKind.DELAY, ReverbType.PLATE, 999, 90, -60)));
		return Scene.of("é".repeat(Scene.MAX_NAME), Collections.nCopies(8, block)).pushed(3);
	}

	@Test
	void scenesSurviveBothCodecs() {
		var saved = SceneCodecs.SCENES.encodeStart(JsonOps.INSTANCE, LARGEST).getOrThrow();
		assertEquals(LARGEST, SceneCodecs.SCENES.parse(JsonOps.INSTANCE, saved).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		SceneCodecs.SCENES_STREAM.encode(buf, LARGEST);
		assertEquals(LARGEST, SceneCodecs.SCENES_STREAM.decode(buf));
	}

	@Test
	void theLargestScenesFitAPacket() {
		ByteBuf buf = Unpooled.buffer();
		SceneCodecs.SCENES_STREAM.encode(buf, LARGEST);
		assertTrue(buf.readableBytes() < 200_000, buf.readableBytes() + " bytes");
	}

	@Test
	void missingFieldsReadAsAnEmptyMemory() {
		assertEquals(Scene.EMPTY, SceneCodecs.SCENE.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow());
	}

	@Test
	void labelsSurviveTheirCodec() {
		List<Scenes.Label> labels = Scenes.EMPTY.with(2, largest()).labels();
		var sent = SceneCodecs.LABELS.encodeStart(JsonOps.INSTANCE, labels).getOrThrow();
		assertEquals(labels, SceneCodecs.LABELS.parse(JsonOps.INSTANCE, sent).getOrThrow());
	}
}
