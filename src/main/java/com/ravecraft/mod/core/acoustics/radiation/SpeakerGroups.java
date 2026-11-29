package com.ravecraft.mod.core.acoustics.radiation;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.audio.stream.OutputMatcher.Place;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Splits the speakers of a player into groups: speakers of the same model that touch by a face, within a box of at most
 * {@link #MAX_SIDE} blocks per side. A group is heard as one bigger speaker.
 */
public final class SpeakerGroups {
	/** The most blocks a group spans along any axis. */
	public static final int MAX_SIDE = 8;

	private static final Comparator<Place> ORDER = Comparator
		.comparingInt((Place p) -> p.pos().y())
		.thenComparingInt(p -> p.pos().z())
		.thenComparingInt(p -> p.pos().x());
	/** Face neighbours, in the order tried: -y, +y, -z, +z, -x, +x. */
	private static final int[][] STEPS = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
	private static final double HALF = 0.5;

	private SpeakerGroups() {
	}

	/**
	 * Speakers heard as one.
	 *
	 * @param members the speakers, ordered by (y, z, x); never empty
	 */
	public record Group(List<Place> members) {
		/**
		 * The model of every member.
		 *
		 * @return the model
		 */
		public SpeakerKind kind() {
			return anchor().kind();
		}

		/**
		 * The number of speakers.
		 *
		 * @return the count
		 */
		public int count() {
			return members.size();
		}

		/**
		 * The first member.
		 *
		 * @return the member lowest by (y, z, x)
		 */
		public Place anchor() {
			return members.get(0);
		}

		/**
		 * The centre of the box enclosing the member blocks.
		 *
		 * @return the centre, in blocks
		 */
		public Vec centre() {
			Box box = new Box(members.get(0).pos());
			for (Place member : members) {
				box = box.with(member.pos());
			}
			return new Vec((box.min[0] + box.max[0] + 1) * HALF, (box.min[1] + box.max[1] + 1) * HALF,
				(box.min[2] + box.max[2] + 1) * HALF);
		}

		/**
		 * The distance from a point to the nearest member.
		 *
		 * @param ear the point, in blocks
		 * @return the distance to the centre of the nearest member block
		 */
		public double nearest(Vec ear) {
			double best = Double.MAX_VALUE;
			for (Place member : members) {
				DevicePos p = member.pos();
				double dx = p.x() + HALF - ear.x();
				double dy = p.y() + HALF - ear.y();
				double dz = p.z() + HALF - ear.z();
				best = Math.min(best, Math.sqrt(dx * dx + dy * dy + dz * dz));
			}
			return best;
		}
	}

	/** The enclosing box of some blocks, never mutated. */
	private record Box(int[] min, int[] max) {
		Box(DevicePos p) {
			this(new int[] {p.x(), p.y(), p.z()}, new int[] {p.x(), p.y(), p.z()});
		}

		Box with(DevicePos p) {
			int[] c = {p.x(), p.y(), p.z()};
			int[] lo = min.clone();
			int[] hi = max.clone();
			for (int i = 0; i < c.length; i++) {
				lo[i] = Math.min(lo[i], c[i]);
				hi[i] = Math.max(hi[i], c[i]);
			}
			return new Box(lo, hi);
		}

		boolean fits() {
			for (int i = 0; i < min.length; i++) {
				if (max[i] - min[i] + 1 > MAX_SIDE) {
					return false;
				}
			}
			return true;
		}
	}

	/**
	 * Splits the speakers into groups.
	 *
	 * @param places the speakers, in any order
	 * @return the groups, ordered by anchor, each with its members ordered by (y, z, x)
	 */
	public static List<Group> of(List<Place> places) {
		List<Place> sorted = new ArrayList<>(places);
		sorted.sort(ORDER);
		Map<DevicePos, Place> byPos = new HashMap<>();
		for (Place place : sorted) {
			byPos.put(place.pos(), place);
		}
		Map<DevicePos, Boolean> taken = new HashMap<>();
		List<Group> groups = new ArrayList<>();
		for (Place seed : sorted) {
			if (taken.putIfAbsent(seed.pos(), Boolean.TRUE) == null) {
				groups.add(grow(seed, byPos, taken));
			}
		}
		return groups;
	}

	/**
	 * The size of the group of each speaker.
	 *
	 * @param places the speakers, in the order wanted
	 * @return for each speaker, in the same order, the number of speakers in its group
	 */
	public static List<Integer> sizes(List<Place> places) {
		Map<Place, Integer> sizeOf = new HashMap<>();
		for (Group group : of(places)) {
			for (Place member : group.members()) {
				sizeOf.put(member, group.count());
			}
		}
		return places.stream().map(sizeOf::get).toList();
	}

	/** Grows the group of {@code seed} by breadth-first search, refusing blocks that would overflow the box. */
	private static Group grow(Place seed, Map<DevicePos, Place> byPos, Map<DevicePos, Boolean> taken) {
		List<Place> members = new ArrayList<>();
		Deque<Place> queue = new ArrayDeque<>();
		Box box = new Box(seed.pos());
		queue.add(seed);
		while (!queue.isEmpty()) {
			Place current = queue.poll();
			members.add(current);
			for (int[] step : STEPS) {
				Place next = neighbour(current, step, byPos, taken);
				Box grown = next == null ? box : box.with(next.pos());
				if (next != null && grown.fits()) {
					taken.put(next.pos(), Boolean.TRUE);
					box = grown;
					queue.add(next);
				}
			}
		}
		members.sort(ORDER);
		return new Group(List.copyOf(members));
	}

	private static Place neighbour(Place from, int[] step, Map<DevicePos, Place> byPos, Map<DevicePos, Boolean> taken) {
		DevicePos p = from.pos();
		DevicePos at = new DevicePos(p.x() + step[0], p.y() + step[1], p.z() + step[2]);
		Place found = byPos.get(at);
		boolean usable = found != null && found.kind() == from.kind() && !taken.containsKey(at);
		return usable ? found : null;
	}
}
