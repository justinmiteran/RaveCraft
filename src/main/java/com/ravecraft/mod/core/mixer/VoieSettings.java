package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.MixerTables;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


/**
 * What a player sets on one stereo voie of a mixer.
 *
 * @param gainDb the input gain, from -{@link #MAX_GAIN} to {@link #MAX_GAIN}
 * @param lowCut whether the low cut is on, at {@link VoieProcessing#cutHz}
 * @param lowDb the 80 Hz band, from -{@link #MAX_EQ} to {@link #MAX_EQ}
 * @param midDb the 2.5 kHz band
 * @param highDb the 12 kHz band
 * @param balance from -{@link #MAX_BALANCE} (left) to {@link #MAX_BALANCE} (right)
 * @param sends one {@link DbStep} per Aux of the table, {@link #MAX_SENDS} of them
 * @param mute whether the voie is muted
 * @param faderDb the fader, a {@link DbStep}
 * @param revDb the send to an analog table's reverb, after the fader, a {@link DbStep}
 * @param processing what only a digital mixer does
 * @param effectDb the send to each effect of a digital table, after the fader, {@link #MAX_EFFECTS} of them
 */
public record VoieSettings(int gainDb, boolean lowCut, int lowDb, int midDb, int highDb, int balance, List<Integer> sends,
		boolean mute, int faderDb, int revDb, VoieProcessing processing, List<Integer> effectDb) {
	/** The widest input gain, in decibels. */
	public static final int MAX_GAIN = 20;
	/** The widest EQ boost or cut, in decibels. */
	public static final int MAX_EQ = 15;
	/** The balance step fully on one side. */
	public static final int MAX_BALANCE = 10;
	/** How many Aux a table can have, so how many sends a voie keeps. */
	public static final int MAX_SENDS = MixerTables.MAX_BLOCKS * MixerModel.ANALOG.auxes();
	/** How many effects a table can have, so how many effect sends a voie and returns an Aux keep. */
	public static final int MAX_EFFECTS = MixerTables.MAX_BLOCKS * MixerModel.DIGITAL.effects();
	/** A fresh voie: flat, centred, nothing sent to the Aux or the effects, fader at 0 dB. */
	public static final VoieSettings DEFAULT = new VoieSettings(0, false, 0, 0, 0, 0, List.of(), false, 0, DbStep.OFF,
			VoieProcessing.DEFAULT, List.of());

	/** Clamps every field and pads or cuts the sends. */
	public VoieSettings {
		gainDb = Math.clamp(gainDb, -MAX_GAIN, MAX_GAIN);
		lowDb = Math.clamp(lowDb, -MAX_EQ, MAX_EQ);
		midDb = Math.clamp(midDb, -MAX_EQ, MAX_EQ);
		highDb = Math.clamp(highDb, -MAX_EQ, MAX_EQ);
		balance = Math.clamp(balance, -MAX_BALANCE, MAX_BALANCE);
		sends = fitSends(sends);
		faderDb = DbStep.clamp(faderDb);
		revDb = DbStep.clamp(revDb);
		effectDb = fitLevels(effectDb, MAX_EFFECTS);
	}

	/** One level per Aux a table can have: what is missing is off. */
	static List<Integer> fitSends(List<Integer> sends) {
		return fitLevels(sends, MAX_SENDS);
	}

	/** A list of {@code size} levels: what is missing is off. */
	static List<Integer> fitLevels(List<Integer> levels, int size) {
		List<Integer> out = new ArrayList<>(Collections.nCopies(size, DbStep.OFF));
		for (int i = 0; i < Math.min(levels.size(), size); i++) {
			out.set(i, DbStep.clamp(levels.get(i)));
		}
		return List.copyOf(out);
	}

	/** These levels with one replaced; the same ones when out of range. */
	static List<Integer> withLevel(List<Integer> levels, int index, int value) {
		if (index < 0 || index >= levels.size()) {
			return levels;
		}
		List<Integer> next = new ArrayList<>(levels);
		next.set(index, value);
		return next;
	}

	/**
	 * These settings with another gain.
	 *
	 * @param value the gain
	 * @return the new settings
	 */
	public VoieSettings withGain(int value) {
		return new VoieSettings(value, lowCut, lowDb, midDb, highDb, balance, sends, mute, faderDb, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with the low cut on or off.
	 *
	 * @param value whether it is on
	 * @return the new settings
	 */
	public VoieSettings withLowCut(boolean value) {
		return new VoieSettings(gainDb, value, lowDb, midDb, highDb, balance, sends, mute, faderDb, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with another low band.
	 *
	 * @param value the band
	 * @return the new settings
	 */
	public VoieSettings withLow(int value) {
		return new VoieSettings(gainDb, lowCut, value, midDb, highDb, balance, sends, mute, faderDb, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with another mid band.
	 *
	 * @param value the band
	 * @return the new settings
	 */
	public VoieSettings withMid(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, value, highDb, balance, sends, mute, faderDb, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with another high band.
	 *
	 * @param value the band
	 * @return the new settings
	 */
	public VoieSettings withHigh(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, value, balance, sends, mute, faderDb, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with another balance.
	 *
	 * @param value the balance
	 * @return the new settings
	 */
	public VoieSettings withBalance(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, value, sends, mute, faderDb, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with another send to one Aux.
	 *
	 * @param aux the Aux, from 0; ignored past {@link #MAX_SENDS}
	 * @param value the send level
	 * @return the new settings
	 */
	public VoieSettings withSend(int aux, int value) {
		return withSends(withLevel(sends, aux, value));
	}

	/**
	 * These settings with other sends.
	 *
	 * @param value the send level to each Aux, padded or cut to {@link #MAX_SENDS}
	 * @return the new settings
	 */
	public VoieSettings withSends(List<Integer> value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, value, mute, faderDb, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with another send to the reverb.
	 *
	 * @param value the send level
	 * @return the new settings
	 */
	public VoieSettings withRev(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, mute, faderDb, value,
				processing, effectDb);
	}

	/**
	 * These settings muted or not.
	 *
	 * @param value whether the voie is muted
	 * @return the new settings
	 */
	public VoieSettings withMute(boolean value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, value, faderDb, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with another fader.
	 *
	 * @param value the fader
	 * @return the new settings
	 */
	public VoieSettings withFader(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, mute, value, revDb,
				processing, effectDb);
	}

	/**
	 * These settings with another digital processing.
	 *
	 * @param value the processing
	 * @return the new settings
	 */
	public VoieSettings withProcessing(VoieProcessing value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, mute, faderDb, revDb, value,
				effectDb);
	}

	/**
	 * These settings with another send to one effect.
	 *
	 * @param effect the effect in the table, from 0; ignored when out of range
	 * @param value the send level
	 * @return the new settings
	 */
	public VoieSettings withEffect(int effect, int value) {
		return withEffects(withLevel(effectDb, effect, value));
	}

	/**
	 * These settings with other sends to the effects.
	 *
	 * @param value the send level to each effect, padded or cut to {@link #MAX_EFFECTS}
	 * @return the new settings
	 */
	public VoieSettings withEffects(List<Integer> value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, mute, faderDb, revDb, processing,
				value);
	}

	/**
	 * These settings without what a model has no control for.
	 *
	 * @param model the mixer's model
	 * @return the fitted settings
	 */
	VoieSettings fit(MixerModel model) {
		return model == MixerModel.DIGITAL ? withLow(0).withMid(0).withHigh(0)
				: withProcessing(VoieProcessing.DEFAULT).withEffects(List.of());
	}
}
