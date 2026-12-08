package com.ravecraft.mod.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ravecraft.mod.core.acoustics.occlusion.AcousticMaterial;
import com.ravecraft.mod.core.acoustics.occlusion.AcousticMedium;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionSettings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Reads the {@code occlusion} section of the settings file: the media, the materials and the dimensions. */
final class OcclusionJson {
	/** The 4a key, now the treble loss of the air medium. */
	static final String OLD_AIR_KEY = "airAbsorptionDbPerBlock";

	private OcclusionJson() {
	}

	/** Reads the {@code occlusion} section of {@code root}, each missing key taking its value in {@code d}. */
	static OcclusionSettings read(JsonReading r, JsonObject root, OcclusionSettings d, Consumer<String> warn) {
		JsonObject o = r.object(root, "occlusion");
		List<AcousticMedium> media = media(r, o, defaultMedia(root, o, d, warn));
		List<AcousticMaterial> materials = materials(r, o, d);
		Map<String, String> dimensions = dimensions(r, o, warn);
		return new OcclusionSettings(r.bool(o, "enabled", d.enabled()), r.number(o, "maxLossDb", d.maxLossDb()), media,
				r.number(o, "interfaceScale", d.interfaceScale()),
				r.number(o, "interfaceHighRatio", d.interfaceHighRatio()), dimensions, materials,
				r.bool(o, "detours", d.detours()), r.number(o, "bendLossDb", d.bendLossDb()),
				r.number(o, "bendHighLossDb", d.bendHighLossDb()));
	}

	/** The default media, with the treble loss of air migrated from {@link #OLD_AIR_KEY} when the file has it. */
	private static List<AcousticMedium> defaultMedia(JsonObject root, JsonObject o, OcclusionSettings d,
			Consumer<String> warn) {
		List<AcousticMedium> defaultMedia = new ArrayList<>(d.media());
		boolean fileDefinesAir = o.has("media") && o.get("media").isJsonObject() && o.getAsJsonObject("media").has("air");
		if (root.has(OLD_AIR_KEY) && !fileDefinesAir) {
			// Migration: the old key becomes the treble loss of the air medium, unless the file defines air itself. It
			// keeps the 4a range [0, 1], narrower than a medium's.
			double raw = root.get(OLD_AIR_KEY).getAsDouble();
			double old = Double.isNaN(raw) ? 0 : Math.clamp(raw, 0, 1);
			if (old != raw) {
				warn.accept(OLD_AIR_KEY + " = " + raw + " is out of [0, 1], using " + old);
			}
			defaultMedia.replaceAll(m -> m.name().equals("air")
					? new AcousticMedium(m.name(), m.impedance(), m.lossDbPerBlock(), old) : m);
		}
		return defaultMedia;
	}

	/** The media of the {@code occlusion} section {@code o}, starting from {@code defaultMedia}. */
	private static List<AcousticMedium> media(JsonReading r, JsonObject o, List<AcousticMedium> defaultMedia) {
		// Entries keep file order and start from the default of the same name; defaults the file lacks follow them.
		List<AcousticMedium> media = new ArrayList<>();
		for (Map.Entry<String, JsonElement> e : r.object(o, "media").entrySet()) {
			AcousticMedium base = JsonReading.named(defaultMedia, e.getKey(), AcousticMedium::name,
					new AcousticMedium(e.getKey(), 0, 0, 0));
			JsonObject m = JsonReading.asObject(e.getValue());
			media.add(new AcousticMedium(e.getKey(), r.number(m, "impedance", base.impedance()),
					r.number(m, "lossDbPerBlock", base.lossDbPerBlock()),
					r.number(m, "highLossDbPerBlock", base.highLossDbPerBlock()),
					r.number(m, "listenerLossDb", base.listenerLossDb()),
					r.number(m, "listenerHighLossDb", base.listenerHighLossDb()),
					r.number(m, "listenerBlur", base.listenerBlur()),
					r.number(m, "surfaceAbsorption", base.surfaceAbsorption())));
		}
		r.addMissing(media, defaultMedia, AcousticMedium::name);
		return media;
	}

	/** The materials of the {@code occlusion} section {@code o}, starting from those of {@code d}. */
	private static List<AcousticMaterial> materials(JsonReading r, JsonObject o, OcclusionSettings d) {
		List<AcousticMaterial> materials = new ArrayList<>();
		for (Map.Entry<String, JsonElement> e : r.object(o, "materials").entrySet()) {
			AcousticMaterial base = JsonReading.named(d.materials(), e.getKey(), AcousticMaterial::name,
					new AcousticMaterial(e.getKey(), 0, 0));
			JsonObject m = JsonReading.asObject(e.getValue());
			materials.add(new AcousticMaterial(e.getKey(), r.number(m, "lossDb", base.lossDb()),
					r.number(m, "highLossDb", base.highLossDb()),
					r.number(m, "absorption", base.absorption())));
		}
		r.addMissing(materials, d.materials(), AcousticMaterial::name);
		return materials;
	}

	/** The medium of each dimension named in the {@code occlusion} section {@code o}; drops the others. */
	private static Map<String, String> dimensions(JsonReading r, JsonObject o, Consumer<String> warn) {
		Map<String, String> dimensions = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> e : r.object(o, "dimensions").entrySet()) {
			JsonElement v = e.getValue();
			if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isString()) {
				dimensions.put(e.getKey(), v.getAsString());
			} else {
				warn.accept("occlusion.dimensions." + e.getKey() + " is not a medium name, dropped");
			}
		}
		return dimensions;
	}
}
