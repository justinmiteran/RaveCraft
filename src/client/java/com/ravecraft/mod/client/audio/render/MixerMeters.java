package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.audio.mix.TableMix;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.mixer.PeakHold;
import com.ravecraft.mod.core.mixer.VoieGauge;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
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
	/** The slot of a block's first Matrix left meter, its right one follows down: far below any Aux. */
	private static final int FIRST_MATRIX = -100;

	private final Map<Key, WeakReference<PeakHold>> taps = new ConcurrentHashMap<>();
	private final Map<Key, WeakReference<VoieGauge>> gauges = new ConcurrentHashMap<>();

	@Override
	public PeakHold voie(Hop hop) {
		return made(taps, key(hop.voieBlock(), hop.voie()), PeakHold::new);
	}

	@Override
	public PeakHold out(BusKey bus) {
		return made(taps, key(bus.block(), slot(bus)), PeakHold::new);
	}

	private static int slot(BusKey bus) {
		return switch (bus.out()) {
			case MASTER_L -> MASTER_L;
			case MASTER_R -> MASTER_R;
			case AUX -> aux(bus.slot());
			case MATRIX_L -> matrix(bus.slot(), 0);
			case MATRIX_R -> matrix(bus.slot(), 1);
		};
	}

	@Override
	public VoieGauge gauge(BusKey bus) {
		return made(gauges, key(bus.block(), slot(bus)), VoieGauge::new);
	}

	@Override
	public VoieGauge gauge(Hop hop) {
		return made(gauges, key(hop.voieBlock(), hop.voie()), VoieGauge::new);
	}

	private static Key key(DevicePos at, int slot) {
		return new Key(new BlockPos(at.x(), at.y(), at.z()), slot);
	}

	/**
	 * What shows a slot, made the first time a table asks for it; the caller holds it for as long as it feeds it.
	 * Only the audio thread makes taps; the client thread reads them.
	 */
	private static <T> T made(Map<Key, WeakReference<T>> from, Key key, Supplier<T> fresh) {
		from.values().removeIf(ref -> ref.get() == null);
		T held = held(from, key);
		if (held == null) {
			held = fresh.get();
			from.put(key, new WeakReference<>(held));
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
		PeakHold held = held(taps, new Key(pos, slot));
		return held == null ? 0 : held.peak();
	}

	/**
	 * How far the compressor of a voie, or the limiter of an output, turns it down; 0 when nothing plays there.
	 *
	 * @param pos the mixer block
	 * @param slot its slot; {@link #MASTER_L} for both sides of the Master
	 * @return the reduction, in decibels, 0 or more
	 */
	public float reductionDb(BlockPos pos, int slot) {
		VoieGauge held = held(gauges, new Key(pos, slot));
		return held == null ? 0 : held.reductionDb();
	}

	/**
	 * Whether the gate of a voie lets it through, false when nothing plays there.
	 *
	 * @param pos the mixer block
	 * @param voie the voie in its block, from 0
	 * @return true while it is open
	 */
	public boolean open(BlockPos pos, int voie) {
		VoieGauge held = held(gauges, new Key(pos, voie));
		return held != null && held.open();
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
		gauges.values().forEach(ref -> {
			VoieGauge held = ref.get();
			if (held != null) {
				held.age();
			}
		});
	}

	private static <T> @Nullable T held(Map<Key, WeakReference<T>> from, Key key) {
		WeakReference<T> ref = from.get(key);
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

	/**
	 * The slot of a Matrix output's meter.
	 *
	 * @param index the Matrix inside its block
	 * @param side 0 for left, 1 for right
	 * @return its slot
	 */
	public static int matrix(int index, int side) {
		return FIRST_MATRIX - 2 * index - side;
	}

	/** A slot of a block. */
	private record Key(BlockPos pos, int slot) {
	}
}
