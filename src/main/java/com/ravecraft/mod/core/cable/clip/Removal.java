package com.ravecraft.mod.core.cable.clip;

import java.util.List;

/**
 * What became of the cables of a device taken out of the graph.
 *
 * @param left the loose cables left plugged at the other devices
 * @param drops the cable items that fall at the device
 */
public record Removal(List<LooseCable> left, List<CableDrop> drops) {
	/** Copies the lists. */
	public Removal {
		left = List.copyOf(left);
		drops = List.copyOf(drops);
	}
}
