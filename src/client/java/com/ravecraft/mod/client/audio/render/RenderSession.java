package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.dsp.Decibels;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.audio.stream.BlockRing;
import com.ravecraft.mod.core.audio.stream.GroupMatcher.Numbered;
import com.ravecraft.mod.core.speaker.OutputKey;
import com.ravecraft.mod.core.audio.stream.OutputRenumbering;
import com.ravecraft.mod.core.audio.stream.PcmBlock;
import com.ravecraft.mod.core.audio.stream.StreamPlayout;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;

/**
 * One session as the renderer sees it: its playout, read once per block into a ring every output plays from, and its
 * outputs, refreshed each client tick from its host and, for a media player, from the speakers the server told, both
 * read in the {@link StreamHosts} of its connection.
 */
final class RenderSession {
	final int sessionId;
	final UUID speakerId;
	/** Where the speakers of the session's connection are. */
	final StreamHosts hosts;
	final StreamPlayout playout;
	final BooleanSupplier alive;
	/** Client thread writes, audio thread reads: its volume, 0 while it is not powered or not here. */
	volatile double level;
	/** Client thread writes, audio thread reads: whether it plays here, so that a mixer table may sum it. */
	volatile boolean here = true;
	/** Moved by the client thread after its outputs or their paths changed; the audio thread then wires them again. */
	volatile int wiring;
	/** Audio thread only: the session's last blocks, and what to add to their numbers to get those of its mix. */
	final BlockRing ring;
	long base;
	/** Written on the client thread, read on the audio thread: the outputs by number. */
	private final Map<Integer, RenderOutput> outputs = new ConcurrentHashMap<>();
	/** Client thread only: the outputs notice last matched, and its groups with their numbers. */
	private @Nullable StreamOutputsPayload told;
	private List<LinkedGroup> groups = List.of();
	/** The settings of the last refresh, which give each output its device profile. Client thread only. */
	private AcousticSettings settings = AcousticSettings.DEFAULT;

