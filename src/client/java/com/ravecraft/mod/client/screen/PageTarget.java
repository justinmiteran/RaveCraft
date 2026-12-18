package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.OutputProcessing;
import com.ravecraft.mod.core.mixer.TableStrip;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * What a page of the digital mixer edits.
 *
 * @param get reads the settings
 * @param set changes them
 * @param name what its controls' hints call it
 * @param <T> the settings
 */
record PageTarget<T>(Supplier<T> get, Consumer<T> set, Object name) {
	/** The treatments of a voie, which the hints call by its number. */
	static PageTarget<VoieProcessing> voie(MixerTable table, int voie) {
		return new PageTarget<>(() -> table.voie(voie).processing(),
				value -> table.setVoie(voie, table.voie(voie).withProcessing(value)), voie + 1);
	}

	/** The treatments of an Aux or of the Master. */
	static PageTarget<OutputProcessing> output(MixerTable table, TableStrip strip) {
		if (strip.kind() == TableStrip.Kind.MASTER) {
			return new PageTarget<>(() -> table.master().processing(),
					value -> table.setMaster(table.master().withProcessing(value)), MixerText.strip(strip));
		}
		int aux = strip.index();
		return new PageTarget<>(() -> table.aux(aux).processing(),
				value -> table.setAux(aux, table.aux(aux).withProcessing(value)), MixerText.strip(strip));
	}

	/** An effect of the table, which the hints call by its number. */
	static PageTarget<EffectSettings> effect(MixerTable table, int effect) {
		return new PageTarget<>(() -> table.effect(effect), value -> table.setEffect(effect, value), effect + 1);
	}

	/** The settings as they are now. */
	T now() {
		return get.get();
	}

	/** Changes the settings as they are now. */
	void change(UnaryOperator<T> change) {
		set.accept(change.apply(now()));
	}
}
