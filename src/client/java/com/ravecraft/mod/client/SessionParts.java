package com.ravecraft.mod.client;

import com.ravecraft.mod.client.audio.ClientSpeakerHosts;
import com.ravecraft.mod.client.audio.LocalPlayback;
import com.ravecraft.mod.client.audio.MachineLoopSounds;
import com.ravecraft.mod.client.audio.SpeakerStates;
import com.ravecraft.mod.client.audio.render.AcousticRenderer;
import com.ravecraft.mod.client.audio.render.AcousticSettingsClient;
import com.ravecraft.mod.client.audio.render.ClientStreamOutputs;
import com.ravecraft.mod.client.audio.stream.NowPlayingToasts;
import com.ravecraft.mod.client.audio.stream.ReceivedStreams;
import com.ravecraft.mod.client.render.ClientNetworkView;
import com.ravecraft.mod.client.render.ClientPendingCables;
import com.ravecraft.mod.client.render.Glides;
import com.ravecraft.mod.client.render.SpeakerMeshRefresh;
import com.ravecraft.mod.client.screen.SpeakerScreen;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The state of RaveCraft for one connection: what the server told this client and what plays during the game. Built
 * with the connection and dropped with it, so nothing is left for the next one.
 */
public final class SessionParts {
	private final ClientStreamOutputs streamOutputs = new ClientStreamOutputs();
	private final ClientSpeakerHosts hosts = new ClientSpeakerHosts(streamOutputs);
	private final AcousticSettingsClient settings = new AcousticSettingsClient();
	private final SpeakerStates speakerStates = new SpeakerStates();
	private final ClientNetworkView networkView = new ClientNetworkView();
	private final ClientPendingCables pendingCables = new ClientPendingCables();
	private final SpeakerMeshRefresh meshRefresh = new SpeakerMeshRefresh();
	private final MachineLoopSounds machineLoops = new MachineLoopSounds();
	private final Glides glides;
	private final NowPlayingToasts toasts;
	private final ReceivedStreams receivedStreams;
	private final LocalPlayback localPlayback;
	private boolean closed;

	/**
	 * The state of a new connection; called once per connection, by the mixin on its listener.
	 *
	 * @param client the state of the client, whose audio output and track table the connection uses
	 */
	public SessionParts(ClientParts client) {
		AcousticRenderer renderer = client.acoustics().renderer();
		glides = new Glides(client.hiddenCells());
		toasts = new NowPlayingToasts(renderer, SessionParts::openSpeaker);
		receivedStreams = new ReceivedStreams(hosts, renderer);
		localPlayback = new LocalPlayback(receivedStreams, toasts, client.library());
	}

	private static Optional<UUID> openSpeaker() {
		return Minecraft.getInstance().gui.screen() instanceof SpeakerScreen screen
				? Optional.of(screen.speakerId())
				: Optional.empty();
	}

	/**
	 * The state of {@code connection}.
	 *
	 * @param connection the connection
	 * @return its state
	 */
	public static SessionParts of(ClientPacketListener connection) {
		return ((ModConnection) connection).ravecraft$session();
	}

	/**
	 * The state of the connection {@code minecraft} has, if any.
	 *
	 * @param minecraft the client
	 * @return the state, empty out of a game
	 */
	public static Optional<SessionParts> current(Minecraft minecraft) {
		ClientPacketListener connection = minecraft.getConnection();
		return connection == null ? Optional.empty() : Optional.of(of(connection));
	}

	/**
	 * Hands each payload of {@code type} the server sends to {@code handler}, with the state of the connection it
	 * came by. Fabric runs it on the client thread.
	 *
	 * @param type the payload type
	 * @param handler what to do with a payload
	 * @param <P> the payload
	 */
	public static <P extends CustomPacketPayload> void receive(CustomPacketPayload.Type<P> type,
			BiConsumer<SessionParts, P> handler) {
		ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) ->
				handler.accept(of(Objects.requireNonNull(context.client().getConnection())), payload));
	}

	/**
	 * Where the speakers heard by this client play from, and the outputs of its media players.
	 *
	 * @return the hosts
	 */
	public ClientSpeakerHosts hosts() {
		return hosts;
	}

	/**
	 * The speakers each media player sounds from.
	 *
	 * @return the outputs
	 */
	public ClientStreamOutputs streamOutputs() {
		return streamOutputs;
	}

	/**
	 * This player's tracks: queued, and streamed when the server orders it.
	 *
	 * @return the local playback
	 */
	public LocalPlayback localPlayback() {
		return localPlayback;
	}

	/**
	 * The streams this client hears.
	 *
	 * @return the received streams
	 */
	public ReceivedStreams receivedStreams() {
		return receivedStreams;
	}

	/**
	 * The "Now playing" toasts.
	 *
	 * @return the toasts
	 */
	public NowPlayingToasts toasts() {
		return toasts;
	}

	/**
	 * The loops of the working machines.
	 *
	 * @return the machine loops
	 */
	public MachineLoopSounds machineLoops() {
		return machineLoops;
	}

	/**
	 * The cable system the network tester shows.
	 *
	 * @return the network view
	 */
	public ClientNetworkView networkView() {
		return networkView;
	}

	/**
	 * The cables hanging from the players' hands.
	 *
	 * @return the pending cables
	 */
	public ClientPendingCables pendingCables() {
		return pendingCables;
	}

	/**
	 * The linked speakers whose blocks are drawn again.
	 *
	 * @return the mesh refresh
	 */
	public SpeakerMeshRefresh meshRefresh() {
		return meshRefresh;
	}

	/**
	 * The tripods and chain hoists that move on the screen.
	 *
	 * @return the movements
	 */
	public Glides glides() {
		return glides;
	}

	/**
	 * The latest queue state of each speaker whose screen this player opened.
	 *
	 * @return the speaker states
	 */
	public SpeakerStates speakerStates() {
		return speakerStates;
	}

	/**
	 * The acoustic model the server sent.
	 *
	 * @return the settings
	 */
	public AcousticSettingsClient settings() {
		return settings;
	}

	/** Client thread: frees what this connection still holds (streams, sounds) as it ends. Safe to call twice. */
	public void close() {
		if (closed) {
			return;
		}
		closed = true;
		localPlayback.stopAll();
		receivedStreams.endAll();
		machineLoops.stopAll();
		glides.clear();
	}
}
