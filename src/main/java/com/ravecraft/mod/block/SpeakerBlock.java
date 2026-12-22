package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A standalone speaker: a source that plays its own queue through itself, with the acoustics of its kind. */
public abstract class SpeakerBlock extends AudioSourceBlock {
	/** Fabric colour of an undyed speaker (charcoal black), also the item model's default tint. */
	public static final int DEFAULT_COLOR = 0x3C3C44;

	private final SpeakerKind kind;

	/**
	 * A speaker of {@code kind}, unpowered and facing north by default, outlined by {@code north} when it faces north.
	 *
	 * @param properties the block's properties
	 * @param kind its kind
	 * @param north its outline facing north
	 */
	protected SpeakerBlock(BlockBehaviour.Properties properties, SpeakerKind kind, VoxelShape north) {
		super(properties, north, _ -> false);
		this.kind = kind;
	}

	/**
	 * The kind of speaker, which picks its acoustic profile.
	 *
	 * @return the speaker kind
	 */
	public SpeakerKind kind() {
		return kind;
	}
}
