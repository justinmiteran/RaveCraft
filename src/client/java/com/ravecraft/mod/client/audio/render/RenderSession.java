package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.client.audio.ClientSpeakerHosts;
import com.ravecraft.mod.core.acoustics.SpeakerAxis;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.VirtualPacer;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Oriented;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups;
import com.ravecraft.mod.core.audio.stream.BlockRing;
import com.ravecraft.mod.core.audio.stream.GroupMatcher;
import com.ravecraft.mod.core.audio.stream.GroupMatcher.Numbered;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import com.ravecraft.mod.core.audio.stream.OutputMatcher.Place;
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
	/** From a block's corner to its centre. */
	private static final double HALF = 0.5;

	final int sessionId;
	final UUID speakerId;
	final StreamPlayout playout;
	final BooleanSupplier alive;
	/** Audio thread only: the session's last blocks, and its clock while no output has a source. */
	final BlockRing ring;
	final VirtualPacer pacer;
	/** Written on the client thread, read on the audio thread: the outputs by number. */
	private final Map<Integer, RenderOutput> outputs = new ConcurrentHashMap<>();
	/** Client thread only: the outputs notice last matched, and its groups with their numbers. */
	private @Nullable StreamOutputsPayload told;
	private List<Heard> groups = List.of();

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
	 * its own single output; a media player sounds from its linked speakers, one output per group of them. An output is silent (volume 0) while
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
		forget();
		outputs.keySet().removeIf(n -> n != 0);
		RenderOutput output = outputs.get(0);
		if (output == null || output.leaving) {
			output = new RenderOutput(new OutputKey(sessionId, 0));
			outputs.put(0, output);
		}
		output.alone = true;
		output.group(List.of(), null);
		Vec3 at = ClientSpeakerHosts.position(speakerId, level);
		SpeakerAxis pointing = at == null ? null : axisOf(host, level);
		if (at == null || pointing == null) {
			output.mute();
			return;
		}
		output.place(at, kind, pointing, volumeOf(host), host.powered());
	}

	/**
	 * A media player: one output per group of the speakers last told, numbered so that a group in place keeps its
	 * number. The outputs of groups that went away stay where they were while they fade out, then leave.
	 */
	private void refreshPlayer(SpeakerHostPayload host, ClientLevel level) {
		StreamOutputsPayload now = ClientStreamOutputs.get(speakerId).orElse(null);
		if (now == null) {
			forget();
			outputs.clear();
			return;
		}
		if (now != told) {
			renumber(now);
		}
		outputs.values().removeIf(output -> output.gone);
		boolean here = level.dimension().equals(now.dimension());
		for (Heard heard : groups) {
			RenderOutput output = outputs.get(heard.numbered().output());
			if (output != null && !output.leaving) {
				output.alone = groups.size() == 1;
				placeLinked(output, heard, here ? level : null, host);
			}
		}
	}

	/** Forgets the notice last matched and its groups. */
	private void forget() {
		told = null;
		groups = List.of();
	}

	/**
	 * Groups the speakers of {@code now}, numbers the groups and keeps one output per number. A group that replaces
	 * others crossfades with them: it fades in while their outputs, marked leaving, fade out.
	 */
	private void renumber(StreamOutputsPayload now) {
		List<Place> places = new ArrayList<>();
		for (StreamOutputsPayload.Output output : now.outputs()) {
			BlockPos pos = output.pos();
			places.add(new Place(new DevicePos(pos.getX(), pos.getY(), pos.getZ()), output.kind()));
		}
		List<Numbered> before = groups.stream().map(Heard::numbered).toList();
		GroupMatcher.Result result = GroupMatcher.match(before, SpeakerGroups.of(places));
		told = now;
		List<Heard> heard = new ArrayList<>();
		Set<Integer> numbers = new HashSet<>();
		for (Numbered group : result.now()) {
			heard.add(Heard.of(group));
			numbers.add(group.output());
			keep(group);
		}
		groups = List.copyOf(heard);
		for (int number : result.left()) {
			RenderOutput output = outputs.get(number);
			if (output != null) {
				output.leaving = true;
			}
		}
		outputs.entrySet().removeIf(entry -> !numbers.contains(entry.getKey()) && !entry.getValue().leaving);
	}

	/** The output of {@code group}: kept, or a new one in place of none or of one still fading out. */
	private void keep(Numbered group) {
		RenderOutput output = outputs.get(group.output());
		if (output == null || output.leaving) {
			output = new RenderOutput(new OutputKey(sessionId, group.output()));
			outputs.put(group.output(), output);
		}
		if (group.crossfade()) {
			output.fadeInMs = RenderOutput.CROSSFADE_MS;
		}
	}

	/**
	 * A group of linked speakers: silent unless {@code level} has that speaker's model at each of its places. It
	 * plays from the group's centre, pointing where its anchor faces.
	 */
	private static void placeLinked(RenderOutput output, Heard heard, @Nullable ClientLevel level,
			SpeakerHostPayload host) {
		if (level == null) {
			output.mute();
			return;
		}
		List<Place> members = heard.numbered().group().members();
		List<Oriented> oriented = new ArrayList<>(members.size());
		for (Place member : members) {
			Direction facing = facingOf(level, member);
			if (facing == null) {
				output.mute();
				return;
			}
			oriented.add(new Oriented(member.pos(), facing.getStepX(), facing.getStepZ()));
		}
		SpeakerKind kind = heard.numbered().group().kind();
		Oriented anchor = oriented.getFirst();
		output.group(heard.blocks(), oriented.size() == 1 ? null : GroupShape.of(kind, oriented));
		output.place(heard.centre(), kind, SpeakerAxis.block(anchor.stepX(), anchor.stepZ()), volumeOf(host),
				host.powered());
	}

	/** Where the linked speaker at {@code place} faces, or null when {@code level} has not that model there. */
	private static @Nullable Direction facingOf(ClientLevel level, Place place) {
		DevicePos pos = place.pos();
		BlockState state = level.getBlockState(new BlockPos(pos.x(), pos.y(), pos.z()));
		if (!(state.getBlock() instanceof LinkedSpeakerBlock speaker) || speaker.kind() != place.kind()) {
			return null;
		}
		return state.getValue(LinkedSpeakerBlock.FACING);
	}

	/**
	 * A numbered group, with what its output is placed from each tick, computed once per notice.
	 *
	 * @param numbered the group and its number
	 * @param centre the centre of the group's box
	 * @param blocks the centres of its member blocks
	 */
	private record Heard(Numbered numbered, Vec3 centre, List<Vec> blocks) {
		static Heard of(Numbered numbered) {
			Vec centre = numbered.group().centre();
			List<Vec> blocks = new ArrayList<>();
			for (Place member : numbered.group().members()) {
				DevicePos pos = member.pos();
				blocks.add(new Vec(pos.x() + HALF, pos.y() + HALF, pos.z() + HALF));
			}
			return new Heard(numbered, new Vec3(centre.x(), centre.y(), centre.z()), List.copyOf(blocks));
		}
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
