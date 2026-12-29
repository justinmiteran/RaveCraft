package com.ravecraft.mod.config;

import com.google.gson.JsonObject;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpPowers;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Reads and writes the {@code amplifiers} section of the settings file: the watts of each model. */
final class AmpsJson {
	private static final String SECTION = "amplifiers";
	/** One model; the closing quotes sit left of the text, so that it keeps its indentation. */
	private static final String ENTRY = """
			    // Power of one channel, in watts; bridged gives twice. Bounds: 0.1 to 100000.
			    "%s": %s\
			""";

	private AmpsJson() {
	}

	/** Reads the section of {@code root}, each missing key taking its value in {@code d}; values are bounded. */
	static AmpPowers read(JsonReading r, JsonObject root, AmpPowers d, Consumer<String> warn) {
		JsonObject o = r.object(root, SECTION);
		Map<AmpModel, Double> read = new EnumMap<>(AmpModel.class);
		for (AmpModel model : AmpModel.values()) {
			read.put(model, r.number(o, key(model), d.watts(model)));
		}
		AmpPowers powers = new AmpPowers(read);
		read.forEach((model, watts) -> {
			if (watts != powers.watts(model)) {
				warn.accept(SECTION + "." + key(model) + " = " + watts + " is out of bounds, using " + powers.watts(model));
			}
		});
		return powers;
	}

	/** The section as JSON text, followed by a blank line. */
	static String section(AmpPowers powers) {
		String all = Arrays.stream(AmpModel.values())
				.map(model -> ENTRY.formatted(key(model), AcousticSettingsWriter.n(powers.watts(model))))
				.collect(Collectors.joining(",\n\n"));
		return """
				  // The amplifiers: a speaker that asks more than its channel gives makes it clip, then trip.
				  "amplifiers": {
				""" + all + """

				  },

				""";
	}

	/** {@code compact_amplifier} is written {@code compactWatts}. */
	private static String key(AmpModel model) {
		return model.id().replace("_amplifier", "Watts");
	}
}
