package com.ravecraft.mod.network;

import com.ravecraft.mod.network.payload.AcousticSettingsPayload;
import com.ravecraft.mod.network.payload.AmplifierSettingsPayload;
import com.ravecraft.mod.network.payload.AudioChunkPayload;
import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.network.payload.LiftPayload;
import com.ravecraft.mod.network.payload.MixerScenePayload;
import com.ravecraft.mod.network.payload.MixerSettingsPayload;
import com.ravecraft.mod.network.payload.NetworkViewPayload;
import com.ravecraft.mod.network.payload.NowPlayingPayload;
import com.ravecraft.mod.network.payload.ProcessorSettingsPayload;
import com.ravecraft.mod.network.payload.QueueAddPayload;
import com.ravecraft.mod.network.payload.RelayedChunkPayload;
import com.ravecraft.mod.network.payload.SessionEndPayload;
import com.ravecraft.mod.network.payload.SocketsPayload;
import com.ravecraft.mod.network.payload.SocketsRequestPayload;
import com.ravecraft.mod.network.payload.SpeakerClosedPayload;
import com.ravecraft.mod.network.payload.SpeakerCommandPayload;
import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import com.ravecraft.mod.network.payload.SpeakerStatePayload;
import com.ravecraft.mod.network.payload.SpeakerWatchPayload;
import com.ravecraft.mod.network.payload.StreamClosePayload;
import com.ravecraft.mod.network.payload.StreamOrderPayload;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import com.ravecraft.mod.network.payload.StreamResultPayload;
import com.ravecraft.mod.network.payload.StreamStartedPayload;
import com.ravecraft.mod.network.payload.TrackSkippedPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** Registers the mod's play payloads on both sides. */
public final class ModPayloads {
	private ModPayloads() {
	}

	/** Registers every payload type with its codec. */
	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(QueueAddPayload.TYPE, QueueAddPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SpeakerCommandPayload.TYPE, SpeakerCommandPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SpeakerWatchPayload.TYPE, SpeakerWatchPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AmplifierSettingsPayload.TYPE, AmplifierSettingsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MixerSettingsPayload.TYPE, MixerSettingsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MixerScenePayload.TYPE, MixerScenePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ProcessorSettingsPayload.TYPE, ProcessorSettingsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SocketsRequestPayload.TYPE, SocketsRequestPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StreamResultPayload.TYPE, StreamResultPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StreamStartedPayload.TYPE, StreamStartedPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AudioChunkPayload.TYPE, AudioChunkPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StreamClosePayload.TYPE, StreamClosePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StreamOrderPayload.TYPE, StreamOrderPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RelayedChunkPayload.TYPE, RelayedChunkPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SessionEndPayload.TYPE, SessionEndPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SpeakerStatePayload.TYPE, SpeakerStatePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SpeakerClosedPayload.TYPE, SpeakerClosedPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TrackSkippedPayload.TYPE, TrackSkippedPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(NowPlayingPayload.TYPE, NowPlayingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SpeakerHostPayload.TYPE, SpeakerHostPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StreamOutputsPayload.TYPE, StreamOutputsPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CablePendingPayload.TYPE, CablePendingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(LiftPayload.TYPE, LiftPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(NetworkViewPayload.TYPE, NetworkViewPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SocketsPayload.TYPE, SocketsPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AcousticSettingsPayload.TYPE, AcousticSettingsPayload.CODEC);
	}
}
