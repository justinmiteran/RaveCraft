package com.ravecraft.mod.core.audio.mix;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The effects that one output of a table plays, numbered as the voies send to them. An effect is known by its block and
 * its place there: when the table grows, it changes number and keeps its tail. Not thread-safe.
 */
final class EffectRack {
	private final double sampleRate;
	private final int blockSamples;
	private final boolean right;
	private List<EffectReturn> returns = List.of();
	private List<EffectRender> playing = List.of();
	/** Those that left the table: their next block is their last. */
	private List<EffectRender> leaving = List.of();

	/**
	 * A rack without effects.
	 *
	 * @param sampleRate the sample rate, in hertz
	 * @param blockSamples the samples of a block
	 * @param right whether the output is a right side
	 */
	EffectRack(double sampleRate, int blockSamples, boolean right) {
		this.sampleRate = sampleRate;
		this.blockSamples = blockSamples;
		this.right = right;
	}

	/**
	 * Starts a block.
	 *
	 * @param next the effects to play, or null when they are not read now: the last ones stay
	 */
	void begin(@Nullable List<EffectReturn> next) {
		if (next == null || next.equals(returns)) {
			return;
		}
		returns = next;
		List<EffectRender> left = new ArrayList<>(playing);
		List<EffectRender> wired = new ArrayList<>();
		for (EffectReturn each : next) {
			EffectRender render = left.stream().filter(old -> same(old.plays(), each)).findFirst()
					.orElseGet(() -> new EffectRender(each, sampleRate, blockSamples, right));
			left.remove(render);
			render.plays(each);
			wired.add(render);
		}
		playing = wired;
		leaving = left;
	}

	private static boolean same(EffectReturn one, EffectReturn other) {
		return one.slot() == other.slot() && one.block().equals(other.block());
	}

	/** How many effects it plays. */
	int size() {
		return playing.size();
	}

	/** How much of an effect the output plays, a {@link com.ravecraft.mod.core.mixer.DbStep}. */
	int returnDb(int effect) {
		return playing.get(effect).plays().returnDb();
	}

	/** Where what is sent to an effect is added, before {@link #addTo}. */
	float[] send(int effect) {
		return playing.get(effect).send();
	}

	/** Adds the block of every effect. */
	void addTo(float[] sum) {
		// Indexed, not an iterator: no allocation on the audio thread.
		for (int i = 0; i < playing.size(); i++) {
			playing.get(i).addTo(sum, false);
		}
		for (int i = 0; i < leaving.size(); i++) {
			leaving.get(i).addTo(sum, true);
		}
		leaving = List.of();
	}
}
