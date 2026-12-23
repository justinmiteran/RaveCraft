package com.ravecraft.mod.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.function.Consumer;

/**
 * Reads and writes {@code config/ravecraft/server.json5}: JSON that may hold line and block comments. A missing
 * field takes its default; values are clamped. The file is written with a comment explaining each setting.
 */
public final class AcousticSettingsJson {
	private AcousticSettingsJson() {
	}

	/**
	 * What {@link #read} found: the settings, and whether the file held every setting and none of the retired keys.
	 * An incomplete file is rewritten by {@link AcousticConfig}, so it gains the new settings and their comments.
	 */
	public record Result(AcousticSettings settings, boolean complete) {
	}

	/**
	 * Reads settings, each missing key taking its default; an unreadable file gives the defaults.
	 *
	 * @param in the file's text
	 * @param warn receives a warning for each bad key
	 * @return the settings read, with the warnings
	 */
	public static Result read(Reader in, Consumer<String> warn) {
		AcousticSettings d = AcousticSettings.DEFAULT;
		try {
			JsonReader reader = new JsonReader(in);
			reader.setStrictness(Strictness.LENIENT);
			JsonElement root = JsonParser.parseReader(reader);
			if (reader.peek() != JsonToken.END_DOCUMENT) {
				throw new JsonParseException("unexpected content after the settings");
			}
			if (!root.isJsonObject()) {
				throw new JsonParseException("not an object");
			}
			JsonObject o = root.getAsJsonObject();
			JsonReading r = new JsonReading();
			AcousticSettings read = new AcousticSettings(
					r.number(o, "rolloff", d.rolloff()),
					r.number(o, "fadeFraction", d.fadeFraction()),
					r.number(o, "audibilityThresholdDb", d.audibilityThresholdDb()),
					r.number(o, "maxRange", d.maxRange()),
					r.number(o, "referenceLevelDb", d.referenceLevelDb()),
					ProfilesJson.read(r, o, d.profiles()),
					OcclusionJson.read(r, o, d.occlusion(), warn),
					ReverbJson.read(r, o, d.reverb()),
					new CableLimits(r.number(o, "maxCableLength", d.cables().maxLength()),
							(int) r.number(o, "maxLinkedSpeakers", d.cables().maxSpeakers()),
							(int) r.number(o, "maxCableClips", d.cables().maxClips())),
					AmpsJson.read(r, o, d.amps(), warn));
			if (o.has(OcclusionJson.OLD_AIR_KEY)) {
				r.incomplete();
			}
			return new Result(read.clamped(warn), r.complete());
		} catch (RuntimeException | IOException e) {
			// Complete on purpose: a broken file is never rewritten, the admin fixes it and keeps their settings.
			warn.accept("unreadable (" + e.getMessage() + "), using the defaults until the file is fixed");
			return new Result(d, true);
		}
	}

	/**
	 * Writes the settings as a commented file, one comment above each setting.
	 *
	 * @param s the settings to write
	 * @param out where the file goes
	 */
	public static void write(AcousticSettings s, Writer out) {
		AcousticSettingsWriter.write(s, out);
	}
}
