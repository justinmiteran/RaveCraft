package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.speaker.SpeakerKind;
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

	/**
	 * One linked speaker.
	 *
	 * @param pos its block
	 * @param kind its kind
	 */
	public record Output(BlockPos pos, SpeakerKind kind) {
		/** An output on the wire. */
		public static final StreamCodec<ByteBuf, Output> CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, Output::pos,
				SpeakerHostPayload.KIND_CODEC, Output::kind,
				Output::new);

		/** Keeps an immutable copy of the position. */
		public Output {
			pos = pos.immutable();
		}
	}

	public static final Type<StreamOutputsPayload> TYPE = new Type<>(RaveCraft.id("stream_outputs"));
	public static final StreamCodec<ByteBuf, StreamOutputsPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, StreamOutputsPayload::speakerId,
			ResourceKey.streamCodec(Registries.DIMENSION), StreamOutputsPayload::dimension,
			Output.CODEC.apply(ByteBufCodecs.list(MAX_OUTPUTS)), StreamOutputsPayload::outputs,
			StreamOutputsPayload::new);

	/** Keeps an immutable copy of the first {@link #MAX_OUTPUTS} outputs. */
	public StreamOutputsPayload {
		outputs = List.copyOf(outputs.subList(0, Math.min(outputs.size(), MAX_OUTPUTS)));
	}

	@Override
	public Type<StreamOutputsPayload> type() {
		return TYPE;
	}
}
