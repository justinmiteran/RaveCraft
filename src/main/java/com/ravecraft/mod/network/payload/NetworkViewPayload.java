package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.network.ChainPlace;
import com.ravecraft.mod.core.cable.network.NetworkSnapshot;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.world.cable.NetworkView;
import io.netty.buffer.ByteBuf;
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
public record NetworkViewPayload(Optional<NetworkView> view) implements CustomPacketPayload {
	private static final StreamCodec<ByteBuf, ChainPlace> PLACE = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ChainPlace::output,
			ByteBufCodecs.VAR_INT, ChainPlace::step,
			ChainPlace::new);
	private static final StreamCodec<ByteBuf, Mute> MUTE = ByteBufCodecs.idMapper(i -> Mute.values()[i], Mute::ordinal);
	private static final StreamCodec<ByteBuf, NetworkView.Entry> ENTRY = StreamCodec.composite(
			BlockPos.STREAM_CODEC, NetworkView.Entry::pos,
			ByteBufCodecs.STRING_UTF8, NetworkView.Entry::nameKey,
			ByteBufCodecs.VAR_INT, NetworkView.Entry::rank,
			ByteBufCodecs.BOOL, NetworkView.Entry::player,
			PLACE, NetworkView.Entry::place,
			ByteBufCodecs.BOOL, NetworkView.Entry::amp,
			ByteBufCodecs.BOOL, NetworkView.Entry::processor,
			ByteBufCodecs.BOOL, NetworkView.Entry::splitter,
			MUTE, NetworkView.Entry::mute,
			NetworkView.Entry::new);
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
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::amps,
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::processors,
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::splitters,
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::muted,
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::loose,
			ByteBufCodecs.VAR_INT, NetworkSnapshot.Summary::length,
			ByteBufCodecs.BOOL, NetworkSnapshot.Summary::partial,
			NetworkSnapshot.Summary::new);
	private static final StreamCodec<ByteBuf, NetworkView> VIEW = StreamCodec.composite(
			ENTRY.apply(ByteBufCodecs.list(NetworkSnapshot.MAX_DEVICES)), NetworkView::devices,
			WIRE.apply(ByteBufCodecs.list(NetworkSnapshot.MAX_WIRES)), NetworkView::wires,
			SUMMARY, NetworkView::summary,
			NetworkView::new);

	public static final Type<NetworkViewPayload> TYPE = new Type<>(RaveCraft.id("network_view"));
	public static final StreamCodec<ByteBuf, NetworkViewPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.optional(VIEW), NetworkViewPayload::view,
			NetworkViewPayload::new);
	/** Tells the client to forget the system it shows. */
	public static final NetworkViewPayload CLEAR = new NetworkViewPayload(Optional.empty());

	@Override
	public Type<NetworkViewPayload> type() {
		return TYPE;
	}
}
