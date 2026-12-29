package com.ravecraft.mod.world;

import com.ravecraft.mod.config.AcousticConfig;
import com.ravecraft.mod.config.ConfigFiles;
import com.ravecraft.mod.world.audio.AudioNotices;
import com.ravecraft.mod.world.audio.AudioParts;
import com.ravecraft.mod.world.cable.CableNotices;
import com.ravecraft.mod.world.cable.CableParts;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;

/** The state of the game on one server: built with the server, dropped with it, never shared between two servers. */
public final class ServerParts {
	private final AudioParts audio;
	private final CableParts cables;
	private final AcousticConfig acoustics;
	private final LiftNotices lifts;

	/**
	 * Builds the state of {@code server}.
	 *
	 * @param server the server
	 * @param audioNotices how the speakers tell players what happens
	 * @param cableNotices how the cables tell players what happens
	 * @param lifts how tripods and chain hoists tell players what moved
	 */
	public ServerParts(MinecraftServer server, AudioNotices audioNotices, CableNotices cableNotices,
			LiftNotices lifts) {
		this.audio = new AudioParts(server, audioNotices);
		this.cables = new CableParts(server, cableNotices);
		this.acoustics = new AcousticConfig(cables::acousticsChanged);
		this.lifts = lifts;
	}

	/** Loads the acoustic settings when the server starts. */
	public static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(server ->
				of(server).acoustics.load(ConfigFiles.file(AcousticConfig.FILE_NAME)));
	}

	/**
	 * The state of {@code server}.
	 *
	 * @param server the server
	 * @return its state
	 */
	public static ServerParts of(MinecraftServer server) {
		return ((ModServer) server).ravecraft$parts();
	}

	/**
	 * The speakers' state.
	 *
	 * @return the speakers' state
	 */
	public AudioParts audio() {
		return audio;
	}

	/**
	 * The cables' state.
	 *
	 * @return the cables' state
	 */
	public CableParts cables() {
		return cables;
	}

	/**
	 * The acoustic settings, loaded when the server starts.
	 *
	 * @return the acoustic settings
	 */
	public AcousticConfig acoustics() {
		return acoustics;
	}

	/**
	 * How tripods and chain hoists tell players what moved.
	 *
	 * @return their notices
	 */
	public LiftNotices lifts() {
		return lifts;
	}
}
