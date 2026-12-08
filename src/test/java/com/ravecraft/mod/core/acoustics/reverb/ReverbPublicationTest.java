package com.ravecraft.mod.core.acoustics.reverb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReverbPublicationTest {
	private static final ReverbParams ROOM = new ReverbParams(2, 0.5, 0.3, 0.2, 0.01, 0.02, 1, 1, 0.99);
	private static final EchoSettings LOUD_ECHO = new EchoSettings(17, 35, 4, 0.2, 0.9, 0.15, 0.5);

	@Test
	void startsSilent() {
		ReverbPublication publication = new ReverbPublication();
		assertFalse(publication.changed(ReverbParams.SILENT, ReverbParams.SILENT, ReverbParams.SILENT, Echo.NONE,
				EchoSettings.DEFAULT));
		assertEquals(EchoSettings.DEFAULT, publication.echoSettings());
	}

	@Test
	void sameValuesAreNotChanged() {
		ReverbPublication publication = new ReverbPublication();
		publication.changed(ROOM, ReverbParams.SILENT, ROOM, Echo.NONE, EchoSettings.DEFAULT);
		assertFalse(publication.changed(ROOM, ReverbParams.SILENT, ROOM, Echo.NONE, EchoSettings.DEFAULT));
	}

	@Test
	void anyChangeIsChanged() {
		ReverbParams s = ReverbParams.SILENT;
		assertTrue(new ReverbPublication().changed(ROOM, s, s, Echo.NONE, EchoSettings.DEFAULT));
		assertTrue(new ReverbPublication().changed(s, ROOM, s, Echo.NONE, EchoSettings.DEFAULT));
		assertTrue(new ReverbPublication().changed(s, s, ROOM, Echo.NONE, EchoSettings.DEFAULT));
		assertTrue(new ReverbPublication().changed(s, s, s, new Echo(0.1, 0.5), EchoSettings.DEFAULT));
		assertTrue(new ReverbPublication().changed(s, s, s, Echo.NONE, LOUD_ECHO));
	}

	@Test
	void changedRemembersValues() {
		ReverbPublication publication = new ReverbPublication();
		publication.changed(ReverbParams.SILENT, ReverbParams.SILENT, ReverbParams.SILENT, Echo.NONE, LOUD_ECHO);
		assertEquals(LOUD_ECHO, publication.echoSettings());
	}
}
