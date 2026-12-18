package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.MixerTables;
import java.util.ArrayList;
import java.util.List;


/**
 * Everything a mixer block keeps: the settings of its own voies, Aux, Matrices and effects, and the Master's,
 * used only while it is the Master.
 *
 * @param voies one per voie of the block
 * @param auxes one per Aux of the block
 * @param matrices one per Matrix of the block
 * @param master the Master section
 * @param effects one per effect of the block
 */
public record MixerSettings(List<VoieSettings> voies, List<AuxSettings> auxes, List<MatrixSettings> matrices,
		MasterSettings master, List<EffectSettings> effects) {
	/** The most voies, Aux, Matrices or effects a block's settings keep, so that what a forged item carries can always be sent. */
	public static final int MAX_ENTRIES = MixerTables.MAX_BLOCKS;
	/** A fresh analog block. */
	public static final MixerSettings DEFAULT = defaults(MixerModel.ANALOG);

	/** Copies the lists, cut to {@link #MAX_ENTRIES}. */
	public MixerSettings {
		voies = List.copyOf(voies.subList(0, Math.min(voies.size(), MAX_ENTRIES)));
		auxes = List.copyOf(auxes.subList(0, Math.min(auxes.size(), MAX_ENTRIES)));
		matrices = List.copyOf(matrices.subList(0, Math.min(matrices.size(), MAX_ENTRIES)));
		effects = List.copyOf(effects.subList(0, Math.min(effects.size(), MAX_ENTRIES)));
	}

	/**
	 * The settings of a fresh block of a model.
	 *
	 * @param model the model
	 * @return its default settings
	 */
	public static MixerSettings defaults(MixerModel model) {
		return new MixerSettings(List.of(), List.of(), List.of(), MasterSettings.DEFAULT, List.of()).fit(model);
	}

	/**
	 * These settings padded with defaults or cut to a model's voies, Aux, Matrices and effects, without the treatments it has no
	 * control for.
	 *
	 * @param model the model
	 * @return the fitted settings
	 */
	public MixerSettings fit(MixerModel model) {
		List<VoieSettings> fitted = voies.stream().map(voie -> voie.fit(model)).toList();
		boolean treats = model == MixerModel.DIGITAL;
		List<AuxSettings> outs = treats ? auxes
				: auxes.stream().map(aux -> aux.withProcessing(OutputProcessing.DEFAULT).withEffects(List.of())).toList();
		List<EffectSettings> set = new ArrayList<>(effects.subList(0, Math.min(model.effects(), effects.size())));
		while (set.size() < model.effects()) {
			set.add(EffectSettings.fresh(set.size()));
		}
		return new MixerSettings(resize(fitted, model.voies(), VoieSettings.DEFAULT),
				resize(outs, model.auxes(), AuxSettings.DEFAULT),
				resize(matrices, model.matrices(), MatrixSettings.DEFAULT),
				treats ? master : master.withProcessing(OutputProcessing.DEFAULT), set);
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
		return index < 0 || index >= voies.size() ? this
				: new MixerSettings(replace(voies, index, value), auxes, matrices, master, effects);
	}

	/**
	 * These settings with one Aux replaced.
	 *
	 * @param index the Aux, from 0; ignored when out of range
	 * @param value its settings
	 * @return the new settings
	 */
	public MixerSettings withAux(int index, AuxSettings value) {
		return index < 0 || index >= auxes.size() ? this
				: new MixerSettings(voies, replace(auxes, index, value), matrices, master, effects);
	}

	/**
	 * These settings with one Matrix replaced.
	 *
	 * @param index the Matrix, from 0; ignored when out of range
	 * @param value its settings
	 * @return the new settings
	 */
	public MixerSettings withMatrix(int index, MatrixSettings value) {
		return index < 0 || index >= matrices.size() ? this
				: new MixerSettings(voies, auxes, replace(matrices, index, value), master, effects);
	}

	/**
	 * These settings with another Master.
	 *
	 * @param value the Master settings
	 * @return the new settings
	 */
	public MixerSettings withMaster(MasterSettings value) {
		return new MixerSettings(voies, auxes, matrices, value, effects);
	}

	/**
	 * These settings with one effect replaced.
	 *
	 * @param index the effect, from 0; ignored when out of range
	 * @param value its settings
	 * @return the new settings
	 */
	public MixerSettings withEffect(int index, EffectSettings value) {
		return index < 0 || index >= effects.size() ? this
				: new MixerSettings(voies, auxes, matrices, master, replace(effects, index, value));
	}

	private static <T> List<T> replace(List<T> list, int index, T value) {
		List<T> out = new ArrayList<>(list);
		out.set(index, value);
		return out;
	}
}
