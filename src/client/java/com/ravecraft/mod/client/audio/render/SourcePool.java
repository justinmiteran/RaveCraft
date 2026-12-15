package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.acoustics.RetryCooldown;
import com.ravecraft.mod.core.acoustics.SourceSelector;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The OpenAL sources of the audio thread: those held by an output and those free for the next one. After the driver
 * refused a source, it waits a while before asking again. Audio thread only.
 */
final class SourcePool {
	private static final long SOURCE_RETRY_MS = 5_000;

	private final AcousticRenderer renderer;
	private final List<AlSource> free = new ArrayList<>();
	/** The outputs holding a source. */
	private final Map<OutputKey, RenderOutput> held = new HashMap<>();
	private final RetryCooldown sourceRetry = new RetryCooldown(SOURCE_RETRY_MS);
	private boolean warnedOutOfSources;

	/**
	 * A pool for {@code renderer}'s sessions.
	 *
	 * @param renderer where the attached sessions are
	 */
	SourcePool(AcousticRenderer renderer) {
		this.renderer = renderer;
	}

	/**
	 * Any output no longer attached (its session detached or replaced, or its speaker gone from its media player)
	 * gives its source back, and so does an output that faded out.
	 *
	 * @param now the time, in milliseconds
	 */
	void dropDead(long now) {
		Map<Integer, RenderSession> attached = renderer.attached();
		for (Iterator<RenderOutput> it = held.values().iterator(); it.hasNext(); ) {
			RenderOutput output = it.next();
			RenderSession session = attached.get(output.key.session());
			if (output.gone || session == null || session.output(output.key.output()) != output) {
				it.remove();
				giveBack(output, now);
			}
		}
	}

	/**
	 * Gives the loudest outputs a source and takes it back from the others.
	 *
	 * @param outputs the outputs of this step
	 * @param gains the gain of each output, muffled
	 * @param max how many sources may play
	 * @param efx whether new sources get EFX sends
	 * @param now the time, in milliseconds
	 */
	void assign(List<RenderOutput> outputs, Map<OutputKey, Double> gains, int max, boolean efx, long now) {
		Set<OutputKey> chosen = SourceSelector.select(gains, held.keySet(), max);
		for (RenderOutput output : outputs) {
			if (output.voice.source != null && !chosen.contains(output.key)) {
				release(output, now);
			}
		}
		while (free.size() + held.size() > max && !free.isEmpty()) {
			free.removeLast().delete();
		}
		acquireChosen(outputs, chosen, max, efx, now);
		for (RenderOutput output : outputs) {
			output.sounding = output.playing().voice.source != null;
		}
	}

	/** A source for each chosen output without one. */
	private void acquireChosen(List<RenderOutput> outputs, Set<OutputKey> chosen, int max, boolean efx, long now) {
		for (RenderOutput output : outputs) {
			// A replaced session's output may still hold this key's source until the next step releases it.
			if (output.voice.source == null && chosen.contains(output.key) && !held.containsKey(output.key)) {
				acquireFor(output, max, efx, now);
			}
		}
	}

	private void acquireFor(RenderOutput output, int max, boolean efx, long now) {
		output.voice.source = acquire(max, efx, now);
		if (output.voice.source != null) {
			held.put(output.key, output);
		}
	}

	/** A free source, or a new one; after the driver refused one, waits a while before asking again. */
	private @Nullable AlSource acquire(int max, boolean efx, long now) {
		if (!free.isEmpty()) {
			return free.removeLast();
		}
		if (held.size() >= max || !sourceRetry.canTry(now)) {
			return null;
		}
		AlSource source = AlSource.create(efx, false);
		if (source == null) {
			sourceRetry.failed(now);
			if (!warnedOutOfSources) {
				warnedOutOfSources = true;
				RaveCraft.LOGGER.warn("OpenAL has no more sources for now: speakers are limited to {}", held.size());
			}
		}
		return source;
	}

	private void release(RenderOutput output, long now) {
		if (output.voice.source != null) {
			held.remove(output.key);
			giveBack(output, now);
		}
	}

	/**
	 * Moves the voice of {@code from} to {@code to}, the same speakers in another session: what plays goes on.
	 *
	 * @param from the output that carried the voice
	 * @param to the output that carries it now; it still holds its own source when the game paused before it was released
	 * @param now the time, in milliseconds
	 */
	void hand(RenderOutput from, RenderOutput to, long now) {
		release(to, now);
		held.remove(from.key, from);
		OutputVoice voice = from.voice;
		from.voice = to.voice;
		to.voice = voice;
		held.put(to.key, to);
	}

	/**
	 * Takes the output's source back into the free pool. When its mix has no source left, the mix's clock
	 * waits out the blocks it had queued, already taken from the playout.
	 */
	private void giveBack(RenderOutput output, long now) {
		AlSource source = output.voice.source;
		if (source == null) {
			return;
		}
		int pending = source.pendingBlocks();
		source.reset();
		free.add(source);
		output.voice.source = null;
		output.voice.resetFilters();
		if (output.mix != null && output.mix.silent()) {
			output.mix.pacer.resetAfter(now, pending);
		}
	}

	/** Deletes every source while the OpenAL context still exists; sessions stay attached. */
	void releaseAll() {
		for (RenderOutput output : held.values()) {
			if (output.voice.source != null) {
				output.voice.source.delete();
				output.voice.source = null;
			}
		}
		held.clear();
		free.forEach(AlSource::delete);
		free.clear();
	}
}
