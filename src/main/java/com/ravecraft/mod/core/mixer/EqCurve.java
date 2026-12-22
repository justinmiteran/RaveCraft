package com.ravecraft.mod.core.mixer;

import com.ravecraft.mod.core.audio.dsp.Biquad;
import java.util.List;
import java.util.stream.IntStream;


/** What the equalizer and the low cut of a digital mixer do to each frequency, to draw them. */
public final class EqCurve {
	/** The Q of the two filters in a row that make the low cut: 24 dB per octave, 6 dB down at its frequency. */
	public static final double CUT_Q = Math.sqrt(0.5);
	/** Past this Q, a shelf would bump before its slope. */
	private static final double MAX_SHELF_Q = 1;
	private static final double HUNDREDTHS = 100;
	private static final double SAMPLE_RATE = 48_000;
	private static final int POINTS = 12;

	private final List<Biquad> bands;
	private final Biquad cut = new Biquad(SAMPLE_RATE);
	private final boolean cutOn;

	/**
	 * The curve of a voie.
	 *
	 * @param voie its settings
	 */
	public EqCurve(VoieSettings voie) {
		this(voie.processing().bands(), voie.lowCut(), voie.processing().cutHz());
	}

	/**
	 * The curve of an output: it has no low cut.
	 *
	 * @param bands its equalizer's bands
	 */
	public EqCurve(List<EqBand> bands) {
		this(bands, false, VoieProcessing.FRESH_CUT);
	}

	private EqCurve(List<EqBand> settings, boolean lowCut, int cutHz) {
		bands = IntStream.range(0, settings.size()).filter(i -> settings.get(i).gainDb() != 0).mapToObj(i -> {
			Biquad filter = new Biquad(SAMPLE_RATE);
			aim(filter, i, settings.get(i), 1);
			return filter;
		}).toList();
		cutOn = lowCut;
		cut.aim(Biquad.Shape.LOW_CUT, cutHz, 0, CUT_Q, 1);
	}

	/**
	 * Sets a filter to what a band asks for.
	 *
	 * @param filter the filter
	 * @param index the band's place, from 0: the first shelf is a low one, the last a high one
	 * @param band the band
	 * @param samples over how many samples the filter glides there
	 */
	public static void aim(Biquad filter, int index, EqBand band, int samples) {
		double q = band.qHundredths() / HUNDREDTHS;
		if (band.shelf()) {
			Biquad.Shape side = index == 0 ? Biquad.Shape.LOW_SHELF : Biquad.Shape.HIGH_SHELF;
			filter.aim(side, band.hz(), band.gainDb(), Math.min(q, MAX_SHELF_Q), samples);
		} else {
			filter.aim(Biquad.Shape.BELL, band.hz(), band.gainDb(), q, samples);
		}
	}

	/**
	 * The frequency at a place across the curve, where each octave is as wide as the others.
	 *
	 * @param place from 0, 20 Hz, to 1, 20 kHz
	 * @return the frequency, in hertz
	 */
	public static double hz(double place) {
		return EqBand.MIN_HZ * Math.pow((double) EqBand.MAX_HZ / EqBand.MIN_HZ, place);
	}

	/**
	 * Where a frequency is across the curve: the inverse of {@link #hz}.
	 *
	 * @param hz the frequency, in hertz
	 * @return its place, from 0 to 1
	 */
	public static double place(double hz) {
		return Math.log(hz / EqBand.MIN_HZ) / Math.log((double) EqBand.MAX_HZ / EqBand.MIN_HZ);
	}

	/**
	 * The gain of a frequency, the low cut included when it is on.
	 *
	 * @param hz the frequency, in hertz
	 * @return its gain, in decibels
	 */
	public double db(double hz) {
		return equalizer(hz) + (cutOn ? 2 * cut.responseDb(hz) : 0);
	}

	private double equalizer(double hz) {
		double db = 0;
		for (Biquad band : bands) {
			db += band.responseDb(hz);
		}
		return db;
	}

	/**
	 * The equalizer's value furthest from 0 in a range, without the low cut.
	 *
	 * @param fromHz the lowest frequency, in hertz
	 * @param toHz the highest
	 * @return its gain there, in decibels
	 */
	public double strongest(double fromHz, double toHz) {
		double strongest = 0;
		for (int i = 0; i < POINTS; i++) {
			double db = equalizer(fromHz * Math.pow(toHz / fromHz, i / (POINTS - 1.0)));
			strongest = Math.abs(db) > Math.abs(strongest) ? db : strongest;
		}
		return strongest;
	}
}
