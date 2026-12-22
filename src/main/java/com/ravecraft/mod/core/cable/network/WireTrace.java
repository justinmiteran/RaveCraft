package com.ravecraft.mod.core.cable.network;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.shape.CableCurve;
import com.ravecraft.mod.core.cable.shape.ClippedCurve;
import com.ravecraft.mod.core.cable.shape.LooseTail;
import java.util.ArrayList;
import java.util.List;

/**
 * The line the network tester draws along one cable, on the same curve as the cable itself: solid where the cable is
 * held at both ends of a span, dashed for the span of a loose cable that ends at its free end and for its tail.
 *
 * @param solid the points of the solid part, from the first socket; empty or one point when there is none
 * @param dashed the points of the dashed part, starting where the solid part ends; empty for a full cable
 */
public record WireTrace(List<Vec> solid, List<Vec> dashed) {
	/** Copies the lists. */
	public WireTrace {
		solid = List.copyOf(solid);
		dashed = List.copyOf(dashed);
	}

	/**
	 * The trace of a cable.
	 *
	 * @param wire the cable; when loose, its last clip is its free end
	 * @param ground what it rests on
	 * @return its trace
	 */
	public static WireTrace of(NetworkSnapshot.Wire wire, CableCurve.Ground ground) {
		if (wire.to().isPresent()) {
			return new WireTrace(ClippedCurve.points(wire.from(), wire.clips(), wire.to().get(), ground), List.of());
		}
		if (wire.clips().isEmpty()) {
			return new WireTrace(List.of(wire.from()), List.of());
		}
		return loose(wire, ground);
	}

	/** A loose cable: solid up to its last held anchor, then dashed to its free end and along its tail. */
	private static WireTrace loose(NetworkSnapshot.Wire wire, CableCurve.Ground ground) {
		List<Clip> clips = wire.clips();
		int held = clips.size() - 1;
		Vec end = clips.get(held).spot();
		List<Vec> curve = ClippedCurve.points(wire.from(), clips.subList(0, held), end, ground);
		Vec anchor = held == 0 ? wire.from() : clips.get(held - 1).spot();
		// Every span ends exactly on its anchor, so the last span starts at the last time the curve passes it.
		int split = Math.max(curve.lastIndexOf(anchor), 0);
		Vec previous = curve.size() > 1 ? curve.get(curve.size() - 2) : wire.from();
		List<Vec> dashed = new ArrayList<>(curve.subList(split, curve.size()));
		dashed.addAll(LooseTail.of(previous, end, ground).points());
		return new WireTrace(curve.subList(0, split + 1), dashed);
	}
}
