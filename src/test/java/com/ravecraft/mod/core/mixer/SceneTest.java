package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.cable.device.MixerModel;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SceneTest {
	private static final MasterSettings LIVE = MasterSettings.DEFAULT.withLevel(-7).withDca(1, -9);
	private static final List<MixerSettings> TABLE = saved();
	private static final Scene SCENE = Scene.of("Live", TABLE);

	/** A digital block told apart by its first fader. */
	private static MixerSettings block(int fader) {
		return MixerSettings.defaults(MixerModel.DIGITAL).withVoie(0, VoieSettings.DEFAULT.withFader(fader));
	}

	/** Three blocks, whose last sends its first voie to the Aux and to the second effect of the first one. */
	private static List<MixerSettings> saved() {
		VoieSettings sending = VoieSettings.DEFAULT.withFader(-3).withSend(0, -4).withEffect(1, -5);
		return List.of(block(-1), block(-2), block(0).withVoie(0, sending).withMaster(LIVE));
	}

	/** Blocks of now, with another Master. */
	private static List<MixerSettings> now(int blocks) {
		return IntStream.range(0, blocks).mapToObj(i -> block(-20 - i).withMaster(MasterSettings.DEFAULT.withLevel(-30 - i)))
				.toList();
	}

	private static List<Integer> faders(List<MixerSettings> blocks) {
		return blocks.stream().map(block -> block.voies().getFirst().faderDb()).toList();
	}

	@Test
	void aSceneComesBack() {
		List<MixerSettings> back = SCENE.recall(now(3), MixerModel.DIGITAL);
		assertEquals(TABLE.getLast(), back.getLast());
		assertEquals(List.of(-1, -2, -3), faders(back));
		assertEquals(List.of(-30, -31, -7), back.stream().map(block -> block.master().levelDb()).toList());
	}

	@Test
	void aBlockAddedOnTheLeftChangesNothing() {
		List<MixerSettings> back = SCENE.recall(now(4), MixerModel.DIGITAL);
		assertEquals(now(4).getFirst(), back.getFirst());
		assertEquals(List.of(-20, -1, -2, -3), faders(back));
		VoieSettings sending = back.getLast().voies().getFirst();
		assertEquals(VoieSettings.DEFAULT.withSend(1, -4).sends(), sending.sends());
		assertEquals(VoieSettings.DEFAULT.withEffect(3, -5).effectDb(), sending.effectDb());
	}

	@Test
	void aBlockGoneOnTheLeftIsIgnored() {
		List<MixerSettings> back = SCENE.recall(now(2), MixerModel.DIGITAL);
		assertEquals(List.of(-2, -3), faders(back));
		VoieSettings sending = back.getLast().voies().getFirst();
		assertEquals(VoieSettings.DEFAULT.sends(), sending.sends());
		assertEquals(VoieSettings.DEFAULT.effectDb(), sending.effectDb());
	}

	@Test
	void aNewMasterOnTheRightChangesNothing() {
		List<MixerSettings> back = SCENE.pushed(1).recall(now(4), MixerModel.DIGITAL);
		assertEquals(List.of(-1, -2, -3, -23), faders(back));
		assertEquals(-4, back.get(2).voies().getFirst().sends().getFirst());
		assertEquals(LIVE, back.getLast().master());
		assertEquals(-32, back.get(2).master().levelDb());
	}

	@Test
	void aSendPastTheTableIsOff() {
		Scene toTheRight = Scene.of("", List.of(block(0).withVoie(0, VoieSettings.DEFAULT.withSend(1, -4)), block(-1)));
		List<MixerSettings> back = toTheRight.pushed(0).recall(now(1), MixerModel.DIGITAL);
		assertEquals(List.of(-1), faders(back));
		assertEquals(VoieSettings.DEFAULT.sends(), back.getFirst().voies().getFirst().sends());
	}

	@Test
	void anEmptyMemoryRecallsNothing() {
		assertEquals(now(3), Scene.EMPTY.recall(now(3), MixerModel.DIGITAL));
		assertEquals(Scene.EMPTY, Scene.EMPTY.pushed(2));
	}

	@Test
	void aSceneIsCapped() {
		Scene big = new Scene("", MasterSettings.DEFAULT, Collections.nCopies(12, block(0)), 99);
		assertEquals(8, big.blocks().size());
		assertEquals(8, big.behind());
		assertEquals(0, SCENE.pushed(-3).behind());
	}

	@Test
	void aNameIsCleaned() {
		assertEquals("cLive set", SCENE.withName("  §cLive\n set  ").name());
		assertEquals(Scene.MAX_NAME, SCENE.withName("a".repeat(40)).name().length());
	}
}
