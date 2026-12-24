package com.ravecraft.mod.core.acoustics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.radiation.Propagation;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class DeviceProfilesTest {
	@Test
	void everyKindHasADefaultProfile() {
		for (SpeakerKind kind : SpeakerKind.values()) {
			assertNotNull(DeviceProfiles.DEFAULT.of(kind), kind.name());
		}
	}

	@ParameterizedTest
	@CsvSource({"RUBBER_TOP, 111.8, 154", "RUBBER_SUB, 112.8, 173", "MOLDED_TOP, 113.0, 178", "MOLDED_SUB, 111.4, 149",
			"BOOKSHELF, 102.0, 50", "TOWER, 108.0, 100", "HOME_SUB, 107.8, 97"})
	void matchesTheSpecTable(SpeakerKind kind, double level, double range) {
		AcousticSettings settings = AcousticSettings.DEFAULT;
		assertEquals(level, Propagation.levelAt1m(settings.profile(kind)), 0.06);
		assertEquals(range, Propagation.range(settings, settings.profile(kind), 1), 1);
	}

	@ParameterizedTest
	@CsvSource({"LINE_ARRAY, MOLDED_TOP, 116.0, 240, 256", "FESTIVAL_SUB, MOLDED_SUB, 114.4, 200, 220"})
	void theFestivalKindsCarryFartherThanTheMoldedOnes(SpeakerKind kind, SpeakerKind molded, double level,
			double shortest, double longest) {
		AcousticSettings settings = AcousticSettings.DEFAULT;
		DeviceProfile profile = settings.profile(kind);
		assertEquals(level, Propagation.levelAt1m(profile), 0.1);
		assertTrue(Propagation.levelAt1m(profile) > Propagation.levelAt1m(settings.profile(molded)));
		double range = Propagation.range(settings, profile, 1);
		assertTrue(range >= shortest && range <= longest, "range " + range);
	}

	/** Under the cap, what the column's aim takes away is heard. */
	@Test
	void aFullColumnLeavesRoomForItsAim() {
		AcousticSettings settings = AcousticSettings.DEFAULT;
		double gain = Propagation.gain(settings, settings.profile(SpeakerKind.LINE_ARRAY), 0.7, 8, 20, 1);
		assertTrue(gain < 1, "gain " + gain);
	}

	@Test
	void aMissingKindTakesItsDefault() {
		DeviceProfile loud = new DeviceProfile(500, 100, 0, 80);
		DeviceProfiles profiles = new DeviceProfiles(Map.of(SpeakerKind.PARTY, loud));
		assertEquals(loud, profiles.of(SpeakerKind.PARTY));
		assertEquals(DeviceProfile.PORTABLE, profiles.of(SpeakerKind.PORTABLE));
		assertEquals(profiles, DeviceProfiles.DEFAULT.with(SpeakerKind.PARTY, loud));
	}

	@ParameterizedTest
	@CsvSource({"RAVE_SUB, 119.0", "RAVE_MID, 110.8", "RAVE_HIGH, 113.8"})
	void theRaveLevelsMatchTheSpec(SpeakerKind kind, double level) {
		assertEquals(level, Propagation.levelAt1m(DeviceProfiles.DEFAULT.of(kind)), 0.06);
	}

	@Test
	void aRaveSubIsLouderThanTwoFestivalSubs() {
		assertTrue(Propagation.levelAt1m(DeviceProfile.RAVE_SUB) > Propagation.levelAt1m(DeviceProfile.FESTIVAL_SUB, 2));
	}

	@ParameterizedTest
	@EnumSource(value = SpeakerKind.class, names = {"RAVE_MID", "RAVE_HIGH"})
	void theRaveMidAndHighCarryLessFarThanTheLineArray(SpeakerKind kind) {
		AcousticSettings settings = AcousticSettings.DEFAULT;
		assertTrue(Propagation.range(settings, settings.profile(kind), 1)
				< Propagation.range(settings, settings.profile(SpeakerKind.LINE_ARRAY), 1));
	}

	@Test
	void twoRaveMidsMatchOneRaveHigh() {
		assertEquals(Propagation.levelAt1m(DeviceProfile.RAVE_HIGH), Propagation.levelAt1m(DeviceProfile.RAVE_MID, 2), 0.5);
	}

	@Test
	void theRaveBandsFollowEachOther() {
		assertEquals(DeviceProfile.RAVE_SUB.highCutHz(), DeviceProfile.RAVE_MID.lowCutHz());
		assertEquals(DeviceProfile.RAVE_MID.highCutHz(), DeviceProfile.RAVE_HIGH.lowCutHz());
		assertEquals(35, DeviceProfile.RAVE_SUB.lowCutHz());
		assertEquals(0, DeviceProfile.RAVE_HIGH.highCutHz());
	}
}
