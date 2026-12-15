package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.radiation.Propagation;
import com.ravecraft.mod.core.audio.stream.BlockRing;
import com.ravecraft.mod.core.audio.stream.PcmBlock;
import com.ravecraft.mod.core.audio.stream.SessionSync;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.MixBus;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.lwjgl.BufferUtils;

/**
 * Audio thread: plays the outputs of one session in step. Each block of the session is pulled once into its ring
 * and queued by every output with a source; they all start in one call, a source that joins later starts at the
 * sample the others play, and when one runs dry they all restart together. Without any source, the session's
 * clock consumes its blocks silently.
 */
final class SessionMixer {
	private static final int BLOCK_SAMPLES = StreamFormat.CHUNK_SAMPLES;
	/** Tries to join a playing session while its reference source moves to its next block. */
	private static final int JOIN_TRIES = 3;
	private static final Comparator<RenderOutput> BY_KEY = Comparator.comparing((RenderOutput output) -> output.key);

	private final float[] scratch = new float[BLOCK_SAMPLES];
	private final float[] pathScratch = new float[BLOCK_SAMPLES];
	private final ByteBuffer pcm = BufferUtils.createByteBuffer(BLOCK_SAMPLES * 2);
	/** Where each block is summed before an output takes its channel. */
	private final MixBus bus = new MixBus(BLOCK_SAMPLES);
	private final EffectSlots slots;
	private final Headphones headphones;
	/** This session's outputs with a source, by key, and the state of each source. */
	private final List<RenderOutput> sounding = new ArrayList<>();
	private final List<SessionSync.Source> states = new ArrayList<>();
	private final List<AlSource> starting = new ArrayList<>();

	SessionMixer(EffectSlots slots, Headphones headphones) {
		this.slots = slots;
		this.headphones = headphones;
	}

	/**
	 * Feeds and places every output of {@code session} that has a source, or consumes its due blocks when none has.
	 *
	 * @param session the session
	 * @param mix what this step renders with
	 */
	void render(RenderSession session, StepMix mix) {
		sounding.clear();
		for (RenderOutput output : session.outputs()) {
			if (output.source != null) {
				sounding.add(output);
			}
		}
		if (sounding.isEmpty()) {
			BlockRing ring = session.ring;
			for (int i = session.pacer.due(mix.now()); i > 0; i--) {
				ring.block(ring.next());
			}
			headphones.render(session, null, mix);
			return;
		}
		sounding.sort(BY_KEY);
		sync(session.ring, mix);
		RenderOutput reference = null;
		for (RenderOutput output : sounding) {
			place(output, mix);
			reference = reference == null && Objects.requireNonNull(output.source).started() ? output : reference;
		}
		headphones.render(session, reference, mix);
	}

	/** Starts, restarts or keeps feeding the sources, as their states ask. */
	private void sync(BlockRing ring, StepMix mix) {
		states.clear();
		for (RenderOutput output : sounding) {
			AlSource source = Objects.requireNonNull(output.source);
			int pending = source.pendingBlocks();
			states.add(new SessionSync.Source(source.started(), source.stopped(), output.nextBlock - pending, pending));
		}
		switch (SessionSync.next(states)) {
			case START -> startAll(ring, ring.next(), mix);
			case RESTART -> startAll(ring, SessionSync.restartBlock(states, ring.oldest(), ring.next()), mix);
			case KEEP -> keep(ring, mix);
		}
	}

	/** Every source empties, queues from block {@code from} and starts in one call. */
	private void startAll(BlockRing ring, long from, StepMix mix) {
		starting.clear();
		for (RenderOutput output : sounding) {
			AlSource source = Objects.requireNonNull(output.source);
			source.stopAndClear();
			output.nextBlock = from;
			output.fade = 1;
			fill(ring, output, mix);
			starting.add(source);
		}
		AlSource.playAll(starting);
	}

	/** The playing sources take their next blocks; a new one joins them where the first of them plays. */
	private void keep(BlockRing ring, StepMix mix) {
		RenderOutput reference = null;
		for (RenderOutput output : sounding) {
			if (Objects.requireNonNull(output.source).started()) {
				fill(ring, output, mix);
				reference = reference == null ? output : reference;
			}
		}
		for (RenderOutput output : sounding) {
			if (reference != null && !Objects.requireNonNull(output.source).started()) {
				join(ring, output, reference, mix);
			}
		}
	}

