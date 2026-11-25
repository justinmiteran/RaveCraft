package com.ravecraft.mod.core.acoustics;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * The data sheet of every kind of speaker. A kind left out takes its default.
 *
 * @param byKind the data sheets, one per kind
 */
public record DeviceProfiles(Map<SpeakerKind, DeviceProfile> byKind) {
	private static final Map<SpeakerKind, DeviceProfile> DEFAULTS = Map.of(
			SpeakerKind.PORTABLE, DeviceProfile.PORTABLE,
			SpeakerKind.PARTY, DeviceProfile.PARTY,
			SpeakerKind.RUBBER_TOP, new DeviceProfile(150, 90, 0, 80, 70, 0),
			SpeakerKind.RUBBER_SUB, new DeviceProfile(300, 88, 0, 80, 40, 120),
			SpeakerKind.MOLDED_TOP, new DeviceProfile(100, 93, 0, 80, 90, 0),
			SpeakerKind.MOLDED_SUB, new DeviceProfile(350, 86, 0, 80, 30, 100));
	/** The data sheets of a server that changed nothing. */
	public static final DeviceProfiles DEFAULT = new DeviceProfiles(DEFAULTS);

	/**
	 * Completes the data sheets with the default ones.
	 *
	 * @param byKind the data sheets that are known
	 */
	public DeviceProfiles {
		Map<SpeakerKind, DeviceProfile> all = new EnumMap<>(DEFAULTS);
		all.putAll(byKind);
		byKind = Collections.unmodifiableMap(all);
	}

	/**
	 * The profile of the given speaker kind.
	 *
	 * @param kind the kind of speaker
	 * @return its data sheet
	 */
	public DeviceProfile of(SpeakerKind kind) {
		return byKind.get(kind);
	}

	/**
	 * These profiles with one of them replaced.
	 *
	 * @param kind the kind of speaker
	 * @param profile its new data sheet
	 * @return the new set
	 */
	public DeviceProfiles with(SpeakerKind kind, DeviceProfile profile) {
		Map<SpeakerKind, DeviceProfile> all = new EnumMap<>(byKind);
		all.put(kind, profile);
		return new DeviceProfiles(all);
	}
}
