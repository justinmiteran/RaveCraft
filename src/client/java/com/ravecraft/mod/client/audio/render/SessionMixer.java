package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.radiation.Propagation;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.stream.SessionSync;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.lwjgl.BufferUtils;

/**
 * Audio thread: plays the outputs of one mix in step. Each block is rendered once and queued by every output with a
 * source; they all start in one call, a source that joins later starts at the sample the others play, and when one
 * runs dry they all restart together. Without any source, the mix's clock consumes its blocks silently.
 */
final class SessionMixer {
	private static final int BLOCK_SAMPLES = StreamFormat.CHUNK_SAMPLES;
	/** Tries to join a playing session while its reference source moves to its next block. */
	private static final int JOIN_TRIES = 3;
	private static final Comparator<RenderOutput> BY_KEY = Comparator.comparing((RenderOutput output) -> output.key);

	private final float[] scratch = new float[BLOCK_SAMPLES];
	private final ByteBuffer pcm = BufferUtils.createByteBuffer(BLOCK_SAMPLES * Float.BYTES);
	private final EffectSlots slots;
	private final Headphones headphones;
	/** The mix's outputs with a source, by key, and the state of each source. */
	private final List<RenderOutput> sounding = new ArrayList<>();
	private final List<SessionSync.Source> states = new ArrayList<>();
	private final List<AlSource> starting = new ArrayList<>();

	SessionMixer(EffectSlots slots, Headphones headphones) {
		this.slots = slots;
		this.headphones = headphones;
	}

	/**
	 * Feeds and places every output of {@code mix} that has a source, or consumes its due blocks when none has.
	 *
	 * @param mix the sessions played together
	 * @param step what this step renders with
	 */
	void render(RenderMix mix, StepMix step) {
		sounding.clear();
		for (RenderOutput output : mix.outputs()) {
			if (output.voice.source != null) {
				sounding.add(output);
			}
		}
		RenderOutput reference = null;
		if (sounding.isEmpty()) {
			mix.skip(mix.pacer.due(step.now()));
		} else {
			sounding.sort(BY_KEY);
			sync(mix, step);
			for (RenderOutput output : sounding) {
				place(output, step);
				reference = reference == null && output.voice.sounds() ? output : reference;
			}
		}
		for (RenderSession session : mix.sessions.all()) {
			headphones.render(session, reference, step);
		}
	}

	/** Starts, restarts or keeps feeding the sources, as their states ask. */
	private void sync(RenderMix mix, StepMix step) {
		states.clear();
		for (RenderOutput output : sounding) {
			AlSource source = Objects.requireNonNull(output.voice.source);
			int pending = source.pendingBlocks();
			states.add(new SessionSync.Source(source.started(), source.stopped(), output.voice.nextBlock - pending, pending));
		}
		switch (SessionSync.next(states)) {
			case START -> startAll(mix, mix.next(), step);
			case RESTART -> startAll(mix, SessionSync.restartBlock(states, mix.oldest(), mix.next()), step);
			case KEEP -> keep(mix, step);
		}
	}

	/** Every source empties, queues from block {@code from} and starts in one call. */
	private void startAll(RenderMix mix, long from, StepMix step) {
		starting.clear();
		for (RenderOutput output : sounding) {
			AlSource source = Objects.requireNonNull(output.voice.source);
			source.stopAndClear();
			output.voice.nextBlock = from;
			output.voice.fade = 1;
			fill(mix, output, step);
			starting.add(source);
		}
		AlSource.playAll(starting);
	}

	/** The playing sources take their next blocks; a new one joins them where the first of them plays. */
	private void keep(RenderMix mix, StepMix step) {
		RenderOutput reference = null;
		for (RenderOutput output : sounding) {
			if (Objects.requireNonNull(output.voice.source).started()) {
				fill(mix, output, step);
				reference = reference == null ? output : reference;
			}
		}
		for (RenderOutput output : sounding) {
			if (reference != null && !Objects.requireNonNull(output.voice.source).started()) {
				join(mix, output, reference, step);
			}
		}
	}

	/**
	 * Starts {@code output} at the sample {@code reference} plays. Tried again when the reference moved to its next
	 * block meanwhile (its offset then counted from another block), at most {@link #JOIN_TRIES} times; it fades in.
	 */
	private void join(RenderMix mix, RenderOutput output, RenderOutput reference, StepMix step) {
		AlSource playing = Objects.requireNonNull(reference.voice.source);
		AlSource source = Objects.requireNonNull(output.voice.source);
		for (int attempt = 0; attempt < JOIN_TRIES; attempt++) {
			long first = reference.voice.nextBlock - playing.pendingBlocks();
			SessionSync.Join at = SessionSync.join(first, playing.sampleOffset(), BLOCK_SAMPLES);
			source.stopAndClear();
			output.voice.nextBlock = at.block();
			fill(mix, output, step);
			source.sampleOffset(at.sampleOffset());
			starting.clear();
			starting.add(source);
			AlSource.playAll(starting);
			if (reference.voice.nextBlock - playing.pendingBlocks() == first) {
				break;
			}
		}
		output.voice.fade = 0;
	}

	/** Queues the output's next blocks while its source has room, each block once. */
	private void fill(RenderMix mix, RenderOutput output, StepMix step) {
		AlSource source = Objects.requireNonNull(output.voice.source);
		double highLossDb = step.filter() ? output.highLossDb + step.headHighLossDb() : 0;
		while (source.wantsBlock()) {
			// A block that is no longer kept skips to the oldest one that is.
			output.voice.nextBlock = Math.max(output.voice.nextBlock, mix.oldest());
			mix.take(output, output.voice.nextBlock, scratch);
			output.voice.nextBlock++;
			output.block(scratch, pcm, highLossDb, step.chorus(), output.voice.streams());
			source.queue(pcm);
		}
	}

	/**
	 * Places the output's source, at its gain faded in (and out once leaving: gone at 0), through the air's shelf,
	 * the head's blur and its sends.
	 */
	private void place(RenderOutput output, StepMix step) {
		AlSource source = Objects.requireNonNull(output.voice.source);
		source.place(output.x, output.y, output.z);
		output.voice.fade = Math.min(1, output.voice.fade + step.dt() / output.fadeInMs);
		if (output.leaving) {
			output.leave = Math.max(0, output.leave - step.dt() / RenderOutput.CROSSFADE_MS);
			output.gone = output.leave <= 0;
		}
		source.gain((float) (output.gain * step.volume() * output.voice.fade * output.leave));
		// The EFX shelf only cuts the top octaves: it carries the air's absorption, while occlusion's treble
		// loss goes through the output's own low-pass (block), which reaches down into the mids.
		source.highGain(step.filter() ? (float) Propagation.highFrequencyGain(step.settings().airAbsorptionDbPerBlock(),
				output.distance) : 1f);
		source.radius(step.filter() ? (float) (step.headBlur() * output.distance) : 0f);
		slots.route(output, source, step.reverb(), step.dt());
	}

	/**
	 * The sources of {@code mix} that played, for pausing or resuming them together.
	 *
	 * @param mix the mix
	 * @return its started sources
	 */
	static List<AlSource> started(RenderMix mix) {
		List<AlSource> started = new ArrayList<>();
		for (RenderOutput output : mix.outputs()) {
			if (output.voice.sounds()) {
				started.add(Objects.requireNonNull(output.voice.source));
			}
		}
		return started;
	}
}
