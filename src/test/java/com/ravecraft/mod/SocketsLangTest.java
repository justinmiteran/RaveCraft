package com.ravecraft.mod;

import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ravecraft.mod.core.sockets.Compass;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SocketsLangTest {
	private static final Path FR = Path.of("src/main/resources/assets/ravecraft/lang/fr_fr.json");
	private static final String KEY = "screen.ravecraft.sockets.";

	@Test
	void frenchDirectionElidesTheArticle() throws IOException {
		JsonObject lang = JsonParser.parseString(Files.readString(FR, StandardCharsets.UTF_8)).getAsJsonObject();
		String toward = lang.get(KEY + "toward").getAsString();
		for (Compass compass : Compass.values()) {
			if (compass != Compass.VERTICAL) {
				String line = toward.replace("%s", lang.get(KEY + "compass." + compass.id()).getAsString());
				assertFalse(line.matches(".* le [aeiou].*"), line);
			}
		}
	}
}
