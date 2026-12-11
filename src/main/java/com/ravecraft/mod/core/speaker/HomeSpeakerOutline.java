package com.ravecraft.mod.core.speaker;

import com.ravecraft.mod.core.Pixels;
import java.util.Map;

/**
 * The outline of a home speaker facing north, in pixels: the bounding box of its block model, one per kind and wood.
 * {@code HomeSpeakerOutlineTest} checks the table against the models written by {@code tools/textures/home_speakers.py}.
 *
 * @param minX west edge
 * @param minY bottom
 * @param minZ north edge, the front
 * @param maxX east edge
 * @param maxY top
 * @param maxZ south edge, the back
 */
public record HomeSpeakerOutline(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
	private static final Map<String, HomeSpeakerOutline> BY_ID = Map.ofEntries(
			Map.entry("oak_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 11, 13)),
			Map.entry("spruce_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 12, 13)),
			Map.entry("birch_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.9, 12, 12, 12.5)),
			Map.entry("jungle_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 10, 13)),
			Map.entry("acacia_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 12, 13)),
			Map.entry("dark_oak_bookshelf_speaker", new HomeSpeakerOutline(3.5, 0, 3.4, 12.5, 13, 13.5)),
			Map.entry("mangrove_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 11, 13)),
			Map.entry("cherry_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 11, 13)),
			Map.entry("pale_oak_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 13, 13)),
			Map.entry("bamboo_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 11, 13)),
			Map.entry("crimson_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 11, 13)),
			Map.entry("warped_bookshelf_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 11, 13)),
			Map.entry("oak_tower_speaker", new HomeSpeakerOutline(3, 0, 3.5, 13, 24, 13.5)),
			Map.entry("spruce_tower_speaker", new HomeSpeakerOutline(4, 0, 3.4, 12, 24, 13)),
			Map.entry("birch_tower_speaker", new HomeSpeakerOutline(4, 0, 3.9, 12, 23, 12.5)),
			Map.entry("jungle_tower_speaker", new HomeSpeakerOutline(3, 0, 3.5, 13, 24, 13.5)),
			Map.entry("acacia_tower_speaker", new HomeSpeakerOutline(3, 0, 3.5, 13, 24, 13.5)),
			Map.entry("dark_oak_tower_speaker", new HomeSpeakerOutline(3, 0, 3.5, 13, 25, 13.5)),
			Map.entry("mangrove_tower_speaker", new HomeSpeakerOutline(3, 0, 3.5, 13, 24, 13.5)),
			Map.entry("cherry_tower_speaker", new HomeSpeakerOutline(4, 0, 3.9, 12, 25, 12.5)),
			Map.entry("pale_oak_tower_speaker", new HomeSpeakerOutline(3, 0, 3.5, 13, 24, 13.5)),
			Map.entry("bamboo_tower_speaker", new HomeSpeakerOutline(3, 0, 3.5, 13, 24, 13.5)),
			Map.entry("crimson_tower_speaker", new HomeSpeakerOutline(3, 0, 3, 13, 24, 14)),
			Map.entry("warped_tower_speaker", new HomeSpeakerOutline(3, 0, 3.5, 13, 24, 13.5)),
			Map.entry("oak_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 12, 14.5)),
			Map.entry("spruce_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 13, 14.5)),
			Map.entry("birch_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 13, 14.5)),
			Map.entry("jungle_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 12, 14.5)),
			Map.entry("acacia_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 12, 14.5)),
			Map.entry("dark_oak_home_sub", new HomeSpeakerOutline(1.5, 0, 1.9, 14.5, 13, 15)),
			Map.entry("mangrove_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 12, 14.5)),
			Map.entry("cherry_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 13, 14.5)),
			Map.entry("pale_oak_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 12, 14.5)),
			Map.entry("bamboo_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 12, 14.5)),
			Map.entry("crimson_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 12, 14.5)),
			Map.entry("warped_home_sub", new HomeSpeakerOutline(2, 0, 1.9, 14, 12, 14.5)));

	/**
	 * The outline of the home speaker of a kind and a wood.
	 *
	 * @param kind a home speaker kind
	 * @param wood the wood of its cabinet
	 * @return its outline facing north
	 * @throws IllegalArgumentException if the kind is not a home speaker
	 */
	public static HomeSpeakerOutline of(SpeakerKind kind, HomeSpeakerWood wood) {
		HomeSpeakerOutline outline = BY_ID.get(wood.blockId(kind));
		if (outline == null) {
			throw new IllegalArgumentException("No outline for the " + wood + " " + kind);
		}
		return outline;
	}

	/**
	 * The part of a tower in its lower block.
	 *
	 * @return this outline cut at the top of the block
	 */
	public HomeSpeakerOutline lowerHalf() {
		return new HomeSpeakerOutline(minX, minY, minZ, maxX, Math.min(maxY, Pixels.PER_BLOCK), maxZ);
	}

	/**
	 * The part of a tower in its upper block, in that block's pixels; a tower taller than two blocks is cut.
	 *
	 * @return this outline above the lower block, shifted down one block
	 */
	public HomeSpeakerOutline upperHalf() {
		return new HomeSpeakerOutline(minX, 0, minZ, maxX, Math.clamp(maxY - Pixels.PER_BLOCK, 0, Pixels.PER_BLOCK),
				maxZ);
	}
}
