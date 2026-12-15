package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.audio.mix.HopSettings;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.RoutedPath;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
		Map<Hop, HopSettings> now = new HashMap<>();
		for (RenderSession session : sessions) {
			session.outputs().stream().map(RenderOutput::paths).flatMap(List::stream).map(RoutedPath::hops)
					.flatMap(List::stream).forEach(hop -> now.computeIfAbsent(hop, each -> read(level, each)));
		}
		settings = Map.copyOf(now);
	}

	/** Any thread: the settings of a crossing, or null when no stream crosses it as last read. */
	@Nullable HopSettings of(Hop hop) {
		return settings.get(hop);
	}

	/** Client thread: what {@code hop} reads from its tables in {@code level}; a block not loaded reads as fresh. */
	static HopSettings read(ClientLevel level, Hop hop) {
		MixerSettings voieBlock = settingsAt(level, hop.voieBlock());
		MixerSettings outBlock = settingsAt(level, hop.outBlock());
		VoieSettings voie = hop.voie() < voieBlock.voies().size() ? voieBlock.voies().get(hop.voie()) : VoieSettings.DEFAULT;
		AuxSettings aux = hop.outSlot() >= 0 && hop.outSlot() < outBlock.auxes().size()
				? outBlock.auxes().get(hop.outSlot()) : AuxSettings.DEFAULT;
		return new HopSettings(voie, aux, outBlock.master());
	}

	private static MixerSettings settingsAt(ClientLevel level, DevicePos pos) {
		return level.getBlockEntity(new BlockPos(pos.x(), pos.y(), pos.z())) instanceof MixerBlockEntity mixer
				? mixer.settings() : MixerSettings.DEFAULT;
	}
}
