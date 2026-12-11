package com.ravecraft.mod.core.cable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Where the signal of a media player goes.
 *
 * @param fed the speakers that sound, output 0 first, nearest first
 * @param muted the speakers the signal reaches but that stay silent, with the reason
 * @param ampInputs the amplifier inputs that receive the player's signal
 */
public record Flow(List<Fed> fed, Map<DevicePos, Mute> muted, Set<SocketRef> ampInputs) {
	/**
	 * Copies the inputs.
	 *
	 * @param fed the speakers that sound
	 * @param muted the silent speakers
	 * @param ampInputs the amplifier inputs with a signal
	 */
	public Flow {
		fed = List.copyOf(fed);
		muted = Map.copyOf(muted);
		ampInputs = Set.copyOf(ampInputs);
	}

	/**
	 * The speakers of one output.
	 *
	 * @param socket the output
	 * @return its speakers, nearest first
	 */
	public List<DevicePos> output(int socket) {
		return fed.stream().filter(one -> one.output() == socket).map(Fed::pos).toList();
	}

	/**
	 * Every speaker that sounds.
	 *
	 * @return the speakers of output 0, then those of output 1
	 */
	public List<DevicePos> speakers() {
		return fed.stream().map(Fed::pos).toList();
	}

	/**
	 * Whether a speaker sounds, and if not, why.
	 *
	 * @param pos the speaker
	 * @return {@link Mute#NONE} if it sounds, {@link Mute#NO_PLAYER} if the signal never reaches it
	 */
	public Mute mute(DevicePos pos) {
		if (fed.stream().anyMatch(one -> one.pos().equals(pos))) {
			return Mute.NONE;
		}
		return muted.getOrDefault(pos, Mute.NO_PLAYER);
	}

	/**
	 * The amplifiers whose given input receives the player's signal.
	 *
	 * @param input 0 for input A, 1 for input B
	 * @return their positions
	 */
	public Set<DevicePos> ampsWithSignal(int input) {
		return ampInputs.stream().filter(one -> one.socket() == input).map(SocketRef::pos).collect(Collectors.toSet());
	}
}
