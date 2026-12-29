package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.LoadState;
import com.ravecraft.mod.core.cable.device.MixerTables;
import com.ravecraft.mod.core.sockets.Channel;
import com.ravecraft.mod.core.sockets.Peer;
import com.ravecraft.mod.core.sockets.PeerKind;
import com.ravecraft.mod.core.sockets.Setting;
import com.ravecraft.mod.core.sockets.SocketLine;
import com.ravecraft.mod.core.sockets.SocketReport;
import com.ravecraft.mod.core.sockets.SocketWarning;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S→C: what the sockets of the device at {@code pos} carry, for the player's sockets popup.
 *
 * @param pos the amplifier, the media player or a block of the mixer table
 * @param blocks the sockets of each block, a table's from the left seen from the front
 */
public record SocketsPayload(BlockPos pos, List<SocketReport> blocks) implements CustomPacketPayload {
	private static final StreamCodec<ByteBuf, PeerKind> KIND = ByteBufCodecs.idMapper(i -> PeerKind.values()[i], PeerKind::ordinal);
	private static final StreamCodec<ByteBuf, Channel> CHANNEL = ByteBufCodecs.idMapper(i -> Channel.values()[i], Channel::ordinal);
	private static final StreamCodec<ByteBuf, Setting> SETTING = ByteBufCodecs.idMapper(i -> Setting.values()[i], Setting::ordinal);
	private static final StreamCodec<ByteBuf, SocketWarning> WARNING =
			ByteBufCodecs.idMapper(i -> SocketWarning.values()[i], SocketWarning::ordinal);
	private static final StreamCodec<ByteBuf, LoadState> STATE =
			ByteBufCodecs.idMapper(i -> LoadState.values()[i], LoadState::ordinal);
	private static final StreamCodec<ByteBuf, ChannelLoad> LOAD = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, ChannelLoad::demandWatts,
			ByteBufCodecs.DOUBLE, ChannelLoad::availableWatts,
			STATE, ChannelLoad::state,
			ChannelLoad::new);
	private static final StreamCodec<ByteBuf, Peer.Linked> LINKED = StreamCodec.composite(
			KIND, Peer.Linked::kind,
			ByteBufCodecs.VAR_INT, Peer.Linked::count,
			ByteBufCodecs.INT, Peer.Linked::color,
			ByteBufCodecs.BOOL, Peer.Linked::mixed,
			Peer.Linked::new);
	private static final StreamCodec<ByteBuf, Peer> PEER = ByteBufCodecs.optional(LINKED).map(
			linked -> linked.<Peer>map(found -> found).orElseGet(Peer.Free::new),
			peer -> peer instanceof Peer.Linked linked ? Optional.of(linked) : Optional.empty());
	private static final StreamCodec<ByteBuf, SocketLine> LINE = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SocketLine::socket,
			ByteBufCodecs.BOOL, SocketLine::lit,
			PEER, SocketLine::peer,
			CHANNEL, SocketLine::channel,
			WARNING.apply(ByteBufCodecs.list(SocketLine.MAX_WARNINGS)), SocketLine::warnings,
			LOAD, SocketLine::load,
			SocketLine::new);
	private static final StreamCodec<ByteBuf, SocketReport> REPORT = StreamCodec.composite(
			SETTING.apply(ByteBufCodecs.list(SocketReport.MAX_SETTINGS)), SocketReport::settings,
			LINE.apply(ByteBufCodecs.list(SocketReport.MAX_LINES)), SocketReport::lines,
			SocketReport::new);

	public static final Type<SocketsPayload> TYPE = new Type<>(RaveCraft.id("sockets"));
	public static final StreamCodec<ByteBuf, SocketsPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, SocketsPayload::pos,
			REPORT.apply(ByteBufCodecs.list(MixerTables.MAX_BLOCKS)), SocketsPayload::blocks,
			SocketsPayload::new);

	@Override
	public Type<SocketsPayload> type() {
		return TYPE;
	}
}
