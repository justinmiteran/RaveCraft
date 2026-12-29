package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.component.ProcessorCodecs;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C→S: the player set one output of the system processor at {@code pos} on its screen. */
public record ProcessorSettingsPayload(BlockPos pos, int output, ProcessorOutput value) implements CustomPacketPayload {
	public static final Type<ProcessorSettingsPayload> TYPE = new Type<>(RaveCraft.id("processor_settings"));
	public static final StreamCodec<ByteBuf, ProcessorSettingsPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, ProcessorSettingsPayload::pos,
			ByteBufCodecs.VAR_INT, ProcessorSettingsPayload::output,
			ProcessorCodecs.OUTPUT_STREAM, ProcessorSettingsPayload::value,
			ProcessorSettingsPayload::new);

	@Override
	public Type<ProcessorSettingsPayload> type() {
		return TYPE;
	}
}
