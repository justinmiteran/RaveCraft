package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.audio.mix.MixSignal.BusKey;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.mixer.MasterSettings;
import java.util.List;
import java.util.Map;

/** The effects of the analog tables of a {@link MixRig}. */
final class AnalogRig {
	private AnalogRig() {
	}

	/** The reverb of a table, with the Master settings of the crossings to that output. */
	static List<EffectReturn> effects(Map<Hop, HopSettings> settings, BusKey key) {
		MasterSettings master = settings.entrySet().stream().filter(each -> BusKey.of(each.getKey()).equals(key))
				.map(each -> each.getValue().master()).findFirst().orElse(MasterSettings.DEFAULT);
		return EffectReturns.analog(key.block(), key.out(), master);
	}
}
