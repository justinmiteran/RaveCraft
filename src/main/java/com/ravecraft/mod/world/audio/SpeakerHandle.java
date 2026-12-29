package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A live view of a speaker wherever it is hosted, resolved from its id by {@link SpeakerHosts#handle}. */
public interface SpeakerHandle {
	/**
	 * The speaker's id.
	 *
	 * @return the id
	 */
	UUID id();

	/**
	 * The level its host is in.
	 *
	 * @return the level
	 */
	ServerLevel level();

	/**
	 * Where it lives.
	 *
	 * @return the host
	 */
	SpeakerHost host();

	/**
	 * Its data, read where it lives.
	 *
	 * @return the data
	 */
	SpeakerData data();

	/**
	 * Writes the data where it lives, then marks the speaker's open screens dirty.
	 *
	 * @param data the new data
	 */
	void setData(SpeakerData data);

	/**
	 * Its queue, read where it lives.
	 *
	 * @return the queue
	 */
	default SpeakerQueue queue() {
		return data().queue();
	}

	/**
	 * Writes its queue where it lives; its open screens are marked dirty.
	 *
	 * @param queue the new queue
	 */
	default void setQueue(SpeakerQueue queue) {
		setData(data().withQueue(queue));
	}

	/**
	 * Which kind of speaker it is, which picks its acoustic profile: from its block, or from its item.
	 *
	 * @return the speaker kind, empty for a media player
	 */
	Optional<SpeakerKind> kind();

	/**
	 * Whether it is switched on.
	 *
	 * @return true when switched on
	 */
	default boolean powered() {
		return data().settings().powered();
	}

	/**
	 * Where the sound comes from: block centre, carrier eyes (in hand) or chest, entity position.
	 *
	 * @return the position of the sound
	 */
	Vec3 position();

	/**
	 * Whether {@code player} is close enough to the speaker to control it.
	 *
	 * @param player the player
	 * @return true when the player may control it
	 */
	boolean canControl(ServerPlayer player);

	/**
	 * Players who should hear it: chunk trackers (block) or entity trackers plus the carrier.
	 *
	 * @return the players to send to
	 */
	Collection<ServerPlayer> trackers();

	/**
	 * The speakers its sound comes out of: itself, or for a media player its loaded speakers.
	 *
	 * @return the outputs, empty for a media player without speakers
	 */
	default List<SpeakerOutput> outputs() {
		Optional<BlockPos> block = host() instanceof SpeakerHost.Block placed ? Optional.of(placed.pos()) : Optional.empty();
		return kind().map(kind -> List.of(new SpeakerOutput(position(), block, kind, OutputChannel.BOTH, 0, 0,
				List.of(), ProcessorBand.NONE, Facing4.NORTH))).orElse(List.of());
	}

	/**
	 * How many speakers touch in the group of each of {@link #outputs()}, in the same order.
	 *
	 * @return one size per output, 1 for a speaker alone
	 */
	default List<Integer> groupSizes() {
		return outputs().stream().map(output -> 1).toList();
	}

	/**
	 * Players who should hear one of its outputs.
	 *
	 * @param output one of {@link #outputs()}
	 * @return the players to send to
	 */
	default Collection<ServerPlayer> trackers(SpeakerOutput output) {
		return trackers();
	}
}
