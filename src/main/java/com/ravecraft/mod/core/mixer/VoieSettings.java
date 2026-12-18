package com.ravecraft.mod.core.mixer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.ravecraft.mod.core.cable.MixerModel;
import com.ravecraft.mod.core.cable.MixerTables;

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
 * @param revDb the send to the table's reverb, after the fader, a {@link DbStep}
 * @param processing what only a digital mixer does
 */
public record VoieSettings(int gainDb, boolean lowCut, int lowDb, int midDb, int highDb, int balance, List<Integer> sends,
		boolean mute, int faderDb, int revDb, VoieProcessing processing) {
	/** The widest input gain, in decibels. */
	public static final int MAX_GAIN = 20;
	/** The widest EQ boost or cut, in decibels. */
	public static final int MAX_EQ = 15;
	/** The balance step fully on one side. */
	public static final int MAX_BALANCE = 10;
	/** How many Aux a table can have, so how many sends a voie keeps. */
	public static final int MAX_SENDS = MixerTables.MAX_BLOCKS * MixerModel.ANALOG.auxes();
	/** A fresh voie: flat, centred, nothing sent to the Aux or the reverb, fader at 0 dB. */
	public static final VoieSettings DEFAULT = new VoieSettings(0, false, 0, 0, 0, 0, List.of(), false, 0, DbStep.OFF,
			VoieProcessing.DEFAULT);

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
	}

	/** One level per Aux a table can have: what is missing is off. */
	static List<Integer> fitSends(List<Integer> sends) {
		List<Integer> out = new ArrayList<>(Collections.nCopies(MAX_SENDS, DbStep.OFF));
		for (int i = 0; i < Math.min(sends.size(), MAX_SENDS); i++) {
			out.set(i, DbStep.clamp(sends.get(i)));
		}
		return List.copyOf(out);
	}

	/**
	 * These settings with another gain.
	 *
	 * @param value the gain
	 * @return the new settings
	 */
	public VoieSettings withGain(int value) {
		return new VoieSettings(value, lowCut, lowDb, midDb, highDb, balance, sends, mute, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with the low cut on or off.
	 *
	 * @param value whether it is on
	 * @return the new settings
	 */
	public VoieSettings withLowCut(boolean value) {
		return new VoieSettings(gainDb, value, lowDb, midDb, highDb, balance, sends, mute, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with another low band.
	 *
	 * @param value the band
	 * @return the new settings
	 */
	public VoieSettings withLow(int value) {
		return new VoieSettings(gainDb, lowCut, value, midDb, highDb, balance, sends, mute, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with another mid band.
	 *
	 * @param value the band
	 * @return the new settings
	 */
	public VoieSettings withMid(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, value, highDb, balance, sends, mute, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with another high band.
	 *
	 * @param value the band
	 * @return the new settings
	 */
	public VoieSettings withHigh(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, value, balance, sends, mute, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with another balance.
	 *
	 * @param value the balance
	 * @return the new settings
	 */
	public VoieSettings withBalance(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, value, sends, mute, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with another send to one Aux.
	 *
	 * @param aux the Aux, from 0; ignored past {@link #MAX_SENDS}
	 * @param value the send level
	 * @return the new settings
	 */
	public VoieSettings withSend(int aux, int value) {
		if (aux < 0 || aux >= MAX_SENDS) {
			return this;
		}
		List<Integer> next = new ArrayList<>(sends);
		next.set(aux, value);
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, next, mute, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with other sends.
	 *
	 * @param value the send level to each Aux, padded or cut to {@link #MAX_SENDS}
	 * @return the new settings
	 */
	public VoieSettings withSends(List<Integer> value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, value, mute, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with another send to the reverb.
	 *
	 * @param value the send level
	 * @return the new settings
	 */
	public VoieSettings withRev(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, mute, faderDb, value,
				processing);
	}

	/**
	 * These settings muted or not.
	 *
	 * @param value whether the voie is muted
	 * @return the new settings
	 */
	public VoieSettings withMute(boolean value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, value, faderDb, revDb,
				processing);
	}

	/**
	 * These settings with another fader.
	 *
	 * @param value the fader
	 * @return the new settings
	 */
	public VoieSettings withFader(int value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, mute, value, revDb,
				processing);
	}

	/**
	 * These settings with another digital processing.
	 *
	 * @param value the processing
	 * @return the new settings
	 */
	public VoieSettings withProcessing(VoieProcessing value) {
		return new VoieSettings(gainDb, lowCut, lowDb, midDb, highDb, balance, sends, mute, faderDb, revDb, value);
	}

	/**
	 * These settings without what a model has no control for.
	 *
	 * @param model the mixer's model
	 * @return the fitted settings
	 */
	VoieSettings fit(MixerModel model) {
		return model == MixerModel.DIGITAL ? withLow(0).withMid(0).withHigh(0) : withProcessing(VoieProcessing.DEFAULT);
	}
}
