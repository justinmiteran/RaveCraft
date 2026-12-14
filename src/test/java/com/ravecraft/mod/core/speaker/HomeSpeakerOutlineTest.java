package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class HomeSpeakerOutlineTest {
	private static final Path MODELS = Path.of("src/main/resources/assets/ravecraft/models/block");

	/** Each outline is the bounding box of the elements of its block model, written by home_speakers.py. */
	@Test
	void eachOutlineIsItsModelsBoundingBox() throws IOException {
		for (SpeakerKind kind : HomeSpeakerWood.homeKinds()) {
			for (HomeSpeakerWood wood : HomeSpeakerWood.values()) {
				String id = wood.blockId(kind);
				assertEquals(bounds(id), HomeSpeakerOutline.of(kind, wood), id);
			}
		}
	}

	@Test
	void aTowerSplitsAtTheBlockAndClampsItsTop() {
		HomeSpeakerOutline tower = new HomeSpeakerOutline(3, 0, 3.5, 13, 25, 13.5);
		assertEquals(new HomeSpeakerOutline(3, 0, 3.5, 13, 16, 13.5), tower.lowerHalf());
		assertEquals(new HomeSpeakerOutline(3, 0, 3.5, 13, 9, 13.5), tower.upperHalf());
		HomeSpeakerOutline tooTall = new HomeSpeakerOutline(3, 0, 3.5, 13, 40, 13.5);
		assertEquals(new HomeSpeakerOutline(3, 0, 3.5, 13, 16, 13.5), tooTall.upperHalf());
	}

	private static HomeSpeakerOutline bounds(String id) throws IOException {
		JsonArray elements = JsonParser.parseString(Files.readString(MODELS.resolve(id + ".json"),
				StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("elements");
		double[] min = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
		double[] max = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
		for (JsonElement element : elements) {
			JsonArray from = element.getAsJsonObject().getAsJsonArray("from");
			JsonArray to = element.getAsJsonObject().getAsJsonArray("to");
			for (int axis = 0; axis < 3; axis++) {
				min[axis] = Math.min(min[axis], from.get(axis).getAsDouble());
				max[axis] = Math.max(max[axis], to.get(axis).getAsDouble());
			}
		}
		return new HomeSpeakerOutline(min[0], min[1], min[2], max[0], max[1], max[2]);
	}
}
