package com.ravecraft.mod.client.audio.stream;

import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.client.options.RaveCraftOptions;
import com.ravecraft.mod.network.payload.AcousticSettingsPayload;
import com.ravecraft.mod.network.payload.NowPlayingPayload;
import com.ravecraft.mod.network.payload.RelayedChunkPayload;
import com.ravecraft.mod.network.payload.SessionEndPayload;
import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import com.ravecraft.mod.network.payload.SpeakerStatePayload;
import com.ravecraft.mod.network.payload.StreamOrderPayload;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import com.ravecraft.mod.network.payload.TrackRemovedPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** Client receivers of the audio relay, each handing its payload to the state of the connection it came by. */
public final class ClientRelay {
	private ClientRelay() {
	}

	/** Registers the receivers of the relayed audio, of the session ends, of what plays and where it plays from. */
	public static void init() {
		SessionParts.receive(RelayedChunkPayload.TYPE, (s, payload) ->
				s.receivedStreams().offer(payload.sessionId(), payload.speakerId(), payload.seq(), payload.channels(), payload.frames()));
		SessionParts.receive(SessionEndPayload.TYPE, (s, payload) -> {
			s.receivedStreams().end(payload.sessionId(), payload.drain());
			s.toasts().onSessionEnd(payload.sessionId());
		});
		SessionParts.receive(NowPlayingPayload.TYPE, (s, payload) -> s.toasts().onNotice(payload));
		SessionParts.receive(StreamOrderPayload.TYPE, (s, payload) -> s.localPlayback().onOrder(payload));
		SessionParts.receive(SpeakerStatePayload.TYPE, (s, payload) -> s.speakerStates().put(payload));
		SessionParts.receive(SpeakerHostPayload.TYPE, (s, payload) -> s.hosts().put(payload));
		SessionParts.receive(StreamOutputsPayload.TYPE, (s, payload) -> s.streamOutputs().put(payload));
		SessionParts.receive(AcousticSettingsPayload.TYPE, (s, payload) -> s.settings().set(payload.settings()));
		SessionParts.receive(TrackRemovedPayload.TYPE, (s, payload) -> {
			if (RaveCraftOptions.notifications().get().errors()) {
				SystemToast.add(Minecraft.getInstance().gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
						Component.translatable("toast.ravecraft.track_removed.title"),
						Component.translatable("toast.ravecraft.track_removed.message", payload.title()));
			}
		});
	}
}
