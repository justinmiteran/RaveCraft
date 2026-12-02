package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.cable.ChainPlace;
import com.ravecraft.mod.core.cable.NetworkSnapshot;
import com.ravecraft.mod.core.cable.Segment;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S→C, to a player holding the network tester: the cable system they selected, or nothing to clear the view.
 *
 * @param view the system to show, or nothing
 */
public record NetworkViewPayload(Optional<View> view) implements CustomPacketPayload {
	private static final StreamCodec<ByteBuf, ChainPlace> PLACE = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ChainPlace::output,
			ByteBufCodecs.VAR_INT, ChainPlace::step,
			ChainPlace::new);
	private static final StreamCodec<ByteBuf, Entry> ENTRY = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Entry::pos,
			ByteBufCodecs.STRING_UTF8, Entry::nameKey,
			ByteBufCodecs.VAR_INT, Entry::rank,
			ByteBufCodecs.BOOL, Entry::player,
			PLACE, Entry::place,
			Entry::new);
	private static final StreamCodec<ByteBuf, NetworkSnapshot.Wire> WIRE = StreamCodec.composite(
			CablePendingPayload.VEC, NetworkSnapshot.Wire::from,
			CablePendingPayload.CLIP.apply(ByteBufCodecs.list(Segment.MAX_CLIPS)), NetworkSnapshot.Wire::clips,
			ByteBufCodecs.optional(CablePendingPayload.VEC), NetworkSnapshot.Wire::to,
			ByteBufCodecs.INT, NetworkSnapshot.Wire::color,
			PLACE, NetworkSnapshot.Wire::place,
			NetworkSnapshot.Wire::new);
	private static final StreamCodec<ByteBuf, NetworkSnapshot.Summary> SUMMARY = StreamCodec.composite(
			ByteBufCodecs.BOOL, NetworkSnapshot.Summary::player,
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::speakers,
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::loose,
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::length,
			ByteBufCodecs.BOOL, NetworkSnapshot.Summary::partial,
			NetworkSnapshot.Summary::new);
	private static final StreamCodec<ByteBuf, View> VIEW = StreamCodec.composite(
			ENTRY.apply(ByteBufCodecs.list(NetworkSnapshot.MAX_DEVICES)), View::devices,
			WIRE.apply(ByteBufCodecs.list(NetworkSnapshot.MAX_WIRES)), View::wires,
			SUMMARY, View::summary,
			View::new);

	public static final Type<NetworkViewPayload> TYPE = new Type<>(RaveCraft.id("network_view"));
	public static final StreamCodec<ByteBuf, NetworkViewPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.optional(VIEW), NetworkViewPayload::view,
			NetworkViewPayload::new);
	/** Tells the client to forget the system it shows. */
	public static final NetworkViewPayload CLEAR = new NetworkViewPayload(Optional.empty());

	/**
	 * A cable system to show.
	 *
	 * @param devices its devices, at most {@link NetworkSnapshot#MAX_DEVICES}
	 * @param wires its cables, at most {@link NetworkSnapshot#MAX_WIRES}
	 * @param summary the counts of the whole system
	 */
	public record View(List<Entry> devices, List<NetworkSnapshot.Wire> wires, NetworkSnapshot.Summary summary) {
		/** Copies the lists. */
		public View {
			devices = List.copyOf(devices);
			wires = List.copyOf(wires);
		}
	}

	/**
	 * A device of the system.
	 *
	 * @param pos its block
	 * @param nameKey the translation key of its name
	 * @param rank its rank behind the media player, or {@link NetworkSnapshot#NO_RANK}
	 * @param player whether it is the media player
	 * @param place its output and step behind the media player, {@link ChainPlace#NONE} otherwise
	 */
	public record Entry(BlockPos pos, String nameKey, int rank, boolean player, ChainPlace place) {
		/** Keeps an immutable copy of the position. */
		public Entry {
			pos = pos.immutable();
		}
	}

	@Override
	public Type<NetworkViewPayload> type() {
		return TYPE;
	}
}
