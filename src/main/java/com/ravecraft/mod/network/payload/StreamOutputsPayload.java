package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.world.audio.StreamOutputsNotice.Output;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import io.netty.buffer.ByteBuf;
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

	/** An output on the wire. */
	public static final StreamCodec<ByteBuf, Output> OUTPUT_CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Output::pos,
			SpeakerHostPayload.KIND_CODEC, Output::kind,
			ByteBufCodecs.idMapper(i -> OutputChannel.values()[i], OutputChannel::ordinal), Output::channel,
			ByteBufCodecs.FLOAT.map(Float::doubleValue, Double::floatValue), Output::gainDb,
				ByteBufCodecs.FLOAT.map(Float::doubleValue, Double::floatValue), Output::drive,
			Output::new);

	public static final Type<StreamOutputsPayload> TYPE = new Type<>(RaveCraft.id("stream_outputs"));
	public static final StreamCodec<ByteBuf, StreamOutputsPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, StreamOutputsPayload::speakerId,
			ResourceKey.streamCodec(Registries.DIMENSION), StreamOutputsPayload::dimension,
			OUTPUT_CODEC.apply(ByteBufCodecs.list(MAX_OUTPUTS)), StreamOutputsPayload::outputs,
			StreamOutputsPayload::new);

	/** Keeps an immutable copy of the first {@link #MAX_OUTPUTS} outputs. */
	public StreamOutputsPayload {
		outputs = List.copyOf(outputs.subList(0, Math.min(outputs.size(), MAX_OUTPUTS)));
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
