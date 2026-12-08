package com.ravecraft.mod.config;

import com.google.gson.JsonObject;
import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.DeviceProfiles;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.EnumMap;
import java.util.Map;

/** Reads the {@code profiles} section of the settings file: one profile per speaker kind. */
final class ProfilesJson {
	private ProfilesJson() {
	}

	/** Reads the {@code profiles} section of {@code root}, each missing key taking its value in {@code d}. */
	static DeviceProfiles read(JsonReading r, JsonObject root, DeviceProfiles d) {
		JsonObject profiles = r.object(root, "profiles");
		Map<SpeakerKind, DeviceProfile> all = new EnumMap<>(SpeakerKind.class);
		for (SpeakerKind kind : SpeakerKind.values()) {
			all.put(kind, profile(r, r.object(profiles, kind.id()), d.of(kind)));
		}
		return new DeviceProfiles(all);
	}

	/** Reads one speaker profile, each missing key taking its value in {@code d}. */
	private static DeviceProfile profile(JsonReading r, JsonObject p, DeviceProfile d) {
		return new DeviceProfile(r.number(p, "powerWatts", d.powerWatts()), r.number(p, "sensitivityDb", d.sensitivityDb()),
				r.number(p, "bassCutDb", d.bassCutDb()), r.number(p, "bassCutHz", d.bassCutHz()),
				r.number(p, "lowCutHz", d.lowCutHz()), r.number(p, "highCutHz", d.highCutHz()));
	}
}
