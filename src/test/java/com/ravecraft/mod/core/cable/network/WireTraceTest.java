package com.ravecraft.mod.core.cable.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.shape.CableCurve;
import com.ravecraft.mod.core.cable.shape.ClippedCurve;
import com.ravecraft.mod.core.cable.shape.LooseTail;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WireTraceTest {
	private static final CableCurve.Ground OPEN = (x, y, z) -> Double.NaN;
	private static final Vec FROM = new Vec(0.5, 10, 0.5);
	private static final Vec TO = new Vec(6.5, 10, 0.5);

	private static Clip clipAt(double x, double y, double z) {
		return new Clip(new DevicePos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)), ClipFace.UP,
				new Vec(x, y, z));
	}

	@Test
	void fullCableIsSolidAlongItsCurve() {
		List<Clip> clips = List.of(clipAt(3.5, 11, 0.5));
		WireTrace trace = WireTrace.of(new NetworkSnapshot.Wire(FROM, clips, Optional.of(TO), Segment.NO_COLOR,
				ChainPlace.NONE), OPEN);

		assertEquals(ClippedCurve.points(FROM, clips, TO, OPEN), trace.solid());
		assertTrue(trace.dashed().isEmpty());
	}

	@Test
	void looseCableDashesItsLastSpanAndTail() {
		Clip held = clipAt(3.5, 11, 0.5);
		Clip end = clipAt(6.5, 11, 0.5);
		WireTrace trace = WireTrace.of(new NetworkSnapshot.Wire(FROM, List.of(held, end), Optional.empty(),
				Segment.NO_COLOR, ChainPlace.NONE), OPEN);

		List<Vec> curve = ClippedCurve.points(FROM, List.of(held), end.spot(), OPEN);
		assertEquals(held.spot(), trace.solid().getLast());
		assertEquals(held.spot(), trace.dashed().getFirst());
		List<Vec> joined = new ArrayList<>(trace.solid());
		joined.addAll(trace.dashed().subList(1, trace.dashed().size()));
		List<Vec> expected = new ArrayList<>(curve);
		expected.addAll(LooseTail.of(curve.get(curve.size() - 2), end.spot(), OPEN).points());
		assertEquals(expected, joined);
	}

	@Test
	void looseCableWithOnlyItsFreeEndIsAllDashed() {
		Clip end = clipAt(3.5, 10, 0.5);
		WireTrace trace = WireTrace.of(new NetworkSnapshot.Wire(FROM, List.of(end), Optional.empty(),
				Segment.NO_COLOR, ChainPlace.NONE), OPEN);

		assertEquals(List.of(FROM), trace.solid());
		assertEquals(FROM, trace.dashed().getFirst());
		assertEquals(new Vec(3.5, 10 - LooseTail.LENGTH, 0.5), trace.dashed().getLast());
	}

	@Test
	void looseCableWithoutClipsIsItsSocket() {
		WireTrace trace = WireTrace.of(new NetworkSnapshot.Wire(FROM, List.of(), Optional.empty(), Segment.NO_COLOR,
				ChainPlace.NONE), OPEN);

		assertEquals(List.of(FROM), trace.solid());
		assertTrue(trace.dashed().isEmpty());
	}
}
