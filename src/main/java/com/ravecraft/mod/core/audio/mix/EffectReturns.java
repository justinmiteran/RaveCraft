package com.ravecraft.mod.core.audio.mix;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Lists the effects an output of a table plays. An analog table counts as one effect: its reverb. */
public final class EffectReturns {
	private EffectReturns() {
	}

	/**
	 * The effects that the output of a crossing plays, numbered as the voies send to them.
	 *
	 * @param tap a crossing to the Master or to an Aux
	 * @param table the blocks of its table from the left, the Master last
	 * @param at the settings of a block; a block not loaded has no effects, and keeps its places, silent
	 * @return the effects, in order
	 */
	public static List<EffectReturn> of(Hop tap, List<DevicePos> table, Function<DevicePos, MixerSettings> at) {
		if (table.stream().allMatch(block -> at.apply(block).effects().isEmpty())) {
			return analog(table.getLast(), tap.out(), at.apply(table.getLast()).master());
		}
		List<AuxSettings> auxes = at.apply(tap.outBlock()).auxes();
		AuxSettings aux = tap.outSlot() < auxes.size() ? auxes.get(tap.outSlot()) : AuxSettings.DEFAULT;
		List<EffectReturn> returns = new ArrayList<>();
		for (DevicePos block : table) {
			List<EffectSettings> effects = at.apply(block).effects();
			for (int slot = 0; slot < MixerModel.DIGITAL.effects(); slot++) {
				boolean there = slot < effects.size();
				EffectSettings effect = there ? effects.get(slot) : EffectSettings.fresh(slot);
				int level = tap.out() == HopOut.AUX ? aux.effectDb().get(returns.size()) : effect.returnDb();
				returns.add(new EffectReturn(block, slot, effect, there ? level : DbStep.OFF));
			}
		}
		return List.copyOf(returns);
	}

	/**
	 * The reverb of an analog table, which comes back into the Master only.
	 *
	 * @param master the Master block
	 * @param out the output that plays it
	 * @param settings the Master settings
	 * @return that one effect
	 */
	static List<EffectReturn> analog(DevicePos master, HopOut out, MasterSettings settings) {
		return List.of(new EffectReturn(master, 0, EffectSettings.fresh(0).withReverb(settings.reverb()),
				out == HopOut.AUX ? DbStep.OFF : settings.returnDb()));
	}
}