	RenderSession(int sessionId, UUID speakerId, StreamHosts hosts, StreamPlayout playout, BooleanSupplier alive) {
		this.sessionId = sessionId;
		this.speakerId = speakerId;
		this.hosts = hosts;
		this.playout = playout;
		this.alive = alive;
		this.ring = new BlockRing(playout::nextBlock);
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
	 * Audio thread: a block of its stream.
	 *
	 * @param mixBlock the number of the block in its mix
	 * @return the block, or null before it joined the mix and once too old: it is then silent
	 */
	@Nullable PcmBlock block(long mixBlock) {
		return ring.block(mixBlock - base);
	}

	/** Client thread, the only one to write it: has the outputs wired again if they or their paths {@code changed}. */
	private void rewire(boolean changed) {
		if (changed) {
			wiring = wiring + 1;
		}
	}

	/** Client thread: whether it now plays here, and at which volume. Away, its tables play on without it. */
	private void arrive(boolean now, double volume) {
		level = now ? volume : 0;
		boolean moved = now != here;
		here = now;
		rewire(moved);
	}

	/**
	 * Client thread: copies where each output is and the speaker's volume and power for the audio thread. A speaker is
	 * its own single output; a media player sounds from its linked speakers, one output per group of them. An output
	 * is silent (volume 0) while its host is unknown or not here (another dimension, entity not loaded, block no longer
	 * a speaker).
	 *
	 * @param level the client's level, or null
	 * @param current the acoustic settings in force
	 */
	void refresh(@Nullable ClientLevel level, AcousticSettings current) {
		settings = current;
		SpeakerHostPayload host = hosts.host(speakerId).orElse(null);
		if (host == null || level == null) {
			outputs.values().forEach(RenderOutput::mute);
			arrive(false, 0);
			return;
		}
		if (host.kind().isPresent()) {
			refreshSpeaker(host, host.kind().get(), level);
		} else {
			refreshPlayer(host, level);
		}
	}

	/** A speaker: one output, 0, at the host. */
	private void refreshSpeaker(SpeakerHostPayload host, SpeakerKind kind, ClientLevel level) {
		forget();
		boolean changed = outputs.keySet().removeIf(n -> n != 0);
		RenderOutput output = outputs.get(0);
		if (output == null || output.leaving) {
			output = new RenderOutput(new OutputKey(sessionId, 0));
			outputs.put(0, output);
			changed = true;
		}
		output.alone = true;
		output.group(List.of(), null);
		HostPointing.placeAlone(output, hosts.position(speakerId, level), host, level, kind, settings.profile(kind));
		arrive(true, output.powered ? output.volume : 0);
		rewire(changed);
	}

	/**
	 * A media player: one output per group of the speakers last told, numbered so that a group in place keeps its
	 * number. The outputs of groups that went away stay where they were while they fade out, then leave.
	 */
	private void refreshPlayer(SpeakerHostPayload host, ClientLevel level) {
		StreamOutputsPayload now = hosts.outputs(speakerId).orElse(null);
		if (now == null) {
			forget();
			boolean had = !outputs.isEmpty();
			outputs.clear();
			rewire(had);
			return;
		}
		arrive(level.dimension().equals(now.dimension()), host.powered() ? HostPointing.volumeOf(host) : 0);
		if (now != told) {
			renumber(now);
			rewire(true);
		}
		rewire(outputs.values().removeIf(output -> output.gone));
		for (LinkedGroup heard : groups) {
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
		List<Numbered> before = groups.stream().map(LinkedGroup::numbered).toList();
		Set<Integer> fading = new HashSet<>();
		outputs.forEach((number, output) -> {
			if (output.leaving) {
				fading.add(number);
			}
		});
		OutputRenumbering.Plan plan = OutputRenumbering.plan(before, LinkedGroup.groupsOf(now),
				Set.copyOf(outputs.keySet()), fading);
		told = now;
		List<LinkedGroup> linked = new ArrayList<>();
		for (Numbered group : plan.groups()) {
			LinkedGroup heard = new LinkedGroup(group);
			linked.add(heard);
			keep(group);
		}
		groups = List.copyOf(linked);
		for (int number : plan.fadeOut()) {
			RenderOutput output = outputs.get(number);
			if (output != null) {
				output.leaving = true;
			}
		}
		outputs.keySet().removeAll(plan.drop());
	}

	/**
	 * Keeps the output of {@code group}, or puts a new one in place of none (or, should a number ever be reused, of
	 * one still fading out), and sets it to the group's channel and paths.
	 */
	private void keep(Numbered group) {
		RenderOutput output = outputs.get(group.output());
		if (output == null || output.leaving) {
			output = new RenderOutput(new OutputKey(sessionId, group.output()));
			outputs.put(group.output(), output);
		}
		if (group.crossfade()) {
			output.fadeInMs = RenderOutput.CROSSFADE_MS;
		}
		output.told = group.group();
	}

	/**
	 * A group of linked speakers: silent unless {@code level} has that speaker's model at each of its places. It
	 * plays from the group's centre, pointing where its anchor faces.
	 */
	private void placeLinked(RenderOutput output, LinkedGroup heard, @Nullable ClientLevel level,
			SpeakerHostPayload host) {
		if (level == null || !heard.read(level)) {
			output.mute();
			return;
		}
		output.group(heard.blocks(), heard.shape());
		SpeakerKind kind = heard.numbered().group().kind();
		double ampGain = Decibels.toAmplitude(heard.numbered().group().gainDb());
		output.ampGain = ampGain;
		output.place(heard.centre(), kind, heard.anchorAxis(), HostPointing.volumeOf(host) * ampGain, host.powered());
		output.tone(settings.profile(kind), heard.numbered().group().band());
		output.drive = heard.numbered().group().drive();
	}
}
