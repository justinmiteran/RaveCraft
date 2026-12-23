package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.core.cable.network.ChainPlace;
import com.ravecraft.mod.core.cable.network.NetworkSnapshot;
import com.ravecraft.mod.core.cable.signal.Mute;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * What the network tester shows of the system a player selected.
 *
 * @param devices its devices
 * @param wires its cables
 * @param summary what the tester sums up
 */
public record NetworkView(List<Entry> devices, List<NetworkSnapshot.Wire> wires, NetworkSnapshot.Summary summary) {
	/**
	 * One device of the system.
	 *
	 * @param pos where it stands
	 * @param nameKey the translation key of its name
	 * @param rank its rank in its chain
	 * @param player whether it is a media player
	 * @param place where it sits on the outputs of the media player
	 * @param amp whether it is an amplifier
	 * @param processor whether it is a system processor
	 * @param splitter whether it is a line splitter
	 * @param mute why a speaker is silent, {@link Mute#NONE} if it sounds or is not a speaker
	 */
	public record Entry(BlockPos pos, String nameKey, int rank, boolean player, ChainPlace place, boolean amp,
			boolean processor, boolean splitter, Mute mute) {
		/**
		 * Keeps an immutable copy of the position.
		 *
		 * @param pos where it stands
		 * @param nameKey the translation key of its name
		 * @param rank its rank in its chain
		 * @param player whether it is a media player
		 * @param place where it sits on the outputs of the media player
		 * @param amp whether it is an amplifier
		 * @param processor whether it is a system processor
		 * @param splitter whether it is a line splitter
		 * @param mute why a speaker is silent, {@link Mute#NONE} if it sounds or is not a speaker
		 */
		public Entry {
			pos = pos.immutable();
		}
	}

	/**
	 * Copies the lists.
	 *
	 * @param devices its devices
	 * @param wires its cables
	 * @param summary what the tester sums up
	 */
	public NetworkView {
		devices = List.copyOf(devices);
		wires = List.copyOf(wires);
	}
}
