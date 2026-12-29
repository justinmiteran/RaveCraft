package com.ravecraft.mod.core.acoustics.radiation;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SpeakerCells;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Splits the speakers of a player into groups: speakers of the same model and channel that touch by a face of any of their
 * blocks, within a box of at most {@link #MAX_SIDE} blocks per side. A group is heard as one bigger speaker.
 */
public final class SpeakerGroups {
	/** The most blocks a group spans along any axis. */
	public static final int MAX_SIDE = 8;

	private static final Comparator<SpeakerPlace> ORDER = Comparator
		.comparingInt((SpeakerPlace p) -> p.pos().y())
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
	public record Group(List<SpeakerPlace> members) {
		/**
		 * The model of every member.
		 *
		 * @return the model
		 */
		public SpeakerKind kind() {
			return anchor().kind();
		}

		/**
		 * The channel every member plays.
		 *
		 * @return the channel
		 */
		public OutputChannel channel() {
			return anchor().channel();
		}

		/**
		 * The gain every member plays at.
		 *
		 * @return the gain, in decibels
		 */
		public double gainDb() {
			return anchor().gainDb();
		}

		/**
		 * The overload every member plays at.
		 *
		 * @return the drive, 0 when not overloaded
		 */
		public double drive() {
			return anchor().drive();
		}

		/**
		 * What the system processors let through to every member.
		 *
		 * @return the band
		 */
		public ProcessorBand band() {
			return anchor().band();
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
		public SpeakerPlace anchor() {
			return members.get(0);
		}

		/**
		 * The paths through mixer tables its members play, the same for all of them.
		 *
		 * @return the paths, empty when no table is crossed
		 */
		public List<RoutedPath> paths() {
			return anchor().paths();
		}

		/**
		 * The centre of the box enclosing the member blocks, raised by the model's {@link SpeakerKind#centreLift()}.
		 *
		 * @return the centre, in blocks
		 */
		public Vec centre() {
			Box box = new Box(anchor().pos());
			for (SpeakerPlace member : members) {
				box = box.with(member);
			}
			return new Vec((box.minX + box.maxX + 1) * HALF, (box.minY + box.maxY + 1) * HALF + kind().centreLift(),
				(box.minZ + box.maxZ + 1) * HALF);
		}

		/**
		 * The distance from a point to the nearest member.
		 *
		 * @param ear the point, in blocks
		 * @return the distance to the sound centre of the nearest member
		 */
		public double nearest(Vec ear) {
			double best = Double.MAX_VALUE;
			for (SpeakerPlace member : members) {
				best = Math.min(best, SpeakerCells.centre(member.kind(), member.pos(), member.facing()).distance(ear));
			}
			return best;
		}
	}

	/** The enclosing box of some blocks. */
	private record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
		Box(DevicePos p) {
			this(p.x(), p.y(), p.z(), p.x(), p.y(), p.z());
		}

		Box with(DevicePos p) {
			return new Box(Math.min(minX, p.x()), Math.min(minY, p.y()), Math.min(minZ, p.z()),
				Math.max(maxX, p.x()), Math.max(maxY, p.y()), Math.max(maxZ, p.z()));
		}

		/** This box grown around every block of a speaker. */
		Box with(SpeakerPlace place) {
			Box grown = this;
			for (DevicePos cell : cells(place)) {
				grown = grown.with(cell);
			}
			return grown;
		}

		boolean fits() {
			return maxX - minX < MAX_SIDE && maxY - minY < MAX_SIDE && maxZ - minZ < MAX_SIDE;
		}
	}

	/**
	 * Splits the speakers into groups.
	 *
	 * @param places the speakers, in any order
	 * @return the groups, ordered by anchor, each with its members ordered by (y, z, x)
	 */
	public static List<Group> of(List<SpeakerPlace> places) {
		List<SpeakerPlace> sorted = new ArrayList<>(places);
		sorted.sort(ORDER);
		Map<DevicePos, SpeakerPlace> byCell = new HashMap<>();
		for (SpeakerPlace place : sorted) {
			cells(place).forEach(cell -> byCell.put(cell, place));
		}
		Map<DevicePos, Boolean> taken = new HashMap<>();
		List<Group> groups = new ArrayList<>();
		for (SpeakerPlace seed : sorted) {
			if (taken.putIfAbsent(seed.pos(), Boolean.TRUE) == null) {
				groups.add(grow(seed, byCell, taken));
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
	public static List<Integer> sizes(List<SpeakerPlace> places) {
		Map<SpeakerPlace, Integer> sizeOf = new HashMap<>();
		for (Group group : of(places)) {
			for (SpeakerPlace member : group.members()) {
				sizeOf.put(member, group.count());
			}
		}
		return places.stream().map(sizeOf::get).toList();
	}

	/** Grows the group of {@code seed} by breadth-first search, refusing speakers that would overflow the box. */
	private static Group grow(SpeakerPlace seed, Map<DevicePos, SpeakerPlace> byCell, Map<DevicePos, Boolean> taken) {
		List<SpeakerPlace> members = new ArrayList<>();
		Deque<SpeakerPlace> queue = new ArrayDeque<>();
		Box box = new Box(seed.pos()).with(seed);
		queue.add(seed);
		while (!queue.isEmpty()) {
			SpeakerPlace current = queue.poll();
			members.add(current);
			for (DevicePos cell : cells(current)) {
				for (int[] step : STEPS) {
					box = tryAdd(neighbour(current, cell, step, byCell, taken), box, taken, queue);
				}
			}
		}
		members.sort(ORDER);
		return new Group(List.copyOf(members));
	}

	/** Takes {@code next} into the group when it exists and the grown box still fits; returns the box to keep. */
	private static Box tryAdd(SpeakerPlace next, Box box, Map<DevicePos, Boolean> taken,
			Deque<SpeakerPlace> queue) {
		if (next == null) {
			return box;
		}
		Box grown = box.with(next);
		if (!grown.fits()) {
			return box;
		}
		taken.put(next.pos(), Boolean.TRUE);
		queue.add(next);
		return grown;
	}

	/** The speaker one step away from {@code cell}, a block of {@code from}, when it may join; null otherwise. */
	private static SpeakerPlace neighbour(SpeakerPlace from, DevicePos cell, int[] step, Map<DevicePos, SpeakerPlace> byCell,
			Map<DevicePos, Boolean> taken) {
		SpeakerPlace found = byCell.get(new DevicePos(cell.x() + step[0], cell.y() + step[1], cell.z() + step[2]));
		boolean usable = found != null && playsLike(found, from) && !taken.containsKey(found.pos());
		return usable ? found : null;
	}

	private static List<DevicePos> cells(SpeakerPlace place) {
		return SpeakerCells.of(place.kind(), place.pos(), place.facing());
	}

	/** Whether two speakers play the same model, channel, gain, drive, band and paths, so they may join. */
	private static boolean playsLike(SpeakerPlace a, SpeakerPlace b) {
		return sameModel(a, b) && a.channel() == b.channel() && sameLevel(a, b) && a.paths().equals(b.paths());
	}

	/**
	 * Whether two speakers are of the same model and, when it is wide, face the same way: {@link GroupShape} places the
	 * speakers by their main block, which is off the centre of a wide one.
	 */
	private static boolean sameModel(SpeakerPlace a, SpeakerPlace b) {
		return a.kind() == b.kind() && (!a.kind().isWide() || a.facing() == b.facing());
	}

	/** Whether two speakers get the same amplifier gain and drive, through the same processor band. */
	private static boolean sameLevel(SpeakerPlace a, SpeakerPlace b) {
		return Double.compare(a.gainDb(), b.gainDb()) == 0 && Double.compare(a.drive(), b.drive()) == 0 && a.band().equals(b.band());
	}
}
