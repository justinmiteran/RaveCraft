package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.audio.mix.EffectReturn;
import com.ravecraft.mod.core.audio.mix.EffectReturns;
import com.ravecraft.mod.core.audio.mix.HopGain;
import com.ravecraft.mod.core.audio.mix.HopSettings;
import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.Dca;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.TableReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * The settings of every table crossing heard, read once per tick by the client thread for the audio thread, and the
 * meters the tables feed back.
 */
final class TableSettings {
	private final MixerMeters meters;
	private volatile Map<Hop, HopSettings> settings = Map.of();
	private volatile Map<BusKey, MatrixSettings> matrices = Map.of();
	private volatile Map<BusKey, List<EffectReturn>> effects = Map.of();

	/** No crossing yet; the tables feed {@code meters}. */
	TableSettings(MixerMeters meters) {
		this.meters = meters;
	}

	/** The meters the tables feed. */
	MixerMeters meters() {
		return meters;
	}

	/**
	 * Client thread, each tick: reads the tables that the streams cross.
	 *
	 * @param level the client's level
	 * @param sessions the attached sessions
	 */
	void read(ClientLevel level, Iterable<RenderSession> sessions) {
		Set<Hop> hops = new HashSet<>();
		for (RenderSession session : sessions) {
			session.outputs().stream().map(RenderOutput::paths).flatMap(List::stream).map(RoutedPath::hops)
					.forEach(hops::addAll);
		}
		Map<Hop, HopSettings> now = new HashMap<>();
		Map<BusKey, MatrixSettings> mixes = new HashMap<>();
		Map<BusKey, List<EffectReturn>> returns = new HashMap<>();
		for (Hop hop : hops) {
			for (Hop tap : hop.taps()) {
				now.computeIfAbsent(tap, each -> read(level, each, hop.table()));
				returns.computeIfAbsent(BusKey.of(tap),
						key -> EffectReturns.of(tap, hop.table(), pos -> settingsAt(level, pos)));
			}
			if (hop.out().isMatrix()) {
				mixes.computeIfAbsent(BusKey.of(hop), key -> readMatrix(level, hop));
			}
		}
		settings = Map.copyOf(now);
		matrices = Map.copyOf(mixes);
		effects = Map.copyOf(returns);
	}

	/** Any thread: the settings of a crossing, or null when no stream crosses it as last read. */
	@Nullable HopSettings of(Hop hop) {
		return settings.get(hop);
	}

	/** Any thread: the settings of a Matrix, or null when no stream reaches it as last read. */
	@Nullable MatrixSettings matrix(BusKey key) {
		return matrices.get(key);
	}

	/** Any thread: the effects of the Master or an Aux, or null when no stream reaches it as last read. */
	@Nullable List<EffectReturn> effects(BusKey key) {
		return effects.get(key);
	}

	/** Client thread: the whole gain of {@code hop}, as the tables of {@code level} are set. */
	static double gain(ClientLevel level, Hop hop) {
		return HopGain.through(hop, tap -> read(level, tap, hop.table()), readMatrix(level, hop));
	}

	private static MatrixSettings readMatrix(ClientLevel level, Hop hop) {
		List<MatrixSettings> all = settingsAt(level, hop.outBlock()).matrices();
		return hop.out().isMatrix() && hop.outSlot() < all.size() ? all.get(hop.outSlot()) : MatrixSettings.DEFAULT;
	}

	/** Client thread: what {@code hop} reads from its tables in {@code level}; a block not loaded reads as fresh. */
	static HopSettings read(ClientLevel level, Hop hop) {
		return read(level, hop, hop.table());
	}

	/**
	 * As {@link #read(ClientLevel, Hop)}, for a crossing told without its table, whose blocks are {@code table}. When
	 * nobody knows them, as in the headphones, the Master is looked for beside the voie.
	 */
	private static HopSettings read(ClientLevel level, Hop hop, List<DevicePos> table) {
		MixerSettings voieBlock = settingsAt(level, hop.voieBlock());
		MixerSettings outBlock = settingsAt(level, hop.outBlock());
		VoieSettings voie = hop.voie() < voieBlock.voies().size() ? voieBlock.voies().get(hop.voie()) : VoieSettings.DEFAULT;
		AuxSettings aux = hop.outSlot() >= 0 && hop.outSlot() < outBlock.auxes().size()
				? outBlock.auxes().get(hop.outSlot()) : AuxSettings.DEFAULT;
		if (voieBlock.effects().isEmpty()) {
			return new HopSettings(voie, aux, outBlock.master());
		}
		List<Integer> dcas = settingsAt(level, table.isEmpty() ? master(level, hop.voieBlock()) : table.getLast()).master()
				.dcaDb();
		return new HopSettings(voie, aux, outBlock.master(), voie.effectDb(),
				Dca.amplitude(voie.processing().dcas(), dcas));
	}

	/** The Master of the table {@code block} belongs to; the block itself when it is not loaded. */
	private static DevicePos master(ClientLevel level, DevicePos block) {
		List<BlockPos> table = TableReader.tableBlocks(level, CableDevice.blockPos(block));
		return table.isEmpty() ? block : CableDevice.pos(table.getLast());
	}

	private static MixerSettings settingsAt(ClientLevel level, DevicePos pos) {
		return level.getBlockEntity(new BlockPos(pos.x(), pos.y(), pos.z())) instanceof MixerBlockEntity mixer
				? mixer.settings() : MixerSettings.DEFAULT;
	}
}
