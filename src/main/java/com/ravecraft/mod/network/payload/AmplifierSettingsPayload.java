package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.world.cable.CableCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C→S: the player set the amplifier at {@code pos} to {@code settings} on its screen. */
public record AmplifierSettingsPayload(BlockPos pos, AmpSettings settings) implements CustomPacketPayload {
	public static final Type<AmplifierSettingsPayload> TYPE = new Type<>(RaveCraft.id("amplifier_settings"));
	public static final StreamCodec<ByteBuf, AmplifierSettingsPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, AmplifierSettingsPayload::pos,
			CableCodecs.AMP_SETTINGS_STREAM, AmplifierSettingsPayload::settings,
			AmplifierSettingsPayload::new);

	@Override
	public Type<AmplifierSettingsPayload> type() {
		return TYPE;
	}
}
