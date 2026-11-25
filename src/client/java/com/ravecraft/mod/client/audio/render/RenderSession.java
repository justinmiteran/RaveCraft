package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.client.audio.ClientSpeakerHosts;
import com.ravecraft.mod.core.acoustics.SpeakerAxis;
import com.ravecraft.mod.core.acoustics.VirtualPacer;
import com.ravecraft.mod.core.audio.stream.BlockRing;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import com.ravecraft.mod.core.audio.stream.OutputMatcher;
import com.ravecraft.mod.core.audio.stream.OutputMatcher.Place;
import com.ravecraft.mod.core.audio.stream.OutputMatcher.Placed;
import com.ravecraft.mod.core.audio.stream.StreamFormat;
import com.ravecraft.mod.core.audio.stream.StreamPlayout;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.SpeakerSettings;
import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One session as the renderer sees it: its playout, read once per block into a ring every output plays from, and its
 * outputs, refreshed each client tick from its host ({@link ClientSpeakerHosts}) and, for a media player, from the
 * speakers the server told ({@link ClientStreamOutputs}).
 */
final class RenderSession {
	final int sessionId;
	final UUID speakerId;
	final StreamPlayout playout;
	final BooleanSupplier alive;
	/** Audio thread only: the session's last blocks, and its clock while no output has a source. */
	final BlockRing ring;
	final VirtualPacer pacer;
	/** Written on the client thread, read on the audio thread: the outputs by number. */
	private final Map<Integer, RenderOutput> outputs = new ConcurrentHashMap<>();
	/** Client thread only: the outputs notice last matched, and the speakers it numbered. */
	private @Nullable StreamOutputsPayload told;
	private List<Placed> placed = List.of();

	RenderSession(int sessionId, UUID speakerId, StreamPlayout playout, BooleanSupplier alive, long nowMs) {
		this.sessionId = sessionId;
		this.speakerId = speakerId;
		this.playout = playout;
		this.alive = alive;
		this.ring = new BlockRing(playout::nextBlock);
		this.pacer = new VirtualPacer(nowMs, StreamFormat.FRAMES_PER_CHUNK * StreamFormat.FRAME_MS);
	}

	/**
	 * Its outputs, live.
	 *
	 * @return the outputs
	 */
	Collection<RenderOutput> outputs() {
		return outputs.values();
	}

	/**
	 * Output {@code output}, if it still is one.
	 *
	 * @param output its number
	 * @return the output, or null
	 */
	@Nullable RenderOutput output(int output) {
		return outputs.get(output);
	}

	/**
	 * Client thread: copies where each output is and the speaker's volume and power for the audio thread. A speaker is
	 * its own single output; a media player sounds from its linked speakers. An output is silent (volume 0) while
	 * its host is unknown or not here (another dimension, entity not loaded, block no longer a speaker).
	 *
	 * @param level the client's level, or null
	 */
	void refresh(@Nullable ClientLevel level) {
		Optional<SpeakerHostPayload> found = ClientSpeakerHosts.get(speakerId);
		if (found.isEmpty() || level == null) {
			outputs.values().forEach(RenderOutput::mute);
			return;
		}
		SpeakerHostPayload host = found.get();
		if (host.kind().isPresent()) {
			refreshSpeaker(host, host.kind().get(), level);
		} else {
			refreshPlayer(host, level);
		}
	}

	/** A speaker: one output, 0, at the host. */
	private void refreshSpeaker(SpeakerHostPayload host, SpeakerKind kind, ClientLevel level) {
		told = null;
		placed = List.of();
		outputs.keySet().removeIf(n -> n != 0);
		RenderOutput output = outputs.computeIfAbsent(0, n -> new RenderOutput(new OutputKey(sessionId, n)));
		output.alone = true;
		Vec3 at = ClientSpeakerHosts.position(speakerId, level);
		SpeakerAxis pointing = at == null ? null : axisOf(host, level);
		if (at == null || pointing == null) {
			output.mute();
			return;
		}
		output.place(at, kind, pointing, volumeOf(host), host.powered());
	}

	/** A media player: one output per speaker last told, numbered so that a speaker in place keeps its number. */
	private void refreshPlayer(SpeakerHostPayload host, ClientLevel level) {
		StreamOutputsPayload now = ClientStreamOutputs.get(speakerId).orElse(null);
		if (now == null) {
			told = null;
			placed = List.of();
			outputs.clear();
			return;
		}
		if (now != told) {
			renumber(now);
		}
		boolean here = level.dimension().equals(now.dimension());
		for (Placed speaker : placed) {
			RenderOutput output = outputs.get(speaker.output());
			if (output != null) {
				output.alone = placed.size() == 1;
				placeLinked(output, speaker.place(), here ? level : null, host);
			}
		}
	}

	/** Numbers the speakers of {@code now} and keeps one output per number. */
	private void renumber(StreamOutputsPayload now) {
		List<Place> places = new ArrayList<>();
		for (StreamOutputsPayload.Output output : now.outputs()) {
			BlockPos pos = output.pos();
			places.add(new Place(new DevicePos(pos.getX(), pos.getY(), pos.getZ()), output.kind()));
		}
		placed = OutputMatcher.match(placed, places);
		told = now;
		Set<Integer> numbers = new HashSet<>();
		for (Placed speaker : placed) {
			numbers.add(speaker.output());
			outputs.computeIfAbsent(speaker.output(), n -> new RenderOutput(new OutputKey(sessionId, n)));
		}
		outputs.keySet().retainAll(numbers);
	}

	/** A linked speaker at {@code place}: silent unless {@code level} has that speaker's model there. */
	private static void placeLinked(RenderOutput output, Place place, @Nullable ClientLevel level,
			SpeakerHostPayload host) {
		DevicePos pos = place.pos();
		BlockPos block = new BlockPos(pos.x(), pos.y(), pos.z());
		BlockState state = level == null ? null : level.getBlockState(block);
		if (state == null || !(state.getBlock() instanceof LinkedSpeakerBlock speaker) || speaker.kind() != place.kind()) {
			output.mute();
			return;
		}
		Direction facing = state.getValue(LinkedSpeakerBlock.FACING);
		output.place(Vec3.atCenterOf(block), place.kind(), SpeakerAxis.block(facing.getStepX(), facing.getStepZ()),
				volumeOf(host), host.powered());
	}

	private static double volumeOf(SpeakerHostPayload host) {
		return host.volume() / (double) SpeakerSettings.MAX_VOLUME;
	}

	/**
	 * The way {@code host} points: a block along its facing, a carrier along its look or behind its body, the
	 * ground every way. Null when its block is no longer a speaker.
	 */
	private static @Nullable SpeakerAxis axisOf(SpeakerHostPayload host, ClientLevel level) {
		if (host.block().isPresent()) {
			BlockState state = level.getBlockState(host.block().get());
			if (!(state.getBlock() instanceof SpeakerBlock)) {
				return null;
			}
			Direction facing = state.getValue(SpeakerBlock.FACING);
			return SpeakerAxis.block(facing.getStepX(), facing.getStepZ());
		}
		Entity entity = level.getEntity(host.entityId());
		if (host.place().isPresent() && entity instanceof LivingEntity carrier) {
			return SpeakerAxis.carried(host.place().get(), carrier.getYRot(), carrier.yBodyRot);
		}
		return SpeakerAxis.GROUND;
	}
}
