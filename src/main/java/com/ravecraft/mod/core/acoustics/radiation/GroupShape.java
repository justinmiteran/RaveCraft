package com.ravecraft.mod.core.acoustics.radiation;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * The shape of a group of speakers of one model, seen from its first speaker (the anchor): where each speaker stands
 * and where it faces, in the anchor's frame. Two groups of the same shape radiate alike whatever their place and facing,
 * so a shape is the key of their pattern.
 *
 * @param kind the model of every speaker
 * @param members the speakers, sorted by (up, front, right)
 */
public record GroupShape(SpeakerKind kind, List<Member> members) {
	private static final int QUARTER_TURNS = 4;
	private static final double QUARTER_TURN_DEG = 90;
	private static final double HALF = 0.5;
	private static final Comparator<Member> ORDER = Comparator.comparingInt(Member::up)
		.thenComparingInt(Member::front)
		.thenComparingInt(Member::right);

	/** Copies the list. */
	public GroupShape {
		members = List.copyOf(members);
	}

	/**
	 * A speaker of the group, in the anchor's frame.
	 *
	 * @param right how many blocks right of the anchor it stands
	 * @param up how many blocks above the anchor it stands
	 * @param front how many blocks in front of the anchor it stands
	 * @param turns its quarter turns clockwise from the anchor's facing, 0 to 3
	 * @param tiltDeg how far it aims down, in degrees
	 */
	public record Member(int right, int up, int front, int turns, int tiltDeg) {
		/**
		 * An untilted speaker.
		 *
		 * @param right how many blocks right of the anchor it stands
		 * @param up how many blocks above the anchor it stands
		 * @param front how many blocks in front of the anchor it stands
		 * @param turns its quarter turns clockwise from the anchor's facing, 0 to 3
		 */
		public Member(int right, int up, int front, int turns) {
			this(right, up, front, turns, 0);
		}
	}

	/**
	 * A speaker and its horizontal facing.
	 *
	 * @param pos where it stands
	 * @param stepX the x step of its facing
	 * @param stepZ the z step of its facing
	 * @param tiltDeg how far it aims down, in degrees
	 */
	public record Oriented(DevicePos pos, int stepX, int stepZ, int tiltDeg) {
		/**
		 * An untilted speaker.
		 *
		 * @param pos where it stands
		 * @param stepX the x step of its facing
		 * @param stepZ the z step of its facing
		 */
		public Oriented(DevicePos pos, int stepX, int stepZ) {
			this(pos, stepX, stepZ, 0);
		}
	}

	/**
	 * The shape of a group.
	 *
	 * @param kind the model of every speaker
	 * @param speakers the speakers, the anchor first; never empty
	 * @return its shape
	 */
	public static GroupShape of(SpeakerKind kind, List<Oriented> speakers) {
		Oriented anchor = speakers.getFirst();
		List<Member> members = new ArrayList<>();
		for (Oriented speaker : speakers) {
			members.add(member(anchor, speaker));
		}
		members.sort(ORDER);
		return new GroupShape(kind, members);
	}

	/**
	 * Whether one speaker's own pattern is enough: it stands alone and level.
	 *
	 * @return {@code true} for a single untilted speaker
	 */
	public boolean plain() {
		return members.size() == 1 && members.getFirst().tiltDeg() == 0;
	}

	/** {@code speaker} in the frame of {@code anchor}: front = (stepX, stepZ), right = (−stepZ, stepX). */
	private static Member member(Oriented anchor, Oriented speaker) {
		int dx = speaker.pos().x() - anchor.pos().x();
		int dz = speaker.pos().z() - anchor.pos().z();
		int right = -dx * anchor.stepZ() + dz * anchor.stepX();
		int front = dx * anchor.stepX() + dz * anchor.stepZ();
		int facingRight = -speaker.stepX() * anchor.stepZ() + speaker.stepZ() * anchor.stepX();
		int facingFront = speaker.stepX() * anchor.stepX() + speaker.stepZ() * anchor.stepZ();
		return new Member(right, speaker.pos().y() - anchor.pos().y(), front, turns(facingRight, facingFront),
				speaker.tiltDeg());
	}

	/** The quarter turns clockwise that bring the front (0, 1) to (right, front). */
	private static int turns(int right, int front) {
		if (front > 0) {
			return 0;
		}
		if (right > 0) {
			return 1;
		}
		return front < 0 ? 2 : QUARTER_TURNS - 1;
	}

	/**
	 * The group as one cabinet: the drivers of every speaker, turned and moved to where it stands, in a box around them
	 * all.
	 *
	 * @param single the cabinet of one speaker
	 * @return the cabinet of the group
	 */
	public Cabinet cabinet(Cabinet single) {
		double centreRight = centre(Member::right);
		double centreUp = centre(Member::up);
		double centreFront = centre(Member::front);
		List<Driver> drivers = new ArrayList<>();
		for (Member member : members) {
			for (Driver driver : single.drivers()) {
				drivers.add(placed(driver, member, member.right() - centreRight, member.up() - centreUp,
						member.front() - centreFront));
			}
		}
		return new Cabinet(span(Member::right) - 1 + single.width(), span(Member::up) - 1 + single.height(),
				span(Member::front) - 1 + single.depth(), drivers);
	}

	/**
	 * Every speaker of the group as its own cabinet, turned as it stands but at its own centre.
	 *
	 * @param single the cabinet of one speaker
	 * @return one cabinet per member, in the order of {@link #members()}
	 */
	public List<Cabinet> members(Cabinet single) {
		List<Cabinet> cabinets = new ArrayList<>();
		for (Member member : members) {
			List<Driver> drivers = single.drivers().stream().map(driver -> placed(driver, member, 0, 0, 0)).toList();
			cabinets.add(new Cabinet(single.width(), single.height(), single.depth(), drivers));
		}
		return cabinets;
	}

	/**
	 * {@code driver} tilted down about the member's centre, then turned as {@code member}, then moved by the given
	 * offset, in metres. The tilt moves the driver as well as its aim, so a column of drivers beams where it points.
	 */
	private static Driver placed(Driver driver, Member member, double right, double up, double front) {
		double tilt = Math.toRadians(member.tiltDeg());
		double u = driver.up() * Math.cos(tilt) - driver.front() * Math.sin(tilt);
		double f = driver.up() * Math.sin(tilt) + driver.front() * Math.cos(tilt);
		double r = driver.right();
		for (int i = 0; i < member.turns(); i++) {
			double turned = f;
			f = -r;
			r = turned;
		}
		return new Driver(driver.azimuthDeg() + QUARTER_TURN_DEG * member.turns(), driver.elevationDeg() - member.tiltDeg(),
				r + right, u + up, f + front, driver.radius(), driver.lowHz(), driver.highHz());
	}

	private int min(ToIntFunction<Member> axis) {
		return members.stream().mapToInt(axis).min().orElse(0);
	}

	private int max(ToIntFunction<Member> axis) {
		return members.stream().mapToInt(axis).max().orElse(0);
	}

	private double centre(ToIntFunction<Member> axis) {
		return (min(axis) + max(axis)) * HALF;
	}

	private int span(ToIntFunction<Member> axis) {
		return max(axis) - min(axis) + 1;
	}
}
