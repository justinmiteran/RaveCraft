package com.ravecraft.mod.core.sockets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.sockets.RearPlan.Group;
import com.ravecraft.mod.core.sockets.RearPlan.Kind;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RearPlanTest {
	/** The popup's plate widths (SocketColumn): a stereo pair and a single socket. */
	private static final int PAIR_W = 32;
	private static final int SINGLE_W = 17;

	@Test
	void ampAndPlayerSocketsFollowTheirRear() {
		List<Integer> amp = RearPlan.amp(AmpModel.COMPACT).groups().stream().flatMap(group -> group.sockets().stream()).toList();
		List<Integer> player = RearPlan.player().groups().getFirst().sockets();
		assertEquals(List.of(0, 1, 2, 3), amp.stream().map(SocketSpots::ampRearRank).toList());
		assertEquals(List.of(0, 1), player.stream().map(SocketSpots::playerRearRank).toList());
	}

	@Test
	void voiesAreNumberedAcrossTheTable() {
		RearPlan plan = RearPlan.mixer(MixerModel.ANALOG, 3);
		assertEquals(List.of(1, 2, 3, 4, 5), numbers(plan, Kind.VOIE));
		assertEquals(List.of(1, 2, 3), numbers(plan, Kind.AUX));
	}

	@Test
	void theMasterTakesTheLastVoieOfTheLastBlock() {
		Group master = RearPlan.mixer(MixerModel.ANALOG, 3).groups().stream()
				.filter(group -> group.kind() == Kind.MASTER).findFirst().orElseThrow();
		assertEquals(2, master.block());
		assertEquals(List.of(6, 5), master.sockets());
	}

	@ParameterizedTest
	@EnumSource(MixerModel.class)
	void everyBlockShowsTheSocketsItsRoleGivesIt(MixerModel model) {
		RearPlan plan = RearPlan.mixer(model, 2);
		for (int block = 0; block < 2; block++) {
			int at = block;
			boolean master = block == 1;
			List<Integer> shown = plan.groups().stream().filter(group -> group.block() == at)
					.flatMap(group -> group.sockets().stream()).sorted().toList();
			assertEquals(IntStream.range(0, model.plan().size())
					.filter(socket -> model.active(socket, master)).boxed().toList(), shown);
		}
	}

	@Test
	void seenFromBehindTheMasterBlockComesFirst() {
		RearPlan plan = RearPlan.mixer(MixerModel.ANALOG, 3);
		assertEquals(0, plan.column(2));
		assertEquals(2, plan.column(0));
	}

	@Test
	void aWideTableShowsTheBlocksThatFit() {
		RearPlan plan = RearPlan.mixer(MixerModel.ANALOG, 8);
		assertEquals(5, plan.shown(5 * plan.blockWidth() + 1));
		assertEquals(8, plan.shown(Integer.MAX_VALUE));
		assertEquals(1, plan.shown(0));
	}

	@Test
	void aMixerHasNoSettingToShow() {
		assertTrue(RearPlan.amp(AmpModel.COMPACT).hasSetting());
		assertEquals(1, RearPlan.amp(AmpModel.COMPACT).settings());
		assertEquals(2, RearPlan.amp(AmpModel.FESTIVAL).settings(), "a badge per pair");
		assertEquals(1, RearPlan.player().settings());
		assertEquals(0, RearPlan.mixer(MixerModel.ANALOG, 1).settings());
		assertFalse(RearPlan.mixer(MixerModel.ANALOG, 1).hasSetting());
	}

	@Test
	void everyDigitalBlockHasItsMatrixAtTheLeftOfItsAux() {
		RearPlan plan = RearPlan.mixer(MixerModel.DIGITAL, 3);
		assertEquals(List.of(1, 2, 3), numbers(plan, Kind.MATRIX));
		for (Group matrix : plan.groups().stream().filter(group -> group.kind() == Kind.MATRIX).toList()) {
			Group aux = plan.groups().stream().filter(group -> group.kind() == Kind.AUX && group.block() == matrix.block())
					.findFirst().orElseThrow();
			assertEquals(matrix.block() + 1, matrix.number());
			assertEquals(1, matrix.row());
			assertTrue(matrix.x() < aux.x());
			assertEquals(List.of(8, 7), matrix.sockets());
		}
	}

	private static List<Integer> numbers(RearPlan plan, Kind kind) {
		return plan.groups().stream().filter(group -> group.kind() == kind).map(Group::number).sorted().toList();
	}

	@Test
	void splitterOutputsHaveTheWhiteLine() {
		RearPlan plan = RearPlan.splitter();
		List<Group> inputs = plan.groups().stream().filter(group -> group.row() == 0).toList();
		assertEquals(List.of(Kind.INPUTS), inputs.stream().map(Group::kind).toList());
		assertEquals(List.of(0), inputs.getFirst().sockets());
		List<Group> outputs = plan.groups().stream().filter(group -> group.row() == 1)
				.sorted(Comparator.comparingInt(Group::x)).toList();
		assertEquals(List.of(4, 3, 2, 1), outputs.stream().flatMap(group -> group.sockets().stream()).toList());
		assertTrue(outputs.stream().allMatch(group -> group.kind() == Kind.COPY));
		assertFalse(plan.hasSetting());
	}

	@Test
	void aProcessorShowsItsInputsOverOutputsFourAndThreeWithoutSetting() {
		RearPlan plan = RearPlan.processor();
		assertEquals(2, plan.rows());
		List<Group> outputs = plan.groups().stream().filter(group -> group.row() == 1)
				.sorted(Comparator.comparingInt(Group::x)).toList();
		assertEquals(List.of(5, 4, 3, 2), outputs.stream().flatMap(group -> group.sockets().stream()).toList());
		assertTrue(outputs.stream().allMatch(group -> group.kind() == Kind.OUTPUT));
		List<Group> inputs = plan.groups().stream().filter(group -> group.row() == 0).toList();
		assertEquals(1, inputs.size());
		assertEquals(List.of(1, 0), inputs.getFirst().sockets());
		int pairMiddle = inputs.getFirst().x() + PAIR_W / 2;
		int outputsMiddle = (outputs.get(0).x() + outputs.get(1).x() + SINGLE_W) / 2;
		assertTrue(Math.abs(pairMiddle - outputsMiddle) <= 1, "the inputs sit over outputs 4 and 3");
		assertTrue(outputs.getLast().x() + SINGLE_W < plan.blockWidth(), "output 1 fits in the frame");
		assertEquals(List.of(1, 2, 3, 4), plan.groups().stream().filter(group -> group.kind() == Kind.OUTPUT)
				.map(Group::number).toList());
		assertFalse(plan.hasSetting());
	}

	/** As on the block: inputs B-A and D-C on the top row, over their outputs on the low row (blue dots on B and D). */
	@Test
	void festivalShowsFourInputsOverFourOutputs() {
		RearPlan plan = RearPlan.amp(AmpModel.FESTIVAL);
		RearPlan compact = RearPlan.amp(AmpModel.COMPACT);
		assertEquals(List.of(Kind.INPUTS, Kind.INPUTS, Kind.OUTPUTS, Kind.OUTPUTS),
				plan.groups().stream().map(Group::kind).toList());
		assertEquals(List.of(List.of(1, 0), List.of(3, 2), List.of(5, 4), List.of(7, 6)),
				plan.groups().stream().map(Group::sockets).toList());
		assertEquals(List.of(1, 2, 1, 2), plan.groups().stream().map(Group::number).toList());
		assertEquals(List.of(0, 0, 1, 1), plan.groups().stream().map(Group::row).toList());
		assertEquals(2, plan.rows());
		List<Integer> xs = compact.groups().stream().limit(2).map(Group::x).toList();
		assertEquals(List.of(xs.get(0), xs.get(1), xs.get(0), xs.get(1)), plan.groups().stream().map(Group::x).toList());
		assertEquals(compact.blockWidth(), plan.blockWidth());
		assertEquals(compact.groups(), RearPlan.amp(AmpModel.TOURING).groups());
	}
}
