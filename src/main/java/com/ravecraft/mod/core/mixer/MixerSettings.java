package com.ravecraft.mod.core.mixer;

import java.util.ArrayList;
import java.util.List;

import com.ravecraft.mod.core.cable.MixerModel;
import com.ravecraft.mod.core.cable.MixerTables;

/**
 * Everything a mixer block keeps: the settings of its own voies and Aux, and the Master's, used only while it is the Master.
 *
 * @param voies one per voie of the block
 * @param auxes one per Aux of the block
 * @param master the Master section
 */
public record MixerSettings(List<VoieSettings> voies, List<AuxSettings> auxes, MasterSettings master) {
	/** The most voies or Aux a block's settings keep, so that what a forged item carries can always be sent. */
	public static final int MAX_ENTRIES = MixerTables.MAX_BLOCKS;
	/** A fresh analog block. */
	public static final MixerSettings DEFAULT = defaults(MixerModel.ANALOG);

	/** Copies the lists, cut to {@link #MAX_ENTRIES}. */
	public MixerSettings {
		voies = List.copyOf(voies.subList(0, Math.min(voies.size(), MAX_ENTRIES)));
		auxes = List.copyOf(auxes.subList(0, Math.min(auxes.size(), MAX_ENTRIES)));
	}

	/**
	 * The settings of a fresh block of a model.
	 *
	 * @param model the model
	 * @return its default settings
	 */
	public static MixerSettings defaults(MixerModel model) {
		return new MixerSettings(List.of(), List.of(), MasterSettings.DEFAULT).fit(model);
	}

	/**
	 * These settings padded with defaults or cut to a model's voies and Aux, without the treatments it has no control for.
	 *
	 * @param model the model
	 * @return the fitted settings
	 */
	public MixerSettings fit(MixerModel model) {
		List<VoieSettings> fitted = voies.stream().map(voie -> voie.fit(model)).toList();
		return new MixerSettings(resize(fitted, model.voies(), VoieSettings.DEFAULT),
				resize(auxes, model.auxes(), AuxSettings.DEFAULT), master);
	}

	private static <T> List<T> resize(List<T> list, int size, T pad) {
		List<T> out = new ArrayList<>(list.subList(0, Math.min(size, list.size())));
		while (out.size() < size) {
			out.add(pad);
		}
		return out;
	}

	/**
	 * These settings with one voie replaced.
	 *
	 * @param index the voie, from 0; ignored when out of range
	 * @param value its settings
	 * @return the new settings
	 */
	public MixerSettings withVoie(int index, VoieSettings value) {
		return index < 0 || index >= voies.size() ? this : new MixerSettings(replace(voies, index, value), auxes, master);
	}

	/**
	 * These settings with one Aux replaced.
	 *
	 * @param index the Aux, from 0; ignored when out of range
	 * @param value its settings
	 * @return the new settings
	 */
	public MixerSettings withAux(int index, AuxSettings value) {
		return index < 0 || index >= auxes.size() ? this : new MixerSettings(voies, replace(auxes, index, value), master);
	}

	/**
	 * These settings with another Master.
	 *
	 * @param value the Master settings
	 * @return the new settings
	 */
	public MixerSettings withMaster(MasterSettings value) {
		return new MixerSettings(voies, auxes, value);
	}

	private static <T> List<T> replace(List<T> list, int index, T value) {
		List<T> out = new ArrayList<>(list);
		out.set(index, value);
		return out;
	}
}
