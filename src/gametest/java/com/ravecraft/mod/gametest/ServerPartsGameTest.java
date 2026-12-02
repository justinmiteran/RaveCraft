package com.ravecraft.mod.gametest;

import com.ravecraft.mod.world.ServerParts;
import com.ravecraft.mod.world.audio.AudioParts;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

public class ServerPartsGameTest {
	@GameTest
	public void serverCarriesOneStateObject(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		h.assertTrue(ServerParts.of(server) == ServerParts.of(server), "same server parts");
		h.assertTrue(AudioParts.of(server) == ServerParts.of(server).audio(), "audio parts held by the server parts");
		h.assertTrue(SpeakerPlayback.of(server) == SpeakerPlayback.of(server), "same playback");
		h.succeed();
	}
}
