package com.ravecraft.mod.core.mixer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class EffectSettingsTest {
	@Test
	void clampsEveryField() {
		assertEquals(new EffectSettings(EffectKind.DELAY, ReverbType.HALL, 20, 0, DbStep.OFF),
				new EffectSettings(EffectKind.DELAY, ReverbType.HALL, 1, -4, -200));
		assertEquals(new EffectSettings(EffectKind.DELAY, ReverbType.HALL, 2000, 90, DbStep.MAX),
				new EffectSettings(EffectKind.DELAY, ReverbType.HALL, 9999, 100, 99));
	}

	@Test
	void aBlockStartsWithAReverbAndADelay() {
		assertEquals(new EffectSettings(EffectKind.REVERB, ReverbType.ROOM, 375, 40, 0), EffectSettings.fresh(0));
		assertEquals(new EffectSettings(EffectKind.DELAY, ReverbType.ROOM, 375, 40, 0), EffectSettings.fresh(1));
	}

	@Test
	void withMethodsReplaceOneField() {
		assertEquals(new EffectSettings(EffectKind.DELAY, ReverbType.PLATE, 500, 60, -3),
				EffectSettings.fresh(0).withKind(EffectKind.DELAY).withReverb(ReverbType.PLATE).withTime(500)
						.withRepeats(60).withReturn(-3));
	}

	@Test
	void unknownKindsReadAsAReverb() {
		assertEquals(EffectKind.DELAY, EffectKind.byId("delay"));
		assertEquals(EffectKind.REVERB, EffectKind.byId("chorus"));
		assertEquals(EffectKind.DELAY, EffectKind.byIndex(99));
		assertEquals(EffectKind.REVERB, EffectKind.byIndex(-1));
	}
}
