package com.ravecraft.mod.block;

import com.ravecraft.mod.core.amp.AmpMode;
import net.minecraft.util.StringRepresentable;

/** The mode an amplifier's rear shows: which sockets its dots mark as used. */
public enum AmpRear implements StringRepresentable {
	STEREO,
	PARALLEL,
	BRIDGED;

	/**
	 * The rear of an amplifier in {@code mode}.
	 *
	 * @param mode the mode
	 * @return its rear
	 */
	public static AmpRear of(AmpMode mode) {
		return values()[mode.ordinal()];
	}

	/**
	 * The mode's id.
	 *
	 * @return the name used in the block state
	 */
	@Override
	public String getSerializedName() {
		return AmpMode.values()[ordinal()].id();
	}
}
