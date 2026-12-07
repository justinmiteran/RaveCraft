package com.ravecraft.mod.network;

import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.network.payload.NetworkViewPayload;
import com.ravecraft.mod.network.payload.NowPlayingPayload;
import com.ravecraft.mod.network.payload.SessionEndPayload;
import com.ravecraft.mod.network.payload.SpeakerClosedPayload;
import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import com.ravecraft.mod.network.payload.SpeakerStatePayload;
import com.ravecraft.mod.network.payload.StreamOrderPayload;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import com.ravecraft.mod.network.payload.TrackRemovedPayload;
import com.ravecraft.mod.world.audio.AudioNotices;
import com.ravecraft.mod.world.audio.NowPlayingNotice;
import com.ravecraft.mod.world.audio.SpeakerHostNotice;
import com.ravecraft.mod.world.audio.SpeakerState;
import com.ravecraft.mod.world.audio.StreamOrder;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import com.ravecraft.mod.world.cable.CableNotices;
import com.ravecraft.mod.world.cable.NetworkView;
import com.ravecraft.mod.world.cable.PendingStart;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Sends the game's notices as packets, through {@link Net}. The server's mixin hands it to the game's parts, so the
 * game sends without depending on this package.
 */
public final class NetworkNotices implements AudioNotices, CableNotices {
	@Override
	public void nowPlaying(ServerPlayer to, NowPlayingNotice notice) {
		Net.send(to, NowPlayingPayload.of(notice));
	}

	@Override
	public void speakerHost(ServerPlayer to, SpeakerHostNotice notice) {
		Net.send(to, SpeakerHostPayload.of(notice));
	}

	@Override
	public void streamOutputs(ServerPlayer to, StreamOutputsNotice notice) {
		Net.send(to, StreamOutputsPayload.of(notice));
	}

	@Override
	public void streamOrder(ServerPlayer to, StreamOrder order) {
		Net.send(to, new StreamOrderPayload(order.sessionId(), order.speakerId(), order.start(), order.entryId(),
				order.positionMs(), order.layout()));
	}

	@Override
	public void trackRemoved(ServerPlayer to, String title) {
		Net.send(to, new TrackRemovedPayload(title));
	}

	@Override
	public void speakerClosed(ServerPlayer to, UUID speakerId) {
		Net.send(to, new SpeakerClosedPayload(speakerId));
	}

	@Override
	public void speakerState(ServerPlayer to, SpeakerState state) {
		Net.send(to, SpeakerStatePayload.of(state));
	}

	@Override
	public void sessionEnd(ServerPlayer to, int sessionId, boolean drain) {
		Net.send(to, new SessionEndPayload(sessionId, drain));
	}

	@Override
	public void networkView(ServerPlayer to, NetworkView view) {
		Net.send(to, new NetworkViewPayload(Optional.of(view)));
	}

	@Override
	public void clearNetworkView(ServerPlayer to) {
		Net.send(to, NetworkViewPayload.CLEAR);
	}

	@Override
	public void cablePending(ServerPlayer to, int layerId, @Nullable PendingStart start) {
		Net.send(to, new CablePendingPayload(layerId, Optional.ofNullable(start)));
	}
}
