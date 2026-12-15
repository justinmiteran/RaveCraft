package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.stream.BlockRing;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What one speaker group plays: the sum of the signals that reach it, its last {@link BlockRing#SIZE} blocks kept.
 * The streams enter the tables at their player's level, so each block is divided by the loudest one: the group's
 * source plays the block at that level. A signal that comes or goes fades over one block.
 */
final class SinkRender {
	/** Below this level every player is silent. */
	private static final double SILENT = 1e-6;
	/**
	 * How much the level may fall per block, 3 dB: a reverb still ringing from a louder level would otherwise be
	 * divided by a quiet one, and clip.
	 */
	private static final double FALL = 0.7;

	private final float[][] blocks;
	/** The number of the block each place holds, -1 for none. */
	private final long[] numbers = new long[BlockRing.SIZE];
	/** What each block was divided by. */
	private final double[] levels = new double[BlockRing.SIZE];
	private final List<Entry> entries = new ArrayList<>();
	private final float[] scratch;
	private int[] sessions = {};
	private double level;
	private boolean wired;

	/**
	 * A group that plays nothing.
	 *
	 * @param blockSamples the samples of a block
	 */
	SinkRender(int blockSamples) {
		blocks = new float[BlockRing.SIZE][blockSamples];
		scratch = new float[blockSamples];
		Arrays.fill(numbers, -1);
	}

	/**
	 * Plays other signals. The first ones start at once, as their own crossings fade in.
	 *
	 * @param signals the signals; one that is repeated plays as many times
	 * @param from the sessions they come from, each once
	 */
	void wire(List<SignalRender> signals, int[] from) {
		List<Entry> left = new ArrayList<>(entries);
		for (SignalRender signal : signals) {
			Entry entry = left.stream().filter(each -> !each.leaving && each.signal.equals(signal)).findFirst()
					.orElseGet(() -> add(signal));
			left.remove(entry);
		}
		left.forEach(entry -> entry.leaving = true);
		sessions = from.clone();
		wired = true;
	}

	/** Whether it plays these signals, and nothing that leaves. */
	boolean plays(List<SignalRender> signals) {
		return entries.stream().noneMatch(entry -> entry.leaving)
				&& entries.stream().map(entry -> entry.signal).toList().equals(signals);
	}

	/** Takes the blocks another group already rendered, so that replacing it leaves no gap. */
	void copyBlocks(SinkRender other) {
		for (int i = 0; i < blocks.length; i++) {
			System.arraycopy(other.blocks[i], 0, blocks[i], 0, blocks[i].length);
		}
		System.arraycopy(other.numbers, 0, numbers, 0, numbers.length);
		System.arraycopy(other.levels, 0, levels, 0, levels.length);
		level = other.level;
	}

	private Entry add(SignalRender signal) {
		Entry entry = new Entry(signal, wired ? new GainRamp() : GainRamp.full());
		entries.add(entry);
		return entry;
	}

	/**
	 * Renders a block.
	 *
	 * @param block its number
	 * @param input the streams and settings of this block
	 */
	void render(long block, TableMix.Input input) {
		int place = Math.floorMod(block, BlockRing.SIZE);
		float[] sum = blocks[place];
		Arrays.fill(sum, 0f);
		// Indexed, from the end: no allocation, and a signal that faded out is removed on the way.
		for (int i = entries.size() - 1; i >= 0; i--) {
			Entry entry = entries.get(i);
			entry.signal.read(block, input, scratch);
			entry.ramp.addTo(scratch, sum, sum.length, entry.leaving ? 0 : 1);
			if (entry.leaving) {
				entries.remove(i);
			}
		}
		double loudest = level * FALL;
		for (int session : sessions) {
			loudest = Math.max(loudest, input.level(session));
		}
		level = loudest;
		numbers[place] = block;
		levels[place] = level;
		double gain = level < SILENT ? 0 : 1 / level;
		for (int i = 0; i < sum.length; i++) {
			sum[i] = (float) (sum[i] * gain);
		}
	}

	/** Copies a block, silent when it is not kept. */
	void take(long block, float[] out) {
		int place = Math.floorMod(block, BlockRing.SIZE);
		if (numbers[place] == block) {
			System.arraycopy(blocks[place], 0, out, 0, blocks[place].length);
		} else {
			Arrays.fill(out, 0f);
		}
	}

	/** What a block was divided by, or the last one when it is not kept. */
	double level(long block) {
		int place = Math.floorMod(block, BlockRing.SIZE);
		return numbers[place] == block ? levels[place] : level;
	}

	/** How many streams it plays. */
	int streams() {
		return sessions.length;
	}

	/** A signal being played, and its fade. */
	private static final class Entry {
		private final SignalRender signal;
		private final GainRamp ramp;
		private boolean leaving;

		Entry(SignalRender signal, GainRamp ramp) {
			this.signal = signal;
			this.ramp = ramp;
		}
	}
}
