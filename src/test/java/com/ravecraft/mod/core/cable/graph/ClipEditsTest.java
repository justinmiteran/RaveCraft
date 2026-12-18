package com.ravecraft.mod.core.cable.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.ClipHit;
import com.ravecraft.mod.core.cable.clip.ClipLoss;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClipEditsTest {
	private static final CableLimits LIMITS = new CableLimits(12, 3, Segment.MAX_CLIPS);
	private static final CableLimits SHORT = new CableLimits(2, 3, Segment.MAX_CLIPS);
	private static final int RED = 0xFF0000;
	private final CableGraph graph = new CableGraph();

	private static Device speaker() {
		return Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
	}

	private static SocketRef socket(int x) {
		return new SocketRef(new DevicePos(x, 0, 0), 0);
	}

	private static CableEnd end(int x) {
		return new CableEnd(socket(x), speaker());
	}

	private static Clip clipAt(double x) {
		return new Clip(new DevicePos((int) Math.floor(x), 0, 1), ClipFace.UP, new Vec(x, 0.5, 0.5));
	}

	private static List<Clip> clips(double... xs) {
		return Arrays.stream(xs).mapToObj(ClipEditsTest::clipAt).toList();
	}

	private ClipHit hit(Clip clip) {
		return graph.clips().at(clip.host(), clip.face(), clip.spot(), ClipHit.REACH).orElseThrow();
	}

	private int worldUnits() {
		return graph.all().stream().mapToInt(Segment::units).sum()
				+ graph.loose().all().stream().mapToInt(LooseCable::units).sum();
	}

	@Test
	void oneClipOffACableThatStillFitsTightensItAndGivesTheClipBack() {
		List<Clip> clips = clips(1.5, 2.5);
		graph.connect(end(0), end(3), RED, clips, LIMITS);
		int before = worldUnits();
		ClipLoss loss = ClipEdits.unclipOne(graph, hit(clips.get(0)), LIMITS).orElseThrow();
		assertEquals(1, loss.dropped());
		assertEquals(List.of(clips.get(1)), graph.at(socket(0)).orElseThrow().clips());
		assertEquals(before, worldUnits() + loss.dropped());
		assertEquals(List.of(new DevicePos(0, 0, 0), new DevicePos(3, 0, 0)), loss.ends());
	}

	@Test
	void oneClipOffACableThatNoLongerFitsCutsItInTwoLooseEnds() {
		List<Clip> clips = clips(1.5, 3, 4.5);
		assertEquals(ConnectResult.CONNECTED, graph.connect(end(0), end(6), RED, clips, SHORT));
		int before = worldUnits();
		ClipLoss loss = ClipEdits.unclipOne(graph, hit(clips.get(1)), SHORT).orElseThrow();
		assertEquals(0, loss.dropped(), "the clip pays the second piece");
		assertTrue(graph.all().isEmpty());
		assertEquals(List.of(clips.get(0)), graph.loose().at(socket(0)).orElseThrow().clips());
		assertEquals(List.of(clips.get(2)), graph.loose().at(socket(6)).orElseThrow().clips());
		assertEquals(before, worldUnits() + loss.dropped());
	}

	@Test
	void theLoneClipOfALooseCableTakesTheWholeCable() {
		List<Clip> clips = clips(1.5);
		graph.loose().leave(end(0), RED, clips, LIMITS);
		ClipLoss loss = ClipEdits.unclipOne(graph, hit(clips.get(0)), LIMITS).orElseThrow();
		assertEquals(2, loss.dropped());
		assertTrue(graph.loose().all().isEmpty());
		assertTrue(graph.devices().isEmpty());
	}

	@Test
	void oneClipOffALooseCableKeepsTheOthers() {
		List<Clip> clips = clips(1.5, 2.5, 3.5);
		graph.loose().leave(end(0), RED, clips, LIMITS);
		ClipLoss loss = ClipEdits.unclipOne(graph, hit(clips.get(1)), LIMITS).orElseThrow();
		assertEquals(1, loss.dropped());
		assertEquals(List.of(clips.get(0), clips.get(2)), graph.loose().at(socket(0)).orElseThrow().clips());
	}

	@Test
	void onlyTheAimedClipGoesWhenAnEqualOneIsOnTheCable() {
		Clip twice = clipAt(1.5);
		List<Clip> clips = List.of(twice, clipAt(2.5), new Clip(twice.host(), twice.face(), twice.spot()));
		graph.loose().leave(end(0), RED, clips, LIMITS);
		ClipLoss loss = ClipEdits.unclipOne(graph, new ClipHit(socket(0), 0, true), LIMITS).orElseThrow();
		assertEquals(1, loss.dropped());
		assertEquals(2, graph.loose().at(socket(0)).orElseThrow().clips().size());
	}

	@Test
	void theWholeCableBetweenTwoSocketsComesBack() {
		List<Clip> clips = clips(1.5, 2.5);
		graph.connect(end(0), end(3), RED, clips, LIMITS);
		ClipLoss loss = ClipEdits.unclipWhole(graph, hit(clips.get(1))).orElseThrow();
		assertEquals(3, loss.dropped());
		assertEquals(RED, loss.color());
		assertTrue(graph.all().isEmpty());
		assertTrue(graph.devices().isEmpty());
	}

	@Test
	void theWholeLooseCableComesBack() {
		List<Clip> clips = clips(1.5, 2.5);
		graph.loose().leave(end(0), RED, clips, LIMITS);
		ClipLoss loss = ClipEdits.unclipWhole(graph, hit(clips.get(0))).orElseThrow();
		assertEquals(3, loss.dropped());
		assertEquals(List.of(new DevicePos(0, 0, 0)), loss.ends());
		assertTrue(graph.loose().all().isEmpty());
	}

	@Test
	void aClipNoCableHoldsTakesNothing() {
		ClipHit nowhere = new ClipHit(socket(0), 0, false);
		assertTrue(ClipEdits.unclipOne(graph, nowhere, LIMITS).isEmpty());
		assertTrue(ClipEdits.unclipWhole(graph, nowhere).isEmpty());
		assertTrue(ClipEdits.unclipOne(graph, new ClipHit(socket(0), 0, true), LIMITS).isEmpty());
	}
}
