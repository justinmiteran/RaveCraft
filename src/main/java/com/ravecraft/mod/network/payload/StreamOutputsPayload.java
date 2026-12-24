package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerTables;
import com.ravecraft.mod.core.cable.signal.Hop;
import com.ravecraft.mod.core.cable.signal.HopOut;
import com.ravecraft.mod.core.cable.signal.MixPaths;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.cable.signal.RoutedPath;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.world.audio.StreamOutputsNotice.Output;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * S→C, with {@link SpeakerHostPayload}, to the players who hear a playing media player: the speakers linked to it that
 * are loaded, output 0 first, nearest first. Sent when the session starts, on each change of its cables, speakers or
 * power, and to each new listener before its first chunk. At most {@link #MAX_OUTPUTS}: the rest are dropped.
 */
public record StreamOutputsPayload(UUID speakerId, ResourceKey<Level> dimension, List<Output> outputs)
		implements CustomPacketPayload {
	/** Outputs sent at most. */
	public static final int MAX_OUTPUTS = 256;
	/** Paths through mixer tables sent at most, all outputs together: the first outputs keep theirs. */
	public static final int MAX_PATHS = 512;
	/** Hops of one path sent at most, as many as {@link MixPaths} walks. */
	public static final int MAX_HOPS = MixPaths.MAX_HOPS;
	/** Paths of one output sent at most, as many as {@link MixPaths} keeps. */
	private static final int MAX_OUTPUT_PATHS = MixPaths.MAX_PER_SPEAKER;

	private static final StreamCodec<ByteBuf, OutputChannel> CHANNEL_CODEC =
			ByteBufCodecs.idMapper(i -> OutputChannel.values()[i], OutputChannel::ordinal);
	private static final StreamCodec<ByteBuf, DevicePos> POS_CODEC =
			BlockPos.STREAM_CODEC.map(pos -> new DevicePos(pos.getX(), pos.getY(), pos.getZ()),
					pos -> new BlockPos(pos.x(), pos.y(), pos.z()));
	private static final StreamCodec<ByteBuf, ProcessorBand> BAND_CODEC = StreamCodec.composite(
			POS_CODEC, ProcessorBand::processor,
			ByteBufCodecs.VAR_INT, ProcessorBand::output,
			ByteBufCodecs.VAR_INT, ProcessorBand::lowCutHz,
			ByteBufCodecs.VAR_INT, ProcessorBand::highCutHz,
			ByteBufCodecs.VAR_INT, ProcessorBand::limitDb,
			ByteBufCodecs.BOOL, ProcessorBand::limiting,
			ByteBufCodecs.BOOL, ProcessorBand::mono,
			ByteBufCodecs.DOUBLE, ProcessorBand::gainDb,
			ProcessorBand::new);
	private static final StreamCodec<ByteBuf, Hop> HOP_CODEC = StreamCodec.composite(
			POS_CODEC, Hop::voieBlock,
			ByteBufCodecs.VAR_INT, Hop::voie,
			ByteBufCodecs.VAR_INT, Hop::side,
			ByteBufCodecs.BOOL, Hop::monoCopy,
			ByteBufCodecs.idMapper(i -> HopOut.values()[i], HopOut::ordinal), Hop::out,
			POS_CODEC, Hop::outBlock,
			ByteBufCodecs.VAR_INT, Hop::outSlot,
			ByteBufCodecs.VAR_INT, Hop::send,
			POS_CODEC.apply(ByteBufCodecs.list(MixerTables.MAX_BLOCKS)), Hop::table,
			Hop::new);
	private static final StreamCodec<ByteBuf, RoutedPath> PATH_CODEC = StreamCodec.composite(
			CHANNEL_CODEC, RoutedPath::start,
			HOP_CODEC.apply(ByteBufCodecs.list(MAX_HOPS)), RoutedPath::hops,
			RoutedPath::new);

	/** An output on the wire. */
	public static final StreamCodec<ByteBuf, Output> OUTPUT_CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Output::pos,
			SpeakerHostPayload.KIND_CODEC, Output::kind,
			CHANNEL_CODEC, Output::channel,
			ByteBufCodecs.FLOAT.map(Float::doubleValue, Double::floatValue), Output::gainDb,
			ByteBufCodecs.FLOAT.map(Float::doubleValue, Double::floatValue), Output::drive,
			PATH_CODEC.apply(ByteBufCodecs.list(MAX_OUTPUT_PATHS)), Output::paths,
			BAND_CODEC, Output::band,
			ByteBufCodecs.idMapper(i -> Facing4.values()[i], Facing4::ordinal), Output::facing,
			Output::new);

	public static final Type<StreamOutputsPayload> TYPE = new Type<>(RaveCraft.id("stream_outputs"));
	public static final StreamCodec<ByteBuf, StreamOutputsPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, StreamOutputsPayload::speakerId,
			ResourceKey.streamCodec(Registries.DIMENSION), StreamOutputsPayload::dimension,
			OUTPUT_CODEC.apply(ByteBufCodecs.list(MAX_OUTPUTS)), StreamOutputsPayload::outputs,
			StreamOutputsPayload::new);

	/** Keeps an immutable copy of the first {@link #MAX_OUTPUTS} outputs, within {@link #MAX_PATHS} paths in all. */
	public StreamOutputsPayload {
		outputs = capPaths(outputs.subList(0, Math.min(outputs.size(), MAX_OUTPUTS)));
	}

	/** The outputs, their paths cut so that they hold at most {@link #MAX_PATHS} and each at most its codec's cap. */
	private static List<Output> capPaths(List<Output> outputs) {
		List<Output> capped = new ArrayList<>(outputs.size());
		int left = MAX_PATHS;
		for (Output output : outputs) {
			int kept = Math.min(Math.min(output.paths().size(), MAX_OUTPUT_PATHS), left);
			left -= kept;
			capped.add(kept == output.paths().size() ? output : new Output(output.pos(), output.kind(), output.channel(),
					output.gainDb(), output.drive(), output.paths().subList(0, kept), output.band(), output.facing()));
		}
		return List.copyOf(capped);
	}

	/**
	 * The packet of {@code notice}.
	 *
	 * @param notice the speakers of a media player
	 * @return the packet
	 */
	public static StreamOutputsPayload of(StreamOutputsNotice notice) {
		return new StreamOutputsPayload(notice.speakerId(), notice.dimension(), notice.outputs());
	}

	@Override
	public Type<StreamOutputsPayload> type() {
		return TYPE;
	}
}
