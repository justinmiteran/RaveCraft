package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.Hop;
import com.ravecraft.mod.core.cable.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.VoieSettings;

/**
 * The gain of one crossing of a mixer table, after the voie's filters: mute, fader, balance and send, as a real analog
 * table orders them. Pre-fader sends ignore the mute and the fader; an Aux is mono, so a stereo voie sends half of each
 * side to it.
 */
public final class HopGain {
	private static final double HALF = 0.5;

	private HopGain() {
	}

	/**
	 * The linear gain of a hop.
	 *
	 * @param voie the settings of the voie it enters
	 * @param hop the hop
	 * @param aux the settings of the Aux it leaves by; ignored for the Master
	 * @param master the Master settings of its table; ignored for an Aux
	 * @return the amplitude, 0 when silent
	 */
	public static double of(VoieSettings voie, Hop hop, AuxSettings aux, MasterSettings master) {
		return switch (hop.out()) {
			case MASTER_L -> master(voie, 0, master);
			case MASTER_R -> master(voie, 1, master);
			case AUX -> aux(voie, hop, aux);
		};
	}

	/**
	 * The voie's fader alone, as its meter reads it: silent when muted, the balance aside.
	 *
	 * @param voie the voie
	 * @return the amplitude
	 */
	public static double fader(VoieSettings voie) {
		return voie.mute() ? 0 : DbStep.amplitude(voie.faderDb());
	}

	/**
	 * How much of a hop's signal, before its fader, comes back from the table's reverb: sent after the fader and the
	 * mute, the balance aside, and returned into the Master. Only the hops to the Master feed it.
	 *
	 * @param voie the settings of the voie it enters
	 * @param hop the hop
	 * @param master the Master settings of its table
	 * @return the amplitude, 0 when silent
	 */
	public static double reverb(VoieSettings voie, Hop hop, MasterSettings master) {
		if (hop.out() == HopOut.AUX) {
			return 0;
		}
		return fader(voie) * DbStep.amplitude(voie.revDb()) * DbStep.amplitude(master.returnDb())
				* DbStep.amplitude(master.levelDb());
	}

	private static double master(VoieSettings voie, int side, MasterSettings master) {
		if (voie.mute()) {
			return 0;
		}
		return DbStep.amplitude(voie.faderDb()) * balance(voie, side) * DbStep.amplitude(master.levelDb());
	}

	private static double aux(VoieSettings voie, Hop hop, AuxSettings aux) {
		int send = hop.send() < 0 || hop.send() >= voie.sends().size() ? DbStep.OFF : voie.sends().get(hop.send());
		double level = DbStep.amplitude(send) * DbStep.amplitude(aux.levelDb());
		if (aux.preFader()) {
			return level * (hop.monoCopy() ? 1 : HALF);
		}
		if (voie.mute()) {
			return 0;
		}
		double pan = hop.monoCopy() ? (balance(voie, 0) + balance(voie, 1)) / 2 : balance(voie, hop.side()) * HALF;
		return level * DbStep.amplitude(voie.faderDb()) * pan;
	}

	/**
	 * How much of one side the balance lets through: full on its own side, fading out as the balance turns away.
	 *
	 * @param voie the voie
	 * @param side 0 for left, 1 for right
	 * @return from 0 to 1
	 */
	static double balance(VoieSettings voie, int side) {
		double b = voie.balance() / (double) VoieSettings.MAX_BALANCE;
		return side == 0 ? Math.min(1, 1 - b) : Math.min(1, 1 + b);
	}
}
