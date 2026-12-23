package com.ravecraft.mod.world.cable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.ravecraft.mod.component.AmpCodecs;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.dsp.Limiter;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.processor.ProcessorSource;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CableCodecsTest {
	private static final int ORANGE = 0xFF8800;
	private static final Device PLAYER = Device.player(Facing4.SOUTH, true);
	private static final Device SHELF = Device.speaker(SpeakerKind.BOOKSHELF, Facing4.WEST);
	private static final Device SUB = Device.speaker(SpeakerKind.HOME_SUB, Facing4.NORTH);

	private static DevicePos at(int x) {
		return new DevicePos(x, -60, 7);
	}

	private static CableEnd end(int x, int socket, Device device) {
		return new CableEnd(new SocketRef(at(x), socket), device);
	}

	/** Player at 0, bookshelf at 2, home sub at 4. */
	private static CableGraph chain() {
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, SHELF), ORANGE, CableLimits.DEFAULT);
		graph.connect(end(2, 1, SHELF), end(4, 0, SUB), Segment.NO_COLOR, CableLimits.DEFAULT);
		return graph;
	}

	private static JsonElement encoded(CableGraph graph) {
		return CableGraphCodec.GRAPH.encodeStart(JsonOps.INSTANCE, graph).getOrThrow();
	}

	private static CableGraph decoded(JsonElement json) {
		return CableGraphCodec.GRAPH.parse(JsonOps.INSTANCE, json).getOrThrow();
	}

	@Test
	void graphSurvivesARoundTrip() {
		CableGraph graph = chain();
		CableGraph read = decoded(encoded(graph));
		assertEquals(graph.devices(), read.devices());
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
		assertEquals(List.of(at(2), at(4)), new Signals(read).flow(at(0)).output(0));
		assertEquals(Optional.of(PLAYER), read.device(at(0)));
	}

	@Test
	void aProcessorSurvivesARoundTrip() {
		ProcessorSettings settings = ProcessorSettings.DEFAULT.with(2,
				new ProcessorOutput(ProcessorSource.BOTH, 120, 8000, -6, true, new Limiter(true, -12, 300)));
		Device processor = Device.processor(Facing4.EAST, settings);
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, processor), ORANGE, CableLimits.DEFAULT);
		graph.connect(end(2, 4, processor), end(4, 0, SHELF), Segment.NO_COLOR, CableLimits.DEFAULT);
		CableGraph read = decoded(encoded(graph));
		assertEquals(Optional.of(processor), read.device(at(2)));
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
	}

	@Test
	void aSplitterSurvivesARoundTrip() {
		Device splitter = Device.splitter(Facing4.EAST);
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, splitter), ORANGE, CableLimits.DEFAULT);
		graph.connect(end(2, 4, splitter), end(4, 0, SHELF), Segment.NO_COLOR, CableLimits.DEFAULT);
		CableGraph read = decoded(encoded(graph));
		assertEquals(Optional.of(splitter), read.device(at(2)));
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
	}

	@Test
	void aProcessorWithCorruptOutputsStaysAFreshProcessor() {
		Device processor = Device.processor(Facing4.EAST, ProcessorSettings.DEFAULT.with(0,
				ProcessorSettings.DEFAULT.output(0).withGain(-6)));
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, processor), ORANGE, CableLimits.DEFAULT);
		JsonElement json = encoded(graph);
		for (JsonElement device : json.getAsJsonObject().getAsJsonArray("devices")) {
			JsonObject settings = device.getAsJsonObject().getAsJsonObject("processor");
			if (settings != null) {
				settings.getAsJsonArray("outputs").remove(0);
			}
		}
		assertEquals(Optional.of(Device.processor(Facing4.EAST, ProcessorSettings.DEFAULT)), decoded(json).device(at(2)));
	}

	@Test
	void anAmplifierSurvivesARoundTrip() {
		AmpSettings settings = new AmpSettings(false, List.of(AmpMode.PARALLEL), List.of(-6, AmpSettings.GAIN_OFF));
		Device amp = Device.amplifier(AmpModel.COMPACT, Facing4.EAST, settings);
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 1, amp), ORANGE, CableLimits.DEFAULT);
		graph.connect(end(2, 3, amp), end(4, 0, SHELF), Segment.NO_COLOR, CableLimits.DEFAULT);
		CableGraph read = decoded(encoded(graph));
		assertEquals(Optional.of(amp), read.device(at(2)));
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
	}

	@Test
	void anOldWorldGoesQuiet() {
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.WEST)), ORANGE,
				CableLimits.DEFAULT);
		CableGraph read = decoded(encoded(graph));
		assertEquals(Mute.NO_AMP, new Signals(read).flow(at(0)).mute(at(2)));
	}

	@Test
	void ampSettingsReadTheirDefaults() {
		JsonObject empty = new JsonObject();
		assertEquals(AmpSettings.DEFAULT, AmpCodecs.SETTINGS.parse(JsonOps.INSTANCE, empty).getOrThrow());
	}

	@Test
	void savedDevicesKeepTheirFormat() {
		JsonObject json = encoded(chain()).getAsJsonObject();
		for (JsonElement device : json.getAsJsonArray("devices")) {
			Set<String> keys = device.getAsJsonObject().keySet();
			assertTrue(Set.of("pos", "kind", "facing", "powered").containsAll(keys), "old fields only: " + keys);
		}
		CableGraph read = decoded(json);
		assertEquals(Optional.of(Device.player(Facing4.SOUTH, true)), read.device(at(0)));
		assertEquals(Optional.of(Device.speaker(SpeakerKind.BOOKSHELF, Facing4.WEST)), read.device(at(2)));
	}

	@Test
	void thePlaceOfASpeakerSurvivesARoundTrip() {
		Device hanging = Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.EAST, 5);
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, hanging), ORANGE, CableLimits.DEFAULT);
		JsonElement json = encoded(graph);
		assertEquals(Optional.of(hanging), decoded(json).device(at(2)));
		for (JsonElement device : json.getAsJsonObject().getAsJsonArray("devices")) {
			device.getAsJsonObject().remove("place");
		}
		assertEquals(Optional.of(Device.speaker(SpeakerKind.LINE_ARRAY, Facing4.EAST)), decoded(json).device(at(2)));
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
			if (fields.has("kind") && "home_sub".equals(fields.get("kind").getAsString())) {
				fields.addProperty("kind", "gone");
			}
		}
		CableGraph read = decoded(json);
		assertEquals(List.of(at(2)), new Signals(read).flow(at(0)).output(0));
		assertEquals(Set.of(at(0), at(2)), read.devices().keySet());
	}

	private static final List<Clip> CLIPS = List.of(
			new Clip(at(1), ClipFace.UP, new Vec(1.5, -58.9, 7.5)),
			new Clip(at(1), ClipFace.NORTH, new Vec(1.25, -59.5, 6.9375)));

	@Test
	void clipsRoundTrip() {
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, SHELF), ORANGE, CLIPS, CableLimits.DEFAULT);
		CableGraph read = decoded(encoded(graph));
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
		assertEquals(CLIPS, read.all().iterator().next().clips());
		assertTrue(encoded(graph).toString().contains("\"face\":\"up\""));
	}

	@Test
	void readsCablesSavedBeforeClips() {
		JsonObject json = encoded(chain()).getAsJsonObject();
		for (JsonElement cable : json.getAsJsonArray("cables")) {
			cable.getAsJsonObject().remove("clips");
		}
		for (Segment segment : decoded(json).all()) {
			assertTrue(segment.clips().isEmpty());
		}
	}

	@Test
	void viewsCarryClips() {
		CableView view = new CableView(1, at(2), new Vec(0, 1, 2), new Vec(3, 4, 5), ORANGE, true, CLIPS, false);
		List<CableView> read = CableCodecs.VIEWS.parse(JsonOps.INSTANCE,
				CableCodecs.VIEWS.encodeStart(JsonOps.INSTANCE, List.of(view)).getOrThrow()).getOrThrow();
		assertEquals(List.of(view), read);
	}

	@Test
	void aFullGraphSurvivesARoundTrip() {
		CableGraph graph = new CableGraph();
		graph.connect(end(0, 0, PLAYER), end(2, 0, SHELF), ORANGE, CLIPS, CableLimits.DEFAULT);
		graph.loose().leave(end(2, 1, SHELF), Segment.NO_COLOR, CLIPS, CableLimits.DEFAULT);
		CableGraph read = decoded(encoded(graph));
		assertEquals(graph.devices(), read.devices());
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
		assertEquals(CLIPS, read.all().iterator().next().clips());
		assertEquals(List.copyOf(graph.loose().all()), List.copyOf(read.loose().all()));
	}

	@Test
	void aSaveWithoutLooseCablesLoads() {
		JsonObject json = encoded(chain()).getAsJsonObject();
		json.remove("loose");
		CableGraph read = decoded(json);
		assertEquals(Set.copyOf(chain().all()), Set.copyOf(read.all()));
		assertTrue(read.loose().all().isEmpty());
	}

	@Test
	void looseCablesSurviveASave() {
		CableGraph graph = chain();
		graph.loose().leave(end(4, 1, SUB), ORANGE, CLIPS, CableLimits.DEFAULT);
		CableGraph read = decoded(encoded(graph));
		assertEquals(List.copyOf(graph.loose().all()), List.copyOf(read.loose().all()));
		assertEquals(1, read.loose().all().size());
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
	}

	@Test
	void aCorruptLooseCableIsSkippedAndTheRestLoads() {
		CableGraph graph = chain();
		graph.loose().leave(end(4, 1, SUB), ORANGE, CLIPS, CableLimits.DEFAULT);
		JsonObject json = encoded(graph).getAsJsonObject();
		JsonObject empty = new JsonObject();
		empty.add("socket", json.getAsJsonArray("loose").get(0).getAsJsonObject().get("socket"));
		empty.add("clips", new com.google.gson.JsonArray());
		json.getAsJsonArray("loose").add(empty);
		CableGraph read = decoded(json);
		assertEquals(1, read.loose().all().size());
		assertEquals(Set.copyOf(graph.all()), Set.copyOf(read.all()));
	}

	@Test
	void aLooseCableOnATakenSocketIsSkipped() {
		CableGraph graph = chain();
		JsonObject json = encoded(graph).getAsJsonObject();
		graph.loose().leave(end(4, 1, SUB), ORANGE, CLIPS, CableLimits.DEFAULT);
		JsonObject loose = encoded(graph).getAsJsonObject().getAsJsonArray("loose").get(0).getAsJsonObject();
		loose.add("socket", json.getAsJsonArray("cables").get(0).getAsJsonObject().get("a"));
		com.google.gson.JsonArray array = new com.google.gson.JsonArray();
		array.add(loose);
		json.add("loose", array);
		CableGraph read = decoded(json);
		assertTrue(read.loose().all().isEmpty());
		assertEquals(2, read.all().size());
	}

	@Test
	void aLooseViewRoundTrips() {
		CableView view = new CableView(0, at(2), new Vec(0, 1, 2), new Vec(1.5, -58.9, 7.5), ORANGE, true, CLIPS, true);
		List<CableView> read = CableCodecs.VIEWS.parse(JsonOps.INSTANCE,
				CableCodecs.VIEWS.encodeStart(JsonOps.INSTANCE, List.of(view)).getOrThrow()).getOrThrow();
		assertEquals(List.of(view), read);
		assertTrue(read.get(0).loose());
	}

	@Test
	void aViewSavedWithoutTheFlagIsNotLoose() {
		JsonElement json = CableCodecs.VIEWS.encodeStart(JsonOps.INSTANCE, List.of(
				new CableView(0, at(2), new Vec(0, 1, 2), new Vec(3, 4, 5), ORANGE, true, List.of(), false))).getOrThrow();
		json.getAsJsonArray().get(0).getAsJsonObject().remove("loose");
		assertFalse(CableCodecs.VIEWS.parse(JsonOps.INSTANCE, json).getOrThrow().get(0).loose());
	}
}
