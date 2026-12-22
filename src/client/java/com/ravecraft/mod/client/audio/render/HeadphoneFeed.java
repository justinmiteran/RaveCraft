package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.MixBus;
import com.ravecraft.mod.core.audio.mix.PflEntries;
import com.ravecraft.mod.core.audio.stream.PcmBlock;
import com.ravecraft.mod.core.audio.stream.SessionSync;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;
import org.lwjgl.BufferUtils;

/**
 * The headphones of one session: the voies the player listens to (PFL), before their faders, in step with the
 * speakers of its mix. The client thread builds the signals; the audio thread plays them on a source at the head.
 */
// shortcut: silent while no speaker of the mix sounds; give it its own clock if players ask for PFL with no room
// sound
final class HeadphoneFeed {
	private static final int BLOCK_SAMPLES = StreamFormat.CHUNK_SAMPLES;
	/** Tries to join the playing speakers while their reference source moves to its next block. */
	private static final int JOIN_TRIES = 3;

	/** Client thread: the paths and the selection the signals were built for. */
	private List<RoutedPath> builtPaths = List.of();
	private Set<PflEntries.Voie> builtFor = Set.of();
	/** Written on the client thread, read on the audio thread. */
	private volatile List<PflRender> renders = List.of();

	/** Audio thread only. */
	private @Nullable AlSource source;
	/** The mix whose blocks it plays: it joins anew when its session changes mix, and so block numbers. */
	private @Nullable RenderMix joined;
	private long nextBlock;
	private double fade;
	private final MixBus bus = new MixBus(BLOCK_SAMPLES);
	private final float[] channel = new float[BLOCK_SAMPLES];
	private final float[] left = new float[BLOCK_SAMPLES];
	private final float[] right = new float[BLOCK_SAMPLES];
	private final ByteBuffer pcm = BufferUtils.createByteBuffer(BLOCK_SAMPLES * 4);

	/**
	 * Client thread, each tick: rebuilds the signals when the paths or the selection give others, then
	 * publishes the settings of the tables they cross.
	 *
	 * @param level the client's level
	 * @param outputs the session's outputs
	 * @param selected the voies listened to
	 */
	void read(ClientLevel level, Collection<RenderOutput> outputs, Set<PflEntries.Voie> selected) {
		Set<RoutedPath> union = new LinkedHashSet<>();
		outputs.forEach(output -> union.addAll(output.paths()));
		List<RoutedPath> paths = List.copyOf(union);
		if (!paths.equals(builtPaths) || !selected.equals(builtFor)) {
			List<PflEntries.Entry> entries = PflEntries.of(paths, selected);
			if (!entries.equals(renders.stream().map(render -> render.entry).toList())) {
				renders = entries.stream().map(PflRender::new).toList();
			}
			builtPaths = paths;
			builtFor = selected;
		}
		renders.forEach(render -> render.read(level));
	}

	/**
	 * Audio thread: plays the signals in step with {@code reference}, or stops with nothing to play or no speaker
	 * sounding.
	 *
	 * @param session the session
	 * @param reference a playing output of its mix, null when none plays
	 * @param mix what this step renders with
	 */
	void render(RenderSession session, @Nullable RenderOutput reference, StepMix mix) {
		List<PflRender> now = renders;
		if (now.isEmpty() || reference == null) {
			close();
			return;
		}
		if (source == null) {
			source = AlSource.create(false, true);
			if (source == null) {
				return;
			}
		}
		if (!source.started() || source.stopped() || joined != reference.mix) {
			join(session, reference, now);
		} else {
			fill(session, now);
		}
		fade = Math.min(1, fade + mix.dt() / RenderOutput.FADE_IN_MS);
		source.gain((float) (mix.volume() * fade));
	}

	/** Starts at the sample {@code reference} plays, as the late outputs do; it fades in. */
	private void join(RenderSession session, RenderOutput reference, List<PflRender> now) {
		AlSource playing = Objects.requireNonNull(reference.voice.source);
		AlSource own = Objects.requireNonNull(source);
		for (int attempt = 0; attempt < JOIN_TRIES; attempt++) {
			long first = reference.voice.nextBlock - playing.pendingBlocks();
			SessionSync.Join at = SessionSync.join(first, playing.sampleOffset(), BLOCK_SAMPLES);
			own.stopAndClear();
			nextBlock = at.block();
			fill(session, now);
			own.sampleOffset(at.sampleOffset());
			AlSource.playAll(List.of(own));
			if (reference.voice.nextBlock - playing.pendingBlocks() == first) {
				break;
			}
		}
		joined = reference.mix;
		fade = 0;
	}

	/** Queues the next blocks while the source has room. */
	private void fill(RenderSession session, List<PflRender> now) {
		AlSource own = Objects.requireNonNull(source);
		while (own.wantsBlock()) {
			PcmBlock block = session.block(nextBlock);
			nextBlock++;
			bus.clear();
			// None before the session joined its mix: silence.
			if (block != null) {
				bus.add(block.pcm(), block.channels(), 1);
			}
			mix(now, bus.frames(), session.level);
			interleave();
			own.queue(pcm);
		}
	}

	/** Sums each signal into its ear; its player plays at {@code level}. */
	private void mix(List<PflRender> now, int frames, double level) {
		Arrays.fill(left, 0f);
		Arrays.fill(right, 0f);
		// Indexed, not an iterator: no allocation on the audio thread.
		for (int r = 0; r < now.size(); r++) {
			PflRender render = now.get(r);
			bus.take(render.entry.start(), channel);
			render.process(channel, frames, level);
			PflEntries.Ear ear = render.entry.ear();
			for (int i = 0; i < frames; i++) {
				left[i] += ear == PflEntries.Ear.RIGHT ? 0 : channel[i];
				right[i] += ear == PflEntries.Ear.LEFT ? 0 : channel[i];
			}
		}
	}

	/** Writes the two ears as 16-bit interleaved stereo into {@link #pcm}. */
	private void interleave() {
		pcm.clear();
		for (int i = 0; i < BLOCK_SAMPLES; i++) {
			putSample(left[i]);
			putSample(right[i]);
		}
		pcm.flip();
	}

	private void putSample(float sample) {
		short s = (short) Math.round(Math.clamp(sample, -1f, 32767f / 32768f) * 32768f);
		pcm.put((byte) s).put((byte) (s >> 8));
	}

	/** Audio thread: pauses or resumes the headphones with the game. */
	void pause(boolean paused) {
		if (source != null && source.started()) {
			if (paused) {
				AlSource.pauseAll(List.of(source));
			} else {
				AlSource.playAll(List.of(source));
			}
		}
	}

	/** Audio thread: stops and deletes the source, if any. */
	void close() {
		if (source != null) {
			source.delete();
			source = null;
		}
	}
}
