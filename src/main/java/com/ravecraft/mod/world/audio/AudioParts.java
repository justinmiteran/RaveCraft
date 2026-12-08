package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.world.ServerParts;
import net.minecraft.server.MinecraftServer;

/**
 * The speakers' state on one server: where each speaker is, what plays, who watches and who was told. Each part gets
 * this object in its constructor and finds the others through it.
 */
public final class AudioParts {
	private final MinecraftServer server;
	private final AudioNotices notices;
	private final SpeakerHosts hosts;
	private final DroppedSpeakers drops;
	private final ParkedSpeakers parked;
	private final CarriedSpeakers carried;
	private final StreamSessions sessions;
	private final PlayingSpeakers playing;
	private final SpeakerTransport transport;
	private final SpeakerPlayback playback;
	private final SpeakerWatchers watchers;
	private final PlayerOutputs outputs;
	private final NowPlaying nowPlaying;
	private final SpeakerHostNotices hostNotices;
	private final StreamOutputNotices outputNotices;

	/**
	 * Builds the speakers' state of {@code server}.
	 *
	 * @param server the server
	 * @param notices how the speakers tell players what happens
	 */
	public AudioParts(MinecraftServer server, AudioNotices notices) {
		this.server = server;
		this.notices = notices;
		this.hosts = new SpeakerHosts(this);
		this.drops = new DroppedSpeakers(this);
		this.parked = new ParkedSpeakers(this);
		this.carried = new CarriedSpeakers(this);
		this.sessions = new StreamSessions(this);
		this.playing = new PlayingSpeakers();
		this.transport = new SpeakerTransport(this);
		this.playback = new SpeakerPlayback(this);
		this.watchers = new SpeakerWatchers(this);
		this.outputs = new PlayerOutputs();
		this.nowPlaying = new NowPlaying(this);
		this.hostNotices = new SpeakerHostNotices(this);
		this.outputNotices = new StreamOutputNotices(this);
	}

	/**
	 * The speakers' state of {@code server}.
	 *
	 * @param server the server
	 * @return its speakers' state
	 */
	public static AudioParts of(MinecraftServer server) {
		return ServerParts.of(server).audio();
	}

	MinecraftServer server() {
		return server;
	}

	AudioNotices notices() {
		return notices;
	}

	SpeakerHosts hosts() {
		return hosts;
	}

	DroppedSpeakers drops() {
		return drops;
	}

	ParkedSpeakers parked() {
		return parked;
	}

	CarriedSpeakers carried() {
		return carried;
	}

	StreamSessions sessions() {
		return sessions;
	}

	PlayingSpeakers playing() {
		return playing;
	}

	SpeakerTransport transport() {
		return transport;
	}

	SpeakerPlayback playback() {
		return playback;
	}

	SpeakerWatchers watchers() {
		return watchers;
	}

	PlayerOutputs outputs() {
		return outputs;
	}

	NowPlaying nowPlaying() {
		return nowPlaying;
	}

	SpeakerHostNotices hostNotices() {
		return hostNotices;
	}

	StreamOutputNotices outputNotices() {
		return outputNotices;
	}
}
