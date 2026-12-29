package com.ravecraft.mod.core.speaker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SpeakerKindTest {
	@ParameterizedTest
	@CsvSource({"TOWER, 0.25", "BOOKSHELF, 0", "HOME_SUB, 0", "RUBBER_TOP, 0", "MOLDED_SUB, 0", "PORTABLE, 0",
			"PARTY, 0", "LINE_ARRAY, 0", "FESTIVAL_SUB, 0", "RAVE_SUB, 0", "RAVE_MID, 0", "RAVE_HIGH, -0.25"})
	void onlyTheTowerAndTheRaveHighSoundOffTheirBlocksCentre(SpeakerKind kind, double lift) {
		assertEquals(lift, kind.centreLift(), 1e-9);
	}

	@Test
	void theRaveSpeakersArePassiveAndTwoOfThemAreWide() {
		Set<SpeakerKind> rave = EnumSet.of(SpeakerKind.RAVE_SUB, SpeakerKind.RAVE_MID, SpeakerKind.RAVE_HIGH);
		assertEquals(rave, matching(SpeakerKind::isRave));
		assertEquals(EnumSet.of(SpeakerKind.RAVE_SUB, SpeakerKind.RAVE_HIGH), matching(SpeakerKind::isWide));
		assertTrue(rave.stream().allMatch(SpeakerKind::passive));
	}

	private static Set<SpeakerKind> matching(Predicate<SpeakerKind> test) {
		return EnumSet.allOf(SpeakerKind.class).stream().filter(test).collect(Collectors.toSet());
	}
}
