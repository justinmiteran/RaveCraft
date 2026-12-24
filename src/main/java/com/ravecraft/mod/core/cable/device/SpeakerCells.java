package com.ravecraft.mod.core.cable.device;

import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;

/** The blocks a speaker fills, and the centre of its cabinet. */
public final class SpeakerCells {
	private static final double HALF = 0.5;

	private SpeakerCells() {
	}

	/**
	 * The blocks a speaker fills. A wide one also fills the block on the right of its main one, seen from the front.
	 *
	 * @param kind the kind of speaker
	 * @param pos its main block
	 * @param facing where its front looks
	 * @return its blocks, the main one first
	 */
	public static List<DevicePos> of(SpeakerKind kind, DevicePos pos, Facing4 facing) {
		return kind.isWide() ? List.of(pos, new DevicePos(pos.x() + facing.rightX(), pos.y(), pos.z() + facing.rightZ()))
				: List.of(pos);
	}

	/**
	 * The centre of a speaker's cabinet, where its sound comes from: the middle of its blocks, raised by its kind's
	 * {@link SpeakerKind#centreLift()}.
	 *
	 * @param kind the kind of speaker
	 * @param pos its main block
	 * @param facing where its front looks
	 * @return the centre, in blocks
	 */
	public static Vec centre(SpeakerKind kind, DevicePos pos, Facing4 facing) {
		double right = kind.isWide() ? HALF : 0;
		return new Vec(pos.x() + HALF + right * facing.rightX(), pos.y() + HALF + kind.centreLift(),
				pos.z() + HALF + right * facing.rightZ());
	}
}
