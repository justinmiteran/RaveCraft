package com.ravecraft.mod.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.occlusion.AcousticMaterial;
import com.ravecraft.mod.core.acoustics.occlusion.AcousticMedium;
import com.ravecraft.mod.core.acoustics.occlusion.OcclusionSettings;
import com.ravecraft.mod.core.acoustics.reverb.EchoSettings;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.ReverbSettings;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AcousticSettingsJsonTest {
	private final List<String> warnings = new ArrayList<>();

	private AcousticSettingsJson.Result result(String json) {
		return AcousticSettingsJson.read(new StringReader(json), warnings::add);
	}

	private AcousticSettings read(String json) {
		return result(json).settings();
	}

	private static AcousticMaterial material(OcclusionSettings o, String name) {
		return o.materials().stream().filter(m -> m.name().equals(name)).findFirst().orElseThrow();
	}

	@Test
	void roundTrip() {
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(AcousticSettings.DEFAULT, out);
		assertEquals(AcousticSettings.DEFAULT, read(out.toString()));
		assertEquals(List.of(), warnings);
	}

	@Test
	void missingFieldsUseDefaults() {
		AcousticSettings settings = read("{\"rolloff\":0.5}");
		assertEquals(0.5, settings.rolloff());
		assertEquals(AcousticSettings.DEFAULT.fadeFraction(), settings.fadeFraction());
		assertEquals(AcousticSettings.DEFAULT.profiles(), settings.profiles());
	}

	@Test
	void corruptFileGivesDefaults() {
		AcousticSettingsJson.Result r = result("{not json");
		assertEquals(AcousticSettings.DEFAULT, r.settings());
		assertTrue(r.complete(), "a broken file must not be rewritten");
		assertEquals(1, warnings.size(), warnings.toString());
	}

	@Test
	void outOfRangeIsClamped() {
		assertEquals(115, read("{\"profiles\":{\"portable\":{\"sensitivityDb\":999}}}").profile(SpeakerKind.PORTABLE).sensitivityDb());
	}

	@Test
	void readsNewFields() {
		AcousticSettings settings = read("{\"audibilityThresholdDb\":60,\"maxRange\":128,"
				+ "\"profiles\":{\"portable\":{\"powerWatts\":40,\"sensitivityDb\":90}}}");
		assertEquals(60, settings.audibilityThresholdDb());
		assertEquals(128, settings.maxRange());
		assertEquals(40, settings.profile(SpeakerKind.PORTABLE).powerWatts());
		assertEquals(90, settings.profile(SpeakerKind.PORTABLE).sensitivityDb());
	}

	@Test
	void missingPartyUsesDefault() {
		AcousticSettings s = read("{\"profiles\":{\"portable\":{\"powerWatts\":40}}}");
		assertEquals(DeviceProfile.PARTY, s.profile(SpeakerKind.PARTY));
		assertEquals(40, s.profile(SpeakerKind.PORTABLE).powerWatts());
	}

	@Test
	void partySectionIsRead() {
		assertEquals(200, read("{\"profiles\":{\"party\":{\"powerWatts\":200}}}")
				.profile(SpeakerKind.PARTY).powerWatts());
	}

	@Test
	void acceptsComments() {
		AcousticSettings settings = read("""
				{
				  // a line comment
				  "rolloff": 0.5, /* a block comment */
				  "profiles": { "portable": { "powerWatts": 40 } }
				}
				""");
		assertEquals(0.5, settings.rolloff());
		assertEquals(40, settings.profile(SpeakerKind.PORTABLE).powerWatts());
		assertEquals(List.of(), warnings);
	}

	@Test
	void defaultFileExplainsEverySetting() {
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(AcousticSettings.DEFAULT, out);
		String text = out.toString();
		for (String key : List.of("rolloff", "fadeFraction", "audibilityThresholdDb", "maxRange",
				"powerWatts", "sensitivityDb", "bassCutDb", "bassCutHz", "occlusion", "enabled", "maxLossDb", "media",
				"impedance", "lossDbPerBlock", "highLossDbPerBlock", "interfaceScale", "interfaceHighRatio",
				"dimensions", "materials", "lossDb", "highLossDb", "detours", "bendLossDb", "bendHighLossDb")) {
			int at = text.indexOf("\"" + key + "\":");
			assertTrue(at > 0, key + " missing");
			String before = text.substring(0, text.lastIndexOf('\n', at)).stripTrailing();
			String lineAbove = before.substring(before.lastIndexOf('\n') + 1).trim();
			assertTrue(lineAbove.startsWith("//"), key + " has no comment line above it");
		}
		assertFalse(text.contains("airAbsorptionDbPerBlock"));
	}

	@Test
	void readsOcclusionSection() {
		AcousticSettingsJson.Result r = result("""
				{ "occlusion": { "maxLossDb": 40,
				  "materials": { "stone": { "lossDb": 10, "highLossDb": 5 }, "rubber": { "lossDb": 25, "highLossDb": 30 } },
				  "dimensions": { "ad_astra:moon": "vacuum" } } }
				""");
		OcclusionSettings o = r.settings().occlusion();
		assertEquals(40, o.maxLossDb());
		assertEquals(new AcousticMaterial("stone", 10, 5, 0.02), material(o, "stone"));
		assertEquals(new AcousticMaterial("rubber", 25, 30), material(o, "rubber"));
		assertEquals("vacuum", o.dimensionMedium("ad_astra:moon").name());
		assertFalse(r.complete());
	}

	@Test
	void oldFileMigratesAndAsksRewrite() {
		AcousticSettingsJson.Result r = result("{\"airAbsorptionDbPerBlock\": 0.1}");
		assertEquals(0.1, r.settings().occlusion().air().highLossDbPerBlock());
		assertFalse(r.complete());
	}

	@Test
	void migratedOldAirKeyKeepsItsOldRange() {
		assertEquals(1, result("{\"airAbsorptionDbPerBlock\": 5}").settings().occlusion().air().highLossDbPerBlock());
		assertEquals(0, result("{\"airAbsorptionDbPerBlock\": -2}").settings().occlusion().air().highLossDbPerBlock());
	}

	@Test
	void mediaAirWinsOverTheOldKey() {
		AcousticSettingsJson.Result r = result("""
				{ "airAbsorptionDbPerBlock": 0.1,
				  "occlusion": { "media": { "air": { "impedance": 415, "lossDbPerBlock": 0, "highLossDbPerBlock": 0.3 } } } }
				""");
		assertEquals(0.3, r.settings().occlusion().air().highLossDbPerBlock());
		assertFalse(r.complete());
	}

	@Test
	void writtenFileIsIndentedByNesting() {
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(AcousticSettings.DEFAULT, out);
		int depth = 0;
		for (String line : out.toString().split("\n")) {
			String trimmed = line.strip();
			String code = trimmed.startsWith("//") ? "" : trimmed.replaceAll("\"[^\"]*\"", "");
			int closing = code.startsWith("}") ? 1 : 0;
			if (!trimmed.isEmpty() && depth > 0) {
				assertEquals(2 * (depth - closing), line.length() - line.stripLeading().length(), line);
			}
			depth += code.chars().filter(c -> c == '{').count() - code.chars().filter(c -> c == '}').count();
		}
		assertEquals(0, depth);
	}

	@Test
	void writtenDefaultsAreComplete() {
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(AcousticSettings.DEFAULT, out);
		AcousticSettingsJson.Result r = result(out.toString());
		assertEquals(AcousticSettings.DEFAULT, r.settings());
		assertTrue(r.complete());
	}

	@Test
	void customListsRoundTrip() {
		OcclusionSettings d = OcclusionSettings.DEFAULT;
		List<AcousticMaterial> materials = new ArrayList<>(d.materials());
		materials.add(new AcousticMaterial("rubber", 25, 30, 0.6));
		List<AcousticMedium> media = new ArrayList<>(d.media());
		media.add(new AcousticMedium("slime", 2_000_000, 1.5, 2.5, 7, 9, 0.5, 0.3));
		OcclusionSettings custom = new OcclusionSettings(d.enabled(), d.maxLossDb(), media, d.interfaceScale(),
				d.interfaceHighRatio(), Map.of("ad_astra:moon", "vacuum"), materials, d.detours(), d.bendLossDb(),
				d.bendHighLossDb());
		AcousticSettings s = AcousticSettings.DEFAULT;
		AcousticSettings withCustom = new AcousticSettings(s.rolloff(), s.fadeFraction(), s.audibilityThresholdDb(),
				s.maxRange(), s.referenceLevelDb(), s.profiles(), custom, s.reverb(), s.cables(), s.amps());
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(withCustom, out);
		AcousticSettingsJson.Result r = result(out.toString());
		assertEquals(withCustom, r.settings());
		assertTrue(r.complete());
	}

	@Test
	void reverbRoundTrips() {
		List<FluidReverb> media = new ArrayList<>(ReverbSettings.DEFAULT.media());
		media.add(new FluidReverb("slime", 2.5, 0.5, 0.6, 0.2, 0.7, true, 0.8, 3));
		ReverbSettings custom = new ReverbSettings(false, 90, 8, 0.5, 12,
				new EchoSettings(20, 30, 6, 0.3, 0.4, 0.25, 0.7), media);
		AcousticSettings s = AcousticSettings.DEFAULT;
		AcousticSettings withCustom = new AcousticSettings(s.rolloff(), s.fadeFraction(), s.audibilityThresholdDb(),
				s.maxRange(), s.referenceLevelDb(), s.profiles(), s.occlusion(), custom, s.cables(), s.amps());
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(withCustom, out);
		AcousticSettingsJson.Result r = result(out.toString());
		assertEquals(withCustom, r.settings());
		assertTrue(r.complete());
	}

	@Test
	void fileWithoutReverbIsIncompleteAndTakesDefaults() {
		AcousticSettingsJson.Result r = result("{ \"rolloff\": 1 }");
		assertEquals(ReverbSettings.DEFAULT, r.settings().reverb());
		assertFalse(r.complete());
	}

	@Test
	void fileWithoutAbsorptionIsIncompleteAndTakesDefaults() {
		AcousticSettingsJson.Result r = result("""
				{ "occlusion": {
				  "media": { "water": { "impedance": 1480000, "lossDbPerBlock": 0, "highLossDbPerBlock": 0.02 } },
				  "materials": { "stone": { "lossDb": 15, "highLossDb": 30 } } } }
				""");
		OcclusionSettings o = r.settings().occlusion();
		assertEquals(0.02, material(o, "stone").absorption());
		assertEquals(0.01, o.medium("water").surfaceAbsorption());
		assertFalse(r.complete());
	}

	@Test
	void anOldFileTakesTheNewDefaults() {
		AcousticSettingsJson.Result result = result("{\"profiles\": {\"portable\": {\"powerWatts\": 20}}}");
		assertFalse(result.complete());
		assertEquals(new CableLimits(12, 64, 128), result.settings().cables());
		assertEquals(70, result.settings().profile(SpeakerKind.RUBBER_TOP).lowCutHz());
	}

	@Test
	void newSettingsAreClamped() {
		AcousticSettings s = read("{\"maxCableLength\": 900, \"maxLinkedSpeakers\": 0, \"maxCableClips\": 9000, "
				+ "\"profiles\": {\"rubber_sub\": "
				+ "{\"lowCutHz\": 5, \"highCutHz\": 90000}}}");
		assertEquals(new CableLimits(64, 1, 512), s.cables());
		assertEquals(20, s.profile(SpeakerKind.RUBBER_SUB).lowCutHz());
		assertEquals(20_000, s.profile(SpeakerKind.RUBBER_SUB).highCutHz());
	}

	@Test
	void writtenDefaultsReadBackWhole() {
		StringWriter out = new StringWriter();
		AcousticSettingsWriter.write(AcousticSettings.DEFAULT, out);
		AcousticSettingsJson.Result result = result(out.toString());
		assertTrue(result.complete());
		assertEquals(AcousticSettings.DEFAULT, result.settings());
	}

	@Test
	void anOldFileTakesTheDefaultReferenceLevel() {
		assertEquals(98, read("{\"maxRange\": 200}").referenceLevelDb());
	}

	@Test
	void readsTheReferenceLevel() {
		assertEquals(105, read("{referenceLevelDb: 105}").referenceLevelDb());
	}

	@Test
	void clampsTheReferenceLevel() {
		assertEquals(70, read("{referenceLevelDb: 60}").referenceLevelDb());
		assertEquals(1, warnings.stream().filter(w -> w.contains("referenceLevelDb")).count(), warnings.toString());
		warnings.clear();
		assertEquals(130, read("{referenceLevelDb: 140}").referenceLevelDb());
		assertEquals(1, warnings.stream().filter(w -> w.contains("referenceLevelDb")).count(), warnings.toString());
	}

	@Test
	void writesTheReferenceLevel() {
		AcousticSettings d = AcousticSettings.DEFAULT;
		AcousticSettings loud = new AcousticSettings(d.rolloff(), d.fadeFraction(), d.audibilityThresholdDb(),
				d.maxRange(), 110, d.profiles(), d.occlusion(), d.reverb(), d.cables(), d.amps());
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(loud, out);
		assertEquals(110, read(out.toString()).referenceLevelDb());
	}

	@Test
	void malformedEntriesTakeTheirDefaults() {
		AcousticSettings d = AcousticSettings.DEFAULT;
		AcousticSettingsJson.Result r = result("""
				{ "profiles": 3,
				  "occlusion": { "media": { "air": 3 }, "materials": { "stone": "x" },
				    "dimensions": { "a:b": 4, "c:d": "vacuum" } },
				  "reverb": { "media": { "water": true } } }
				""");
		AcousticSettings s = r.settings();
		assertEquals(d.profiles(), s.profiles());
		assertEquals(d.occlusion().air(), s.occlusion().air());
		assertEquals(material(d.occlusion(), "stone"), material(s.occlusion(), "stone"));
		assertEquals("vacuum", s.occlusion().dimensionMedium("c:d").name());
		assertTrue(warnings.stream().anyMatch(w -> w.contains("occlusion.dimensions.a:b")), warnings.toString());
		FluidReverb water = d.reverb().media().stream().filter(f -> f.medium().equals("water")).findFirst().orElseThrow();
		assertTrue(s.reverb().media().contains(water), s.reverb().media().toString());
		assertFalse(r.complete());
	}

	@Test
	void readsAmplifierWatts() {
		AcousticSettings s = read("{\"amplifiers\": {\"compactWatts\": 800}}");
		assertEquals(800, s.amps().watts(AmpModel.COMPACT));
		assertEquals(1000, s.amps().watts(AmpModel.TOURING));
		assertEquals(AmpPowers.DEFAULT, read("{}").amps());
		assertEquals(List.of(), warnings);
	}

	@Test
	void clampsAmplifierWattsWithAWarning() {
		assertEquals(0.1, read("{\"amplifiers\": {\"touringWatts\": -1}}").amps().watts(AmpModel.TOURING));
		assertTrue(warnings.stream().anyMatch(w -> w.contains("amplifiers.touringWatts")), warnings.toString());
	}

	@Test
	void amplifierWattsRoundTrip() {
		AcousticSettings d = AcousticSettings.DEFAULT;
		AcousticSettings custom = new AcousticSettings(d.rolloff(), d.fadeFraction(), d.audibilityThresholdDb(),
				d.maxRange(), d.referenceLevelDb(), d.profiles(), d.occlusion(), d.reverb(), d.cables(),
				new AmpPowers(Map.of(AmpModel.COMPACT, 500.0, AmpModel.FESTIVAL, 3000.0)));
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(custom, out);
		AcousticSettingsJson.Result r = result(out.toString());
		assertEquals(custom, r.settings());
		assertTrue(r.complete());
	}

	@Test
	void aFileFromBeforeTheRaveSpeakersTakesTheirDefaults() {
		StringWriter out = new StringWriter();
		AcousticSettingsJson.write(AcousticSettings.DEFAULT, out);
		JsonObject file = JsonParser.parseString(out.toString()).getAsJsonObject();
		for (SpeakerKind kind : List.of(SpeakerKind.RAVE_SUB, SpeakerKind.RAVE_MID, SpeakerKind.RAVE_HIGH)) {
			assertNotNull(file.getAsJsonObject("profiles").remove(kind.id()), kind.id());
		}
		AcousticSettingsJson.Result old = result(file.toString());
		assertEquals(AcousticSettings.DEFAULT, old.settings());
		assertFalse(old.complete());
		assertEquals(List.of(), warnings);
	}
}
