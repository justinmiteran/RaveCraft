package com.ravecraft.mod.core.acoustics.settings;

import com.ravecraft.mod.core.acoustics.Bound;
import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.DeviceProfiles;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionSettings;
import com.ravecraft.mod.core.acoustics.reverb.ReverbSettings;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The server's acoustic model, shared by every player so they all hear by the same rules: distance law exponent,
 * share of the range used to fade out, air absorption of the highs, the level below which a device is no longer
 * heard, the longest range allowed, the level a speaker's sensitivity is
 * measured against, the profile of each kind of speaker, the occlusion model (which also holds the air
 * absorption of the highs), the reverb model, the limits on cables, and the watts of the amplifiers.
 */
public record AcousticSettings(double rolloff, double fadeFraction, double audibilityThresholdDb, double maxRange,
		double referenceLevelDb, DeviceProfiles profiles, OcclusionSettings occlusion, ReverbSettings reverb, CableLimits cables,
		AmpPowers amps) {
	public static final AcousticSettings DEFAULT =
			new AcousticSettings(1.0, 0.2, 68, 256, 98, DeviceProfiles.DEFAULT, OcclusionSettings.DEFAULT,
					ReverbSettings.DEFAULT, CableLimits.DEFAULT, AmpPowers.DEFAULT);

	private static final Bound ROLLOFF = new Bound(0.25, 3);
	private static final Bound FADE_FRACTION = new Bound(0.05, 0.5);
	private static final Bound AUDIBILITY_DB = new Bound(30, 100);
	private static final Bound MAX_RANGE = new Bound(16, 512);
	private static final Bound REFERENCE_DB = new Bound(70, 130);
	private static final Bound POWER_WATTS = new Bound(AmpPowers.MIN_WATTS, AmpPowers.MAX_WATTS);
	private static final Bound SENSITIVITY_DB = new Bound(70, 115);
	private static final Bound BASS_CUT_DB = new Bound(-24, 0);
	private static final Bound BASS_CUT_HZ = new Bound(40, 500);
	private static final Bound CUT_HZ = new Bound(20, 20_000);
	private static final Bound CABLE_LENGTH = new Bound(1, 64);
	private static final Bound LINKED_SPEAKERS = new Bound(1, 256);
	private static final Bound CABLE_CLIPS = new Bound(0, Segment.MAX_CLIPS);

	/** How much treble the air absorbs, in dB per block: the extra loss of the {@code air} medium. */
	public double airAbsorptionDbPerBlock() {
		return occlusion.air().highLossDbPerBlock();
	}

	/** The profile of the given speaker kind. */
	public DeviceProfile profile(SpeakerKind kind) {
		return profiles.of(kind);
	}

	/** The same settings with every value brought into its bounds; {@code warn} hears about each change. */
	public AcousticSettings clamped(Consumer<String> warn) {
		return new AcousticSettings(
				ROLLOFF.apply("rolloff", rolloff, warn),
				FADE_FRACTION.apply("fadeFraction", fadeFraction, warn),
				AUDIBILITY_DB.apply("audibilityThresholdDb", audibilityThresholdDb, warn),
				MAX_RANGE.apply("maxRange", maxRange, warn),
				REFERENCE_DB.apply("referenceLevelDb", referenceLevelDb, warn),
				clampedProfiles(warn),
				occlusion.clamped(warn),
				reverb.clamped(warn),
				new CableLimits(CABLE_LENGTH.apply("maxCableLength", cables.maxLength(), warn),
						(int) LINKED_SPEAKERS.apply("maxLinkedSpeakers", cables.maxSpeakers(), warn),
						(int) CABLE_CLIPS.apply("maxCableClips", cables.maxClips(), warn)),
				amps);
	}

	private DeviceProfiles clampedProfiles(Consumer<String> warn) {
		Map<SpeakerKind, DeviceProfile> all = new EnumMap<>(SpeakerKind.class);
		for (SpeakerKind kind : SpeakerKind.values()) {
			all.put(kind, clampedProfile(kind, warn));
		}
		return new DeviceProfiles(all);
	}

	/** The profile of {@code kind} with every value brought into its bounds. */
	private DeviceProfile clampedProfile(SpeakerKind kind, Consumer<String> warn) {
		DeviceProfile p = profile(kind);
		String prefix = "profiles." + kind.id() + ".";
		return new DeviceProfile(
				POWER_WATTS.apply(prefix + "powerWatts", p.powerWatts(), warn),
				SENSITIVITY_DB.apply(prefix + "sensitivityDb", p.sensitivityDb(), warn),
				BASS_CUT_DB.apply(prefix + "bassCutDb", p.bassCutDb(), warn),
				BASS_CUT_HZ.apply(prefix + "bassCutHz", p.bassCutHz(), warn),
				clampedCut(prefix + "lowCutHz", p.lowCutHz(), warn),
				clampedCut(prefix + "highCutHz", p.highCutHz(), warn));
	}

	/** A cut brought into its bounds; 0, which means no cut, is always allowed. */
	private static double clampedCut(String name, double hz, Consumer<String> warn) {
		return hz == 0 ? 0 : CUT_HZ.apply(name, hz, warn);
	}
}
