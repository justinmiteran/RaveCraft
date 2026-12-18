package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.cable.device.MixerModel;
import java.util.ArrayList;
import java.util.List;

/**
 * The rear of a device as the sockets popup lays it out, seen from behind: its blocks side by side, each with its
 * groups of sockets. A player and an amplifier are one block; a mixer table has all of its blocks.
 *
 * @param id the device's part of the socket names' keys
 * @param blocks how many blocks it has
 * @param blockWidth the width of a block's frame, in pixels
 * @param rows how many rows of groups a block has
 * @param groups every group of sockets
 */
public record RearPlan(String id, int blocks, int blockWidth, int rows, List<Group> groups) {
	private static final int PLAYER_WIDTH = 64;
	private static final int PLAYER_X = 16;
	private static final int AMP_WIDTH = 104;
	private static final int AMP_IN_X = 14;
	private static final int AMP_OUT_X = 58;
	private static final int MIXER_WIDTH = 80;
	private static final int VOIE_X = 43;
	private static final int VOIE_PITCH = 38;
	private static final int AUX_X = 50;
	private static final int PAIR = 2;

	/** What a group's sockets are. */
	public enum Kind {
		/** An amplifier's inputs. */
		INPUTS("inputs"),
		/** The outputs of a player or an amplifier. */
		OUTPUTS("outputs"),
		/** A mixer voie's inputs. */
		VOIE("voie"),
		/** A mixer's Master outputs. */
		MASTER("master"),
		/** A mixer's Aux output. */
		AUX("aux"),
		/** A digital mixer's Matrix outputs. */
		MATRIX("matrix");

		private final String id;

		Kind(String id) {
			this.id = id;
		}

		/**
		 * The kind's part of its name's key.
		 *
		 * @return the id
		 */
		public String id() {
			return id;
		}
	}

	/**
	 * Sockets drawn together on one plate.
	 *
	 * @param kind what they are
	 * @param number the voie's, the Aux's or the Matrix's number across the table, from 1
	 * @param block their block, from the left seen from the front
	 * @param x the plate's left edge in its block's frame, in pixels
	 * @param row the group's row in its block
	 * @param sockets the socket numbers, from the left seen from behind: right (or B) then left (or A), or one Aux
	 */
	public record Group(Kind kind, int number, int block, int x, int row, List<Integer> sockets) {
		/**
		 * Copies the sockets.
		 *
		 * @param kind what they are
		 * @param number the number across the table
		 * @param block their block
		 * @param x the plate's left edge
		 * @param row the group's row
		 * @param sockets the socket numbers
		 */
		public Group {
			sockets = List.copyOf(sockets);
		}
	}

	/**
	 * Copies the groups.
	 *
	 * @param id the device's part of the socket names' keys
	 * @param blocks how many blocks it has
	 * @param blockWidth the width of a block's frame
	 * @param rows how many rows of groups a block has
	 * @param groups every group
	 */
	public RearPlan {
		groups = List.copyOf(groups);
	}

	/**
	 * A media player's rear.
	 *
	 * @return its plan
	 */
	public static RearPlan player() {
		return new RearPlan("player", 1, PLAYER_WIDTH, 1, List.of(pair(Kind.OUTPUTS, 1, 0, PLAYER_X, 0, 0)));
	}

	/**
	 * An amplifier's rear.
	 *
	 * @return its plan
	 */
	public static RearPlan amp() {
		return new RearPlan("amp", 1, AMP_WIDTH, 1, List.of(pair(Kind.INPUTS, 1, 0, AMP_IN_X, 0, 0),
				pair(Kind.OUTPUTS, 1, 0, AMP_OUT_X, 0, PAIR)));
	}

	/**
	 * A mixer table's rear: the voies of each block on top, the last one giving its place to the Master on the Master
	 * block, and its Matrix and its Aux below.
	 *
	 * @param model the model of its blocks
	 * @param blocks how many blocks it has
	 * @return its plan
	 */
	public static RearPlan mixer(MixerModel model, int blocks) {
		List<Group> groups = new ArrayList<>();
		int masterVoie = model.tableVoies(blocks);
		for (int voie = 0; voie <= masterVoie; voie++) {
			int slot = voie % model.voies();
			int x = VOIE_X - slot * VOIE_PITCH;
			int block = voie / model.voies();
			groups.add(voie == masterVoie ? pair(Kind.MASTER, 1, block, x, 0, model.masterLeft())
					: pair(Kind.VOIE, voie + 1, block, x, 0, slot * PAIR));
		}
		for (int aux = 0; aux < blocks * model.auxes(); aux++) {
			groups.add(new Group(Kind.AUX, aux + 1, aux / model.auxes(), AUX_X, 1,
					List.of(model.auxSocket(aux % model.auxes()))));
		}
		for (int matrix = 0; matrix < blocks * model.matrices(); matrix++) {
			groups.add(pair(Kind.MATRIX, matrix + 1, matrix / model.matrices(), VOIE_X - VOIE_PITCH, 1,
					model.matrixLeft() + matrix % model.matrices() * PAIR));
		}
		return new RearPlan("mixer", blocks, MIXER_WIDTH, 2, groups);
	}

	/** A stereo pair on row {@code row}, its left (or A) socket being {@code left}. */
	private static Group pair(Kind kind, int number, int block, int x, int row, int left) {
		return new Group(kind, number, block, x, row, List.of(left + 1, left));
	}

	/**
	 * Where a block stands seen from behind: the last one, the Master, comes first.
	 *
	 * @param block the block, from the left seen from the front
	 * @return its column, 0 for the leftmost
	 */
	public int column(int block) {
		return blocks - 1 - block;
	}

	/**
	 * How many blocks fit side by side; the others are reached by scrolling.
	 *
	 * @param room the width there is, in pixels
	 * @return the blocks shown, at least one
	 */
	public int shown(int room) {
		return Math.clamp(room / blockWidth, 1, blocks);
	}

	/**
	 * Whether the device has a setting (stereo, bridged...) to name beside the title: a mixer has none.
	 *
	 * @return true for a player or an amplifier
	 */
	public boolean hasSetting() {
		return groups.stream().noneMatch(group -> group.kind() == Kind.MASTER);
	}
}
