package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.mixer.PeakHold;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * The meters of the mixer tables heard: one tap per voie, Aux and Master side of a block. The paths that feed a tap
 * hold it; once none does, it is dropped. The screen only reads them, and never makes one.
 */
public final class MixerMeters {
	/** The slot of a block's Master left meter; voies use their index from 0. */
	public static final int MASTER_L = -1;
	/** The slot of a block's Master right meter. */
	public static final int MASTER_R = -2;
	/** The slot of a block's first Aux meter; the next ones go down from it. */
	private static final int FIRST_AUX = -3;

	private final Map<Key, WeakReference<PeakHold>> taps = new ConcurrentHashMap<>();

	/**
	 * The tap of a slot, made the first time a path asks for it; the caller holds it for as long as it feeds it.
	 * Client thread.
	 *
	 * @param pos the mixer block
	 * @param slot a voie index, {@link #MASTER_L}, {@link #MASTER_R} or {@link #aux(int)}
	 * @return its tap
	 */
	public PeakHold tap(BlockPos pos, int slot) {
		taps.values().removeIf(ref -> ref.get() == null);
		Key key = new Key(pos.immutable(), slot);
		PeakHold held = held(key);
		if (held == null) {
			held = new PeakHold();
			taps.put(key, new WeakReference<>(held));
		}
		return held;
	}

	/**
	 * The peak of a slot, 0 when no path feeds it.
	 *
	 * @param pos the mixer block
	 * @param slot its slot
	 * @return the peak amplitude
	 */
	public float peak(BlockPos pos, int slot) {
		PeakHold held = held(new Key(pos, slot));
		return held == null ? 0 : held.peak();
	}

	/**
	 * Lets every meter fall, once per tick while a mixer screen shows them.
	 *
	 * @param decay what each peak is multiplied by
	 */
	public void fall(float decay) {
		taps.values().forEach(ref -> {
			PeakHold held = ref.get();
			if (held != null) {
				held.fall(decay);
			}
		});
	}

	private @Nullable PeakHold held(Key key) {
		WeakReference<PeakHold> ref = taps.get(key);
		return ref == null ? null : ref.get();
	}

	/**
	 * The slot of an Aux output's meter.
	 *
	 * @param index the Aux inside its block
	 * @return its slot
	 */
	public static int aux(int index) {
		return FIRST_AUX - index;
	}

	/** A slot of a block. */
	private record Key(BlockPos pos, int slot) {
	}
}
