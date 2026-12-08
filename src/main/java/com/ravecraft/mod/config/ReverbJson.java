package com.ravecraft.mod.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ravecraft.mod.core.acoustics.reverb.EchoSettings;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.ReverbSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Reads the {@code reverb} section of the settings file: the reverb, its echo and the reverb of each fluid. */
final class ReverbJson {
	private ReverbJson() {
	}

	/** Reads the {@code reverb} section of {@code root}, each missing key taking its value in {@code d}. */
	static ReverbSettings read(JsonReading r, JsonObject root, ReverbSettings d) {
		JsonObject o = r.object(root, "reverb");
		return new ReverbSettings(r.bool(o, "enabled", d.enabled()), r.number(o, "rayLength", d.rayLength()),
				r.number(o, "maxDecaySeconds", d.maxDecaySeconds()), r.number(o, "maxWetGain", d.maxWetGain()),
				r.number(o, "sameSpaceLossDb", d.sameSpaceLossDb()), echo(r, r.object(o, "echo"), d.echo()),
				media(r, o, d.media()));
	}

	/** Reads the {@code echo} section {@code e}, each missing key taking its value in {@code d}. */
	private static EchoSettings echo(JsonReading r, JsonObject e, EchoSettings d) {
		return new EchoSettings(r.number(e, "minDistance", d.minDistance()),
				r.number(e, "maxDistance", d.maxDistance()), (int) r.number(e, "minRays", d.minRays()),
				r.number(e, "maxAbsorption", d.maxAbsorption()), r.number(e, "gain", d.gain()),
				r.number(e, "feedback", d.feedback()), r.number(e, "damping", d.damping()));
	}

	/** The fluid reverbs of the {@code reverb} section {@code o}, starting from {@code defaults}. */
	private static List<FluidReverb> media(JsonReading r, JsonObject o, List<FluidReverb> defaults) {
		// Entries keep file order and start from the default of the same name; defaults the file lacks follow them.
		List<FluidReverb> media = new ArrayList<>();
		for (Map.Entry<String, JsonElement> entry : r.object(o, "media").entrySet()) {
			FluidReverb base = JsonReading.named(defaults, entry.getKey(), FluidReverb::medium,
					new FluidReverb(entry.getKey(), 1, 1, 1, 0.3, 1, false, 0.4, 1.5));
			JsonObject m = JsonReading.asObject(entry.getValue());
			media.add(new FluidReverb(entry.getKey(), r.number(m, "decaySeconds", base.decaySeconds()),
					r.number(m, "density", base.density()), r.number(m, "diffusion", base.diffusion()),
					r.number(m, "gain", base.gain()), r.number(m, "decayHfRatio", base.decayHfRatio()),
					r.bool(m, "chorus", base.chorus()), r.number(m, "chorusRateHz", base.chorusRateHz()),
					r.number(m, "chorusDepthMs", base.chorusDepthMs())));
		}
		r.addMissing(media, defaults, FluidReverb::medium);
		return media;
	}
}
