package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.cable.NetworkPalette;
import com.ravecraft.mod.core.cable.SocketSpots;
import java.util.stream.IntStream;

/**
 * The back of a block as the sockets popup draws it: where each jack sits, on which side its label goes and in which
 * row. Positions are in pixels from the popup's top left; jacks are ranked from the left seen from behind, as on the
 * block (see {@link SocketSpots}).
 */
enum SocketRear {
	/** A media player: two outputs. */
	PLAYER("player"),
	/** An amplifier: inputs A and B, outputs A and B. */
	AMP("amp"),
	/** A mixer block: four voie inputs (or two and the Master outputs), and its Aux output below. */
	MIXER("mixer");

	private static final int[] AMP_JACK_X = {90, 104, 126, 140};
	private static final int[] PLAYER_JACK_X = {108, 122};
	// By socket: voie 1 L and R, voie 2 L and R, Aux, Master L and R; seen from behind, voie 2 (or the Master) is on
	// the left and the Aux sits low under voie 1, as SocketSpots places them.
	private static final int[] MIXER_JACK_X = {140, 126, 104, 90, 133, 104, 90};
	private static final int JACK_Y = 66;
	private static final int LOW_JACK_Y = 84;
	private static final int[] TWO_ROWS = {34, 82};
	private static final int[] FOUR_ROWS = {31, 54, 77, 100};
	private static final int MIXER_INPUTS = 4;

	private final String id;

	SocketRear(String id) {
		this.id = id;
	}

	/** The block's part of the socket names' keys. */
	String id() {
		return id;
	}

	/** The sockets drawn before the server's report comes: all of them, or a mixer's when it is not the Master. */
	IntStream sockets() {
		return IntStream.range(0, switch (this) {
			case PLAYER -> PLAYER_JACK_X.length;
			case AMP -> AMP_JACK_X.length;
			case MIXER -> MIXER_INPUTS + 1;
		});
	}

	/** Whether the block has inputs, labelled on the left. */
	boolean hasInputs() {
		return this != PLAYER;
	}

	/** Whether a socket is an output, labelled on the right. */
	boolean output(int socket) {
		return switch (this) {
			case PLAYER -> true;
			case AMP -> socket >= 2;
			case MIXER -> socket >= MIXER_INPUTS;
		};
	}

	/** The row of a socket's label on its side. */
	int row(int socket) {
		return switch (this) {
			case PLAYER -> socket;
			case AMP -> socket % 2;
			case MIXER -> socket >= MIXER_INPUTS ? socket - MIXER_INPUTS : socket;
		};
	}

	/** The top of a label row. */
	int labelY(int row) {
		return (this == MIXER ? FOUR_ROWS : TWO_ROWS)[row];
	}

	/** A jack's left edge. */
	int jackX(int socket) {
		return switch (this) {
			case PLAYER -> PLAYER_JACK_X[SocketSpots.playerRearRank(socket)];
			case AMP -> AMP_JACK_X[SocketSpots.ampRearRank(socket)];
			case MIXER -> MIXER_JACK_X[socket];
		};
	}

	/** A jack's top: a mixer's Aux sits lower. */
	int jackY(int socket) {
		return aux(socket) ? LOW_JACK_Y : JACK_Y;
	}

	/** Whether a socket is a mixer's Aux output. */
	private boolean aux(int socket) {
		return this == MIXER && socket == MIXER_INPUTS;
	}

	/** The line under an output, in the colour of what leaves there, as on the block: green for an Aux, else copper. */
	int outputColor(int socket) {
		return aux(socket) ? VoieStrip.GREEN : SpeakerSprites.COPPER;
	}

	/** A jack's ring and a label's name colour: orange for A and left, blue for B and right, green for an Aux. */
	int color(int socket) {
		if (aux(socket)) {
			return VoieStrip.GREEN;
		}
		boolean right = switch (this) {
			case PLAYER -> socket == 1;
			case AMP -> socket % 2 == 1;
			case MIXER -> socket < MIXER_INPUTS ? socket % 2 == 1 : socket == MIXER_INPUTS + 2;
		};
		return right ? NetworkPalette.BLUE : NetworkPalette.ORANGE;
	}
}
