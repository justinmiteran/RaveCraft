package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import net.minecraft.world.phys.Vec3;

/** A placed speaker that plays what its cables bring. */
public interface LinkedSpeaker {
	/**
	 * The kind of speaker, read from its block.
	 *
	 * @return the speaker kind
	 */
	SpeakerKind kind();

	/**
	 * Where its sound comes from.
	 *
	 * @return the centre of its cabinet
	 */
	Vec3 soundCentre();
}
