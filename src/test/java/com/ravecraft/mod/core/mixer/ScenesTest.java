package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScenesTest {
	private static final Scene LIVE = Scene.of("Live", List.of(MixerSettings.DEFAULT));

	@Test
	void thereAreAlwaysEight() {
		assertEquals(Collections.nCopies(8, Scene.EMPTY), new Scenes(List.of()).all());
		assertEquals(8, new Scenes(Collections.nCopies(12, LIVE)).all().size());
		assertTrue(Scenes.EMPTY.none());
		assertFalse(Scenes.EMPTY.with(7, LIVE).none());
	}

	@Test
	void anUnknownMemoryChangesNothing() {
		for (int memory : new int[]{-1, 8, 99}) {
			assertEquals(Scenes.EMPTY, Scenes.EMPTY.with(memory, LIVE));
			assertEquals(Scene.EMPTY, Scenes.EMPTY.with(0, LIVE).get(memory));
		}
	}

	@Test
	void labelsTellWhatIsFilled() {
		List<Scenes.Label> labels = Scenes.EMPTY.with(1, LIVE).labels();
		assertEquals(8, labels.size());
		assertEquals(new Scenes.Label(false, ""), labels.getFirst());
		assertEquals(new Scenes.Label(true, "Live"), labels.get(1));
	}

	@Test
	void everySceneIsPushed() {
		Scenes pushed = Scenes.EMPTY.with(1, LIVE).pushed(2);
		assertEquals(2, pushed.get(1).behind());
		assertEquals(Scene.EMPTY, pushed.get(0));
	}
}
