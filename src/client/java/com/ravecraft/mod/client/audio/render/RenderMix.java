package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.VirtualPacer;
import com.ravecraft.mod.core.audio.StreamFormat;
import com.ravecraft.mod.core.audio.mix.MixBus;
import com.ravecraft.mod.core.audio.mix.MixMembers;
import com.ravecraft.mod.core.audio.mix.MixSignal.Feed;
import com.ravecraft.mod.core.audio.mix.TableMix;
import com.ravecraft.mod.core.audio.stream.BlockRing;
import com.ravecraft.mod.core.audio.stream.PcmBlock;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The sessions played on one clock, because a mixer table sums them, with the tables they cross; a session on no
 * shared table is a mix of one. Each block is pulled once from every session, then rendered once through the tables.
 * Audio thread only.
 */
final class RenderMix {
	/** The order the mixes were made in. */
	final int number;
	/** Its clock while no output has a source. */
	final VirtualPacer pacer;
	final MixSessions sessions;
	private final TableMix<OutputVoice> tables;
	/** Where a block is put before an output takes its channel. */
	private final MixBus plain = new MixBus(StreamFormat.CHUNK_SAMPLES);
	private List<RenderOutput> outputs = List.of();
	private long next;

	/** A mix of no session yet. */
	RenderMix(int number, TableSettings settings, long now) {
		this.number = number;
		this.pacer = new VirtualPacer(now, StreamFormat.FRAMES_PER_CHUNK * StreamFormat.FRAME_MS);
		this.sessions = new MixSessions(settings);
		this.tables = new TableMix<>(StreamFormat.SAMPLE_RATE, StreamFormat.CHUNK_SAMPLES, settings.meters());
	}

	// --- who plays ---

	/** Starts with {@code session}, from its next block. */
	void open(RenderSession session) {
		next = session.ring.next();
		sessions.add(session, 0);
	}

	/** Every session of {@code going} joins this mix, going on from what is heard of it; its sources join anew. */
	void join(RenderMix going) {
		RenderOutput here = firstSounding();
		RenderOutput there = going.firstSounding();
		boolean both = here != null && there != null;
		long from = both ? heard(here.voice) : next;
		long to = both ? heard(there.voice) : going.next;
		for (RenderSession session : going.sessions.all()) {
			sessions.add(session, MixMembers.base(from, to - session.base));
		}
		for (RenderOutput output : going.outputs) {
			if (output.voice.source != null) {
				output.voice.source.stopAndClear();
			}
		}
	}

	/**
	 * Plays other outputs.
	 *
	 * @param now every output of its sessions
	 * @param feeds the paths that reach each voice fed by a table
	 */
	void wire(List<RenderOutput> now, Map<OutputVoice, ? extends Collection<Feed>> feeds) {
		outputs = List.copyOf(now);
		tables.wire(feeds);
		sessions.wired();
	}

	/** Its outputs, as last wired. */
	List<RenderOutput> outputs() {
		return outputs;
	}

	/** Its first output whose source plays, or null. */
	@Nullable RenderOutput firstSounding() {
		for (RenderOutput output : outputs) {
			if (output.voice.sounds()) {
				return output;
			}
		}
		return null;
	}

	/** Whether no output has a source. */
	boolean silent() {
		return outputs.stream().allMatch(output -> output.voice.source == null);
	}

	// --- blocks ---

	/** The number of the next block to pull. */
	long next() {
		return next;
	}

	/** The number of the oldest block still kept. */
	long oldest() {
		return Math.max(0, next - BlockRing.SIZE);
	}

	/** The number of the block that {@code voice} plays now. */
	private static long heard(OutputVoice voice) {
		return voice.source == null ? voice.nextBlock : voice.nextBlock - voice.source.pendingBlocks();
	}

	/** Pulls {@code blocks} blocks that nobody hears. */
	void skip(int blocks) {
		for (int i = 0; i < blocks; i++) {
			sessions.skip(next);
			next++;
		}
	}

	/** Writes block {@code block} of what {@code output} plays: the sum of its table, or its channel of its session. */
	void take(RenderOutput output, long block, float[] out) {
		while (next <= block) {
			sessions.pull(next);
			tables.render(next, sessions);
			next++;
		}
		if (output.voice.onTable()) {
			tables.take(output.voice, block, out);
			return;
		}
		RenderSession session = sessions.session(output.key.session());
		PcmBlock pcm = session == null ? null : session.block(block);
		if (pcm == null) {
			Arrays.fill(out, 0f);
			return;
		}
		plain.clear();
		plain.add(pcm.pcm(), pcm.channels(), 1);
		plain.take(output.channel(), out);
	}

	// --- levels ---

	/**
	 * The volume the source of {@code output} plays at. On a table with several players, it is the one the sample being
	 * heard was divided by.
	 */
	double volume(RenderOutput output) {
		RenderOutput playing = output.playing();
		OutputVoice voice = playing.voice;
		if (!sessions.shared() || !voice.onTable()) {
			return output.powered ? output.volume : 0;
		}
		return playing.ampGain * (voice.sounds() ? soundingLevel(voice, voice.source) : voice.loudest());
	}

	/** The volume of the sample that {@code source} plays now for {@code voice}. */
	private double soundingLevel(OutputVoice voice, AlSource source) {
		// In this order: the offset counts from the first block still queued.
		long block = heard(voice);
		return sessions.unit() * tables.level(voice, block, source.sampleOffset());
	}

	/** What part of the sound of {@code output} is its own session's, from 0 to 1: its level over the loudest one. */
	double share(RenderOutput output) {
		OutputVoice voice = output.playing().voice;
		RenderSession own = sessions.session(output.key.session());
		if (own == null || !sessions.shared() || !voice.onTable()) {
			return 1;
		}
		double loudest = voice.loudest();
		return loudest <= 0 ? 0 : own.level / loudest;
	}
}
