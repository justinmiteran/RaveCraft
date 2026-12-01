package com.ravecraft.mod.world.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.ravecraft.mod.core.cable.CableEnd;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.CableLimits;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Facing4;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CableCodecsTest {
	private static final int ORANGE = 0xFF8800;
	private static final Device PLAYER = new Device(Optional.empty(), Facing4.SOUTH, true);
	private static final Device TOP = new Device(Optional.of(SpeakerKind.RUBBER_TOP), Facing4.WEST, false);
	private static final Device SUB = new Device(Optional.of(SpeakerKind.MOLDED_SUB), Facing4.NORTH, false);

	private static DevicePos at(int x) {
		return new DevicePos(x, -60, 7);
	}

	private static CableEnd end(int x, int socket, Device device) {
		return new CableEnd(new SocketRef(at(x), socket), device);
	}

	/** Player at 0, top at 2, sub at 4. */
	private static CableGraph chain() {
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, TOP), ORANGE, CableLimits.DEFAULT);
		graph.connect(end(2, 1, TOP), end(4, 0, SUB), Segment.NO_COLOR, CableLimits.DEFAULT);
		return graph;
	}

	private static JsonElement encoded(CableGraph graph) {
		return CableCodecs.GRAPH.encodeStart(JsonOps.INSTANCE, graph).getOrThrow();
	}

	private static CableGraph decoded(JsonElement json) {
		return CableCodecs.GRAPH.parse(JsonOps.INSTANCE, json).getOrThrow();
	}

	@Test
	void graphSurvivesARoundTrip() {
		CableGraph graph = chain();
		CableGraph read = decoded(encoded(graph));
		assertEquals(graph.devices(), read.devices());
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
		assertEquals(List.of(at(2), at(4)), read.output(at(0), 0));
		assertEquals(Optional.of(PLAYER), read.device(at(0)));
	}

	@Test
	void colourIsWrittenOnlyWhenSet() {
		String json = encoded(chain()).toString();
		assertEquals(2, json.split("\"color\"", -1).length, "one colour in " + json);
	}

	@Test
	void anUnknownKindDropsOnlyItsCables() {
		JsonObject json = encoded(chain()).getAsJsonObject();
		for (JsonElement device : json.getAsJsonArray("devices")) {
			JsonObject fields = device.getAsJsonObject();
			if (fields.has("kind") && "molded_sub".equals(fields.get("kind").getAsString())) {
				fields.addProperty("kind", "gone");
			}
		}
		CableGraph read = decoded(json);
		assertEquals(List.of(at(2)), read.output(at(0), 0));
		assertEquals(Set.of(at(0), at(2)), read.devices().keySet());
	}
}
