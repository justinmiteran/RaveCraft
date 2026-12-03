package com.ravecraft.mod.client.audio.render;

/** What the audio thread found and measured, published for the debug screen. Written by the audio thread only. */
final class AudioThreadStats {
	private volatile boolean efxActive;
	private volatile int efxSends;
	private volatile double stepAverageMs;
	private volatile double stepMaxMs;

	/** Audio thread: whether EFX runs, and with how many sends per source. */
	void publishEfx(boolean active, int sends) {
		efxActive = active;
		efxSends = sends;
	}

	/** Audio thread: the average and longest step times, in ms. */
	void publishStepTimes(double averageMs, double maxMs) {
		stepAverageMs = averageMs;
		stepMaxMs = maxMs;
	}

	boolean efxActive() {
		return efxActive;
	}

	int efxSends() {
		return efxSends;
	}

	double stepAverageMs() {
		return stepAverageMs;
	}

	double stepMaxMs() {
		return stepMaxMs;
	}
}
