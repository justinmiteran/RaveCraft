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
	private static final Map<SpeakerKind, DeviceProfile> DEFAULTS = defaults();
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

	/** The data sheet of every kind, as shipped. */
	private static Map<SpeakerKind, DeviceProfile> defaults() {
		Map<SpeakerKind, DeviceProfile> defaults = new EnumMap<>(SpeakerKind.class);
		defaults.put(SpeakerKind.PORTABLE, DeviceProfile.PORTABLE);
		defaults.put(SpeakerKind.PARTY, DeviceProfile.PARTY);
		defaults.put(SpeakerKind.RUBBER_TOP, DeviceProfile.RUBBER_TOP);
		defaults.put(SpeakerKind.RUBBER_SUB, DeviceProfile.RUBBER_SUB);
		defaults.put(SpeakerKind.MOLDED_TOP, DeviceProfile.MOLDED_TOP);
		defaults.put(SpeakerKind.MOLDED_SUB, DeviceProfile.MOLDED_SUB);
		defaults.put(SpeakerKind.BOOKSHELF, DeviceProfile.BOOKSHELF);
		defaults.put(SpeakerKind.TOWER, DeviceProfile.TOWER);
		defaults.put(SpeakerKind.HOME_SUB, DeviceProfile.HOME_SUB);
		defaults.put(SpeakerKind.LINE_ARRAY, DeviceProfile.LINE_ARRAY);
		defaults.put(SpeakerKind.FESTIVAL_SUB, DeviceProfile.FESTIVAL_SUB);
		defaults.put(SpeakerKind.RAVE_SUB, DeviceProfile.RAVE_SUB);
		defaults.put(SpeakerKind.RAVE_MID, DeviceProfile.RAVE_MID);
		defaults.put(SpeakerKind.RAVE_HIGH, DeviceProfile.RAVE_HIGH);
		return Collections.unmodifiableMap(defaults);
	}
}
