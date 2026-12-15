package com.ravecraft.mod.client.audio.render;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;

/**
 * The meters of the mixer tables heard: one tap per voie and per Master side of a block. The audio thread raises a
 * tap's peak; the screen reads it and lets it fall.
 */
public final class MixerMeters {
	/** The slot of a block's Master left meter; voies use their index from 0. */
	public static final int MASTER_L = -1;
	/** The slot of a block's Master right meter. */
	public static final int MASTER_R = -2;

	private final Map<Key, Tap> taps = new ConcurrentHashMap<>();

	/**
	 * The tap of a slot, made the first time it is asked for. Client thread: the audio thread only holds taps.
	 *
	 * @param pos the mixer block
	 * @param slot a voie index, {@link #MASTER_L} or {@link #MASTER_R}
	 * @return its tap
	 */
	public Tap tap(BlockPos pos, int slot) {
		return taps.computeIfAbsent(new Key(pos.immutable(), slot), key -> new Tap());
	}

	/** A slot of a block. */
	private record Key(BlockPos pos, int slot) {
	}

	/** One meter: its peak amplitude, raised by the audio thread and decayed by whoever shows it. */
	public static final class Tap {
		private volatile float peak;
		/** Audio thread only: the sum of the paths of one output block ending here, before {@link #commit()}. */
		private float pending;

		/**
		 * The peak now, then lowers it by {@code decay} for the next read.
		 *
		 * @param decay what the peak is multiplied by
		 * @return the peak amplitude
		 */
		public float read(float decay) {
			float now = peak;
			peak = now * decay;
			return now;
		}

		/** Audio thread: raises the peak to {@code value}. */
		void raise(float value) {
			if (value > peak) {
				peak = value;
			}
		}

		/** Audio thread: adds a path's peak to the sum of this block. */
		void add(float value) {
			pending += value;
		}

		/** Audio thread: raises the peak to this block's sum, and starts the next. */
		void commit() {
			raise(pending);
			pending = 0;
		}
	}
}
