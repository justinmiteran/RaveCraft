package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.TableMix;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.mixer.PeakHold;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * The meters of the mixer tables heard: one tap per voie, Aux and Master side of a block. The tables that feed a tap
 * hold it; once none does, it is dropped. The screen only reads them, and never makes one.
 */
public final class MixerMeters implements TableMix.Taps {
	/** The slot of a block's Master left meter; voies use their index from 0. */
	public static final int MASTER_L = -1;
	/** The slot of a block's Master right meter. */
	public static final int MASTER_R = -2;
	/** The slot of a block's first Aux meter; the next ones go down from it. */
	private static final int FIRST_AUX = -3;

	private final Map<Key, WeakReference<PeakHold>> taps = new ConcurrentHashMap<>();

	@Override
	public PeakHold voie(Hop hop) {
		return tap(hop.voieBlock(), hop.voie());
	}

	@Override
	public PeakHold out(BusKey bus) {
		return tap(bus.block(), switch (bus.out()) {
			case MASTER_L -> MASTER_L;
			case MASTER_R -> MASTER_R;
			case AUX -> aux(bus.slot());
		});
	}

	/**
	 * The tap of a slot, made the first time a table asks for it; the caller holds it for as long as it feeds it.
	 * Only the audio thread makes taps; the client thread reads them.
	 */
	private PeakHold tap(DevicePos at, int slot) {
		taps.values().removeIf(ref -> ref.get() == null);
		Key key = new Key(new BlockPos(at.x(), at.y(), at.z()), slot);
		PeakHold held = held(key);
		if (held == null) {
			held = new PeakHold();
			taps.put(key, new WeakReference<>(held));
		}
		return held;
	}

	/**
	 * The peak of a slot, 0 when no table feeds it.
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
	 * Lets every meter fall, once per client tick: the blocks and the mixer screens only read them.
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
