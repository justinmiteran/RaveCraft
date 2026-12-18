package com.ravecraft.mod.core.audio.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups;
import com.ravecraft.mod.core.audio.stream.GroupMatcher.Numbered;
import com.ravecraft.mod.core.audio.stream.OutputRenumbering.Plan;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OutputRenumberingTest {
	private static List<Group> groups(SpeakerPlace... places) {
		return SpeakerGroups.of(List.of(places));
	}

	private static SpeakerPlace at(int x, int y, int z) {
		return new SpeakerPlace(new DevicePos(x, y, z), SpeakerKind.RUBBER_TOP, OutputChannel.BOTH);
	}

	@Test
	void emptyPresentStartsAtZero() {
		Plan plan = OutputRenumbering.plan(List.of(), groups(at(0, 0, 0)), Set.of(), Set.of());
		assertEquals(0, plan.groups().get(0).output());
		assertEquals(Set.of(), plan.fadeOut());
		assertEquals(Set.of(), plan.drop());
	}

	@Test
	void freshNumbersStartAboveFadingOutputs() {
		Plan plan = OutputRenumbering.plan(List.of(), groups(at(0, 0, 0)), Set.of(0, 1), Set.of(1));
		assertEquals(2, plan.groups().get(0).output());
		assertEquals(Set.of(0), plan.drop());
	}

	@Test
	void leftGroupsFadeOut() {
		Group gone = groups(at(0, 0, 0)).get(0);
		Plan plan = OutputRenumbering.plan(List.of(new Numbered(0, gone, false)), List.of(), Set.of(0), Set.of());
		assertEquals(Set.of(0), plan.fadeOut());
		assertEquals(Set.of(), plan.drop());
	}

	@Test
	void outputsWithoutGroupAreDropped() {
		Plan plan = OutputRenumbering.plan(List.of(), List.of(), Set.of(3), Set.of());
		assertEquals(Set.of(3), plan.drop());
	}

	@Test
	void fadingOutputsAreKept() {
		Plan plan = OutputRenumbering.plan(List.of(), List.of(), Set.of(3), Set.of(3));
		assertEquals(Set.of(), plan.drop());
	}

	@Test
	void groupInPlaceKeepsItsNumber() {
		List<Group> row = groups(at(0, 0, 0), at(1, 0, 0));
		Plan plan = OutputRenumbering.plan(List.of(new Numbered(3, row.get(0), false)), row, Set.of(3), Set.of());
		assertEquals(List.of(new Numbered(3, row.get(0), false)), plan.groups());
		assertEquals(Set.of(), plan.fadeOut());
		assertEquals(Set.of(), plan.drop());
	}
}
