package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.speaker.CarryPlace;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Where a playing speaker is, as its listeners need it, with its kind, volume and power. Exactly one of {@code block}
 * and {@code entityId} names the host: a placed block, or the entity carrying or holding it.
 *
 * @param speakerId the speaker
 * @param dimension the dimension it is in
 * @param block the block it is placed at, or null
 * @param entityId the entity carrying it, or {@link #NO_ENTITY}
 * @param kind its kind, or null for a media player
 * @param place where a player carries it, or null
 * @param volume its volume
 * @param powered whether it is on
 */
public record SpeakerHostNotice(UUID speakerId, ResourceKey<Level> dimension, @Nullable BlockPos block, int entityId,
		@Nullable SpeakerKind kind, @Nullable CarryPlace place, int volume, boolean powered) {
	/** The entity id of a host that is no entity. */
	public static final int NO_ENTITY = -1;

	/**
	 * Keeps an immutable copy of the block.
	 *
	 * @param speakerId the speaker
	 * @param dimension the dimension it is in
	 * @param block the block it is placed at, or null
	 * @param entityId the entity carrying it, or {@link #NO_ENTITY}
	 * @param kind its kind, or null for a media player
	 * @param place where a player carries it, or null
	 * @param volume its volume
	 * @param powered whether it is on
	 */
	public SpeakerHostNotice {
		block = block == null ? null : block.immutable();
	}
}
