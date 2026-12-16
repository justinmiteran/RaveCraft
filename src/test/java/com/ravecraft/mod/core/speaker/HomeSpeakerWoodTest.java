package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HomeSpeakerWoodTest {
	@Test
	void thirtySixUniqueIds() {
		List<String> ids = HomeSpeakerWood.allBlockIds();
		assertEquals(36, ids.size());
		assertEquals(36, Set.copyOf(ids).size());
		assertEquals("oak_bookshelf_speaker", ids.get(0));
		assertEquals("warped_home_sub", ids.get(35));
	}

	@Test
	void eachWoodHasItsGrilleColour() {
		assertEquals(0xF9FFFE, HomeSpeakerWood.OAK.grilleColor());
		assertEquals(0xF38BAA, HomeSpeakerWood.CHERRY.grilleColor());
		assertEquals(0x169C9C, HomeSpeakerWood.WARPED.grilleColor());
		assertEquals(0x6E4280, HomeSpeakerWood.CRIMSON.grilleColor(), "a muted violet, the purple dye is too loud");
	}

	@Test
	void onlyTheWarpedSpeakersGlow() {
		assertEquals(List.of(HomeSpeakerWood.WARPED),
				Arrays.stream(HomeSpeakerWood.values()).filter(HomeSpeakerWood::glows).toList());
	}

	@Test
	void onlyHomeKindsHaveAWood() {
		assertEquals("pale_oak_tower_speaker", HomeSpeakerWood.PALE_OAK.blockId(SpeakerKind.TOWER));
		assertThrows(IllegalArgumentException.class, () -> HomeSpeakerWood.OAK.blockId(SpeakerKind.RUBBER_TOP));
	}
}
