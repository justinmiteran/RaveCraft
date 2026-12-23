package com.ravecraft.mod.core.acoustics.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.DeviceProfiles;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionSettings;
import com.ravecraft.mod.core.acoustics.reverb.ReverbSettings;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AcousticSettingsTest {
	@Test
	void defaultsUntouchedByClamp() {
		List<String> warnings = new ArrayList<>();
		assertEquals(AcousticSettings.DEFAULT, AcousticSettings.DEFAULT.clamped(warnings::add));
		assertEquals(List.of(), warnings);
	}

	@Test
	void clampsEveryField() {
		List<String> warnings = new ArrayList<>();
		AcousticSettings wild = new AcousticSettings(10, 0, 5, 2000, 200,
				DeviceProfiles.DEFAULT.with(SpeakerKind.PORTABLE, new DeviceProfile(0, 200, 5, 1)),
				OcclusionSettings.DEFAULT,
				ReverbSettings.DEFAULT, new CableLimits(900, 0, -3), AmpPowers.DEFAULT);
		AcousticSettings clamped = wild.clamped(warnings::add);
		assertEquals(new AcousticSettings(3, 0.05, 30, 512, 130,
				DeviceProfiles.DEFAULT.with(SpeakerKind.PORTABLE, new DeviceProfile(0.1, 115, 0, 40)),
				OcclusionSettings.DEFAULT, ReverbSettings.DEFAULT, new CableLimits(64, 1, 0), AmpPowers.DEFAULT), clamped);
		assertEquals(12, warnings.size(), warnings.toString());
	}

	@Test
	void clampsOcclusionToo() {
		OcclusionSettings d = OcclusionSettings.DEFAULT;
		OcclusionSettings loud = new OcclusionSettings(d.enabled(), 500, d.media(), d.interfaceScale(),
				d.interfaceHighRatio(), d.dimensions(), d.materials(), d.detours(), d.bendLossDb(), d.bendHighLossDb());
		AcousticSettings s = AcousticSettings.DEFAULT;
		AcousticSettings wild = new AcousticSettings(s.rolloff(), s.fadeFraction(), s.audibilityThresholdDb(),
				s.maxRange(), s.referenceLevelDb(), s.profiles(), loud, s.reverb(), s.cables(), s.amps());
		assertEquals(120, wild.clamped(w -> { }).occlusion().maxLossDb());
	}

	@Test
	void airAbsorptionComesFromTheAirMedium() {
		assertEquals(0.05, AcousticSettings.DEFAULT.airAbsorptionDbPerBlock());
	}
}
