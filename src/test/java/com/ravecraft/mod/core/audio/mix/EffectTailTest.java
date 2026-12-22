package com.ravecraft.mod.core.audio.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.mixer.ReverbType;
import org.junit.jupiter.api.Test;

class EffectTailTest {
	private static final double EXACT = 1e-9;

	@Test
	void theFirstEchoIsWhole() {
		assertEquals(1, EffectTail.echo(0, 1), EXACT);
		assertEquals(1, EffectTail.echo(50, 1), EXACT);
	}

	@Test
	void eachNextEchoKeepsItsShare() {
		assertEquals(0.25, EffectTail.echo(50, 3), EXACT);
		assertEquals(0.9, EffectTail.echo(90, 2), EXACT);
		assertEquals(0, EffectTail.echo(0, 2), EXACT);
	}

	@Test
	void theEchoesStayInTheGlass() {
		assertEquals(100, EffectTail.echoes(20));
		assertEquals(5, EffectTail.echoes(375));
		assertEquals(1, EffectTail.echoes(2000));
	}

	@Test
	void aReverbStartsAfterItsPreDelay() {
		assertEquals(0, EffectTail.reverb(ReverbType.HALL, 0.024), EXACT);
		assertEquals(1, EffectTail.reverb(ReverbType.HALL, 0.025), EXACT);
		assertEquals(1, EffectTail.reverb(ReverbType.PLATE, 0), EXACT);
	}

	@Test
	void aReverbKeepsItsFeedbackEachLoop() {
		assertEquals(0.03125, MixerReverb.loopSeconds(), 1e-5);
		assertEquals(0.84f, EffectTail.reverb(ReverbType.HALL, 0.025 + MixerReverb.loopSeconds()), EXACT);
	}

	@Test
	void aHallFadesSlowerThanARoom() {
		assertTrue(EffectTail.reverb(ReverbType.HALL, 0.5) > EffectTail.reverb(ReverbType.ROOM, 0.5));
	}
}