	/**
	 * Starts {@code output} at the sample {@code reference} plays. Tried again when the reference moved to its next
	 * block meanwhile (its offset then counted from another block), at most {@link #JOIN_TRIES} times; it fades in.
	 */
	private void join(BlockRing ring, RenderOutput output, RenderOutput reference, StepMix mix) {
		AlSource playing = Objects.requireNonNull(reference.source);
		AlSource source = Objects.requireNonNull(output.source);
		for (int attempt = 0; attempt < JOIN_TRIES; attempt++) {
			long first = reference.nextBlock - playing.pendingBlocks();
			SessionSync.Join at = SessionSync.join(first, playing.sampleOffset(), BLOCK_SAMPLES);
			source.stopAndClear();
			output.nextBlock = at.block();
			fill(ring, output, mix);
			source.sampleOffset(at.sampleOffset());
			starting.clear();
			starting.add(source);
			AlSource.playAll(starting);
			if (reference.nextBlock - playing.pendingBlocks() == first) {
				break;
			}
		}
		output.fade = 0;
	}

	/** Queues the output's next blocks while its source has room, each block once. */
	private void fill(BlockRing ring, RenderOutput output, StepMix mix) {
		AlSource source = Objects.requireNonNull(output.source);
		double highLossDb = mix.filter() ? output.highLossDb + mix.headHighLossDb() : 0;
		while (source.wantsBlock()) {
			int count = blockFor(ring, output);
			output.block(scratch, count, pcm, highLossDb, mix.chorus());
			source.queue(pcm, false);
		}
	}

	/**
	 * Writes the output's channel of its next block into {@code scratch}, through the bus; a block that left the
	 * ring skips to the oldest block kept.
	 *
	 * @return the samples written
	 */
	// shortcut: re-sums the block for each output; sum once per mix when a mix has several streams (feat/digital-console)
	private int blockFor(BlockRing ring, RenderOutput output) {
		PcmBlock block = ring.block(output.nextBlock);
		if (block == null) {
			output.nextBlock = ring.oldest();
			block = Objects.requireNonNull(ring.block(output.nextBlock));
		}
		output.nextBlock++;
		bus.clear();
		bus.add(block.pcm(), block.channels(), 1);
		List<PathRender> paths = output.paths.renders();
		if (paths.isEmpty()) {
			bus.take(output.channel, scratch);
		} else {
			mixPaths(paths, bus.frames());
		}
		return bus.frames();
	}

	/**
	 * Sums into {@code scratch} the stream's channel of each path, run through its hops; then each Master meter takes
	 * the sum of the paths ending on it.
	 */
	// shortcut: a meter keeps the loudest stream's sum, not the sum of streams; exact once streams share a bus in
	// feat/digital-console
	private void mixPaths(List<PathRender> paths, int frames) {
		Arrays.fill(scratch, 0, frames, 0f);
		// Indexed, not an iterator: no allocation on the audio thread (the list is an immutable random-access copy).
		for (int p = 0; p < paths.size(); p++) {
			PathRender path = paths.get(p);
			bus.take(path.path.start(), pathScratch);
			path.process(pathScratch, frames);
			for (int i = 0; i < frames; i++) {
				scratch[i] += pathScratch[i];
			}
		}
		for (int p = 0; p < paths.size(); p++) {
			paths.get(p).commit();
		}
	}

	/**
	 * Places the output's source, at its gain faded in (and out once leaving: gone at 0), through the air's shelf,
	 * the head's blur and its sends.
	 */
	private void place(RenderOutput output, StepMix mix) {
		AlSource source = Objects.requireNonNull(output.source);
		source.place(output.x, output.y, output.z);
		output.fade = Math.min(1, output.fade + mix.dt() / output.fadeInMs);
		if (output.leaving) {
			output.leave = Math.max(0, output.leave - mix.dt() / RenderOutput.CROSSFADE_MS);
			output.gone = output.leave <= 0;
		}
		source.gain((float) (output.gain * mix.volume() * output.fade * output.leave));
		// The EFX shelf only cuts the top octaves: it carries the air's absorption, while occlusion's treble
		// loss goes through the output's own low-pass (block), which reaches down into the mids.
		source.highGain(mix.filter() ? (float) Propagation.highFrequencyGain(mix.settings().airAbsorptionDbPerBlock(),
				output.distance) : 1f);
		source.radius(mix.filter() ? (float) (mix.headBlur() * output.distance) : 0f);
		slots.route(output, source, mix.reverb(), mix.dt());
	}

	/**
	 * Whether no output of {@code session} has a source.
	 *
	 * @param session the session
	 * @return whether none has a source
	 */
	static boolean silent(RenderSession session) {
		return session.outputs().stream().noneMatch(output -> output.source != null);
	}

	/**
	 * The sources of {@code session} that played, for pausing or resuming them together.
	 *
	 * @param session the session
	 * @return its started sources
	 */
	static List<AlSource> started(RenderSession session) {
		List<AlSource> started = new ArrayList<>();
		for (RenderOutput output : session.outputs()) {
			AlSource source = output.source;
			if (source != null && source.started()) {
				started.add(source);
			}
		}
		return started;
	}
}
