package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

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
	/** The left margin of an amplifier's first plate, and the pitch of its plates: inputs, then outputs, pair by pair. */
	private static final int AMP_X = 14;
	private static final int AMP_PITCH = 44;
	private static final int MIXER_WIDTH = 80;
	private static final int VOIE_X = 43;
	private static final int VOIE_PITCH = 38;
	private static final int AUX_X = 50;
	private static final int PROCESSOR_WIDTH = 170;
	private static final int PROCESSOR_OUT_X = 16;
	private static final int PROCESSOR_OUT_PITCH = 40;
	/** The widths of the popup's plates: a pair's, a single socket's. */
	private static final int PAIR_PLATE = 32;
	private static final int SINGLE_PLATE = 17;
	/** The input pair's plate, centred over outputs 4 and 3. */
	private static final int PROCESSOR_IN_X = PROCESSOR_OUT_X + (PROCESSOR_OUT_PITCH + SINGLE_PLATE - PAIR_PLATE) / 2;

	/** The input's plate, centred over the four outputs. */
	private static final int SPLITTER_IN_X = PROCESSOR_OUT_X + 3 * PROCESSOR_OUT_PITCH / 2;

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
		MATRIX("matrix"),
		/** One numbered output of a system processor. */
		OUTPUT("output"),
		/** One numbered output of a line splitter, a copy of its input. */
		COPY("copy");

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
		return new RearPlan("player", 1, PLAYER_WIDTH, 1, List.of(new Group(Kind.OUTPUTS, 1, 0, PLAYER_X, 0,
				behind(SocketPlan.PLAYER, SocketPlan.PLAYER.socket(Port.PLAYER_OUT, 0, Side.LEFT)))));
	}

	/**
	 * An amplifier's rear, seen from behind, each pair's B before its A. A two-channel amp has its inputs then its outputs
	 * on one row and keeps the id {@code amp}; one with more pairs has its inputs on the top row over its outputs, as on
	 * the block, and adds its count to the id ({@code amp_4}).
	 *
	 * @param model the amplifier's model
	 * @return its plan
	 */
	public static RearPlan amp(AmpModel model) {
		boolean stacked = model.pairs() > 1;
		List<Group> groups = new ArrayList<>(ampRow(model, Port.AMP_IN, 0, 0));
		groups.addAll(ampRow(model, Port.AMP_OUT, stacked ? 1 : 0, stacked ? 0 : model.pairs()));
		int slots = stacked ? model.pairs() : groups.size();
		String id = stacked ? "amp_" + model.channels() : "amp";
		return new RearPlan(id, 1, 2 * AMP_X + (slots - 1) * AMP_PITCH + PAIR_PLATE, stacked ? 2 : 1, groups);
	}

	/** An amplifier's inputs or outputs, pair by pair on {@code row} from plate {@code firstSlot}, each B before its A. */
	private static List<Group> ampRow(AmpModel model, Port port, int row, int firstSlot) {
		SocketPlan plan = SocketPlan.amplifier(model.channels());
		Kind kind = port == Port.AMP_IN ? Kind.INPUTS : Kind.OUTPUTS;
		return IntStream.range(0, model.pairs()).mapToObj(pair -> new Group(kind, pair + 1, 0,
				AMP_X + (firstSlot + pair) * AMP_PITCH, row,
				List.of(plan.socket(port, 2 * pair + 1, Side.NONE), plan.socket(port, 2 * pair, Side.NONE)))).toList();
	}

	/**
	 * A system processor's rear, as on the block: inputs B and A on the top row over outputs 4 and 3, and outputs 4 to
	 * 1 on the low row, output 1 at the right seen from behind.
	 *
	 * @return its plan
	 */
	public static RearPlan processor() {
		SocketPlan plan = SocketPlan.PROCESSOR;
		List<Group> groups = new ArrayList<>();
		groups.add(new Group(Kind.INPUTS, 1, 0, PROCESSOR_IN_X, 0, behind(plan, plan.socket(Port.PROCESSOR_IN, 0, Side.LEFT))));
		for (int output = 0; output < ProcessorSettings.OUTPUTS; output++) {
			int x = PROCESSOR_OUT_X + (ProcessorSettings.OUTPUTS - 1 - output) * PROCESSOR_OUT_PITCH;
			groups.add(new Group(Kind.OUTPUT, output + 1, 0, x, 1, List.of(plan.socket(Port.PROCESSOR_OUT, output, Side.NONE))));
		}
		return new RearPlan("processor", 1, PROCESSOR_WIDTH, 2, groups);
	}

	/**
	 * A line splitter's rear, laid out like a processor's: its input on the top row, outputs 4 to 1 on the low row.
	 *
	 * @return its plan
	 */
	public static RearPlan splitter() {
		SocketPlan plan = SocketPlan.SPLITTER;
		List<Group> groups = new ArrayList<>();
		groups.add(new Group(Kind.INPUTS, 1, 0, SPLITTER_IN_X, 0, List.of(plan.socket(Port.SPLITTER_IN, 0, Side.NONE))));
		List<Integer> outputs = plan.sockets(Port.SPLITTER_OUT);
		for (int output = 0; output < outputs.size(); output++) {
			int x = PROCESSOR_OUT_X + (outputs.size() - 1 - output) * PROCESSOR_OUT_PITCH;
			groups.add(new Group(Kind.COPY, output + 1, 0, x, 1, List.of(outputs.get(output))));
		}
		return new RearPlan("splitter", 1, PROCESSOR_WIDTH, 2, groups);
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
		SocketPlan plan = model.plan();
		int masterVoie = model.tableVoies(blocks);
		for (int voie = 0; voie <= masterVoie; voie++) {
			int slot = voie % model.voies();
			int x = VOIE_X - slot * VOIE_PITCH;
			int block = voie / model.voies();
			groups.add(voie == masterVoie
					? new Group(Kind.MASTER, 1, block, x, 0, behind(plan, plan.socket(Port.MASTER_OUT, 0, Side.LEFT)))
					: new Group(Kind.VOIE, voie + 1, block, x, 0, behind(plan, plan.socket(Port.VOIE_IN, slot, Side.LEFT))));
		}
		for (int aux = 0; aux < blocks * model.auxes(); aux++) {
			groups.add(new Group(Kind.AUX, aux + 1, aux / model.auxes(), AUX_X, 1,
					List.of(plan.socket(Port.AUX_OUT, aux % model.auxes(), Side.NONE))));
		}
		for (int matrix = 0; matrix < blocks * model.matrices(); matrix++) {
			groups.add(new Group(Kind.MATRIX, matrix + 1, matrix / model.matrices(), VOIE_X - VOIE_PITCH, 1,
					behind(plan, plan.socket(Port.MATRIX_OUT, matrix % model.matrices(), Side.LEFT))));
		}
		return new RearPlan("mixer", blocks, MIXER_WIDTH, 2, groups);
	}

	/** A stereo pair as seen from behind, its left socket being {@code left}: the right comes first. */
	private static List<Integer> behind(SocketPlan plan, int left) {
		return List.of(plan.partner(left).orElseThrow(), left);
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
	 * Whether the device has a setting (stereo, bridged...) to name beside the title: a mixer, a processor and a splitter have none.
	 *
	 * @return true for a player or an amplifier
	 */
	public boolean hasSetting() {
		return groups.stream().noneMatch(group -> group.kind() == Kind.MASTER || group.kind() == Kind.OUTPUT
				|| group.kind() == Kind.COPY);
	}

	/**
	 * How many setting badges the title shows: one per pair of an amplifier, one for a player, none without a setting.
	 *
	 * @return the number of badges
	 */
	public int settings() {
		if (!hasSetting()) {
			return 0;
		}
		return Math.max(1, (int) groups.stream().filter(group -> group.kind() == Kind.INPUTS).count());
	}
}
