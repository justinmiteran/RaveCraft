package com.ravecraft.mod.config;

import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.DeviceProfiles;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Arrays;
import java.util.stream.Collectors;

/** The {@code profiles} section of the commented settings file. */
final class ProfilesText {
	/**
	 * The first profile, which explains every setting. The closing quotes sit on their own line, to the left of the
	 * text, so that the profile keeps its indentation; the backslash before them leaves out the last line break.
	 */
	private static final String COMMENTED = """
			    "%s": {
			      // Amplifier power, in watts. Bounds: 0.1 to 100000.
			      "powerWatts": %s,

			      // Sound level 1 m in front of the speaker for 1 W (dB SPL). Bounds: 70 to 115.
			      "sensitivityDb": %s,

			      // Bass shelf: gain applied below "bassCutHz", in dB. Negative = less bass (small drivers).
			      // 0 keeps the bass intact. Bounds: -24 to 0.
			      "bassCutDb": %s,

			      // Frequency under which the bass shelf applies, in Hz. Bounds: 40 to 500.
			      "bassCutHz": %s,

			      // The band the speaker plays: nothing under "lowCutHz" nor above "highCutHz", in Hz (24 dB per
			      // octave). 0 = no cut. Bounds: 0, or 20 to 20000.
			      "lowCutHz": %s,
			      "highCutHz": %s
			    }\
			""";
	/** The others, with the same settings. */
	private static final String SHORT = """
			    "%s": {
			      "powerWatts": %s,
			      "sensitivityDb": %s,
			      "bassCutDb": %s,
			      "bassCutHz": %s,
			      "lowCutHz": %s,
			      "highCutHz": %s
			    }\
			""";

	private ProfilesText() {
	}

	/** The section as JSON text, ending with a blank line. */
	static String section(DeviceProfiles profiles) {
		String all = Arrays.stream(SpeakerKind.values()).map(kind -> profile(kind, profiles.of(kind)))
				.collect(Collectors.joining(",\n\n"));
		return """
				  // Each device is described by its data sheet; its range is computed from it:
				  //   level at 1 m = sensitivityDb + 10 x log10(powerWatts)
				  //   range = distance where that level, falling with "rolloff", reaches "audibilityThresholdDb"
				  // Four times the power doubles the range (with rolloff 1). The speaker's volume scales it down.
				  "profiles": {
				""" + all + """

				  },

				""";
	}

	private static String profile(SpeakerKind kind, DeviceProfile p) {
		return (kind == SpeakerKind.PORTABLE ? COMMENTED : SHORT).formatted(kind.id(),
				AcousticSettingsWriter.n(p.powerWatts()), AcousticSettingsWriter.n(p.sensitivityDb()),
				AcousticSettingsWriter.n(p.bassCutDb()), AcousticSettingsWriter.n(p.bassCutHz()),
				AcousticSettingsWriter.n(p.lowCutHz()), AcousticSettingsWriter.n(p.highCutHz()));
	}
}
