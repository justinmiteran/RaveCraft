package com.ravecraft.mod.core.acoustics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.ravecraft.mod.core.acoustics.radiation.Propagation;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

	@Test
	void theLineArrayKindsStartFromTheMoldedOnes() {
		assertEquals(new DeviceProfile(2000, DeviceProfile.MOLDED_TOP.sensitivityDb() + 6, 0, 80, 70, 0),
				DeviceProfiles.DEFAULT.of(SpeakerKind.LINE_ARRAY));
		assertEquals(new DeviceProfile(2500, DeviceProfile.MOLDED_SUB.sensitivityDb() + 4, 0, 80, 30, 120),
				DeviceProfiles.DEFAULT.of(SpeakerKind.FESTIVAL_SUB));
	}

	@Test
	void aMissingKindTakesItsDefault() {
		DeviceProfile loud = new DeviceProfile(500, 100, 0, 80);
		DeviceProfiles profiles = new DeviceProfiles(Map.of(SpeakerKind.PARTY, loud));
		assertEquals(loud, profiles.of(SpeakerKind.PARTY));
		assertEquals(DeviceProfile.PORTABLE, profiles.of(SpeakerKind.PORTABLE));
		assertEquals(profiles, DeviceProfiles.DEFAULT.with(SpeakerKind.PARTY, loud));
	}
}
