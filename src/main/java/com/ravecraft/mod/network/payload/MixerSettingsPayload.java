package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.world.cable.MixerCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C→S: the player set the mixer block at {@code pos} to {@code settings} on its screen. */
public record MixerSettingsPayload(BlockPos pos, MixerSettings settings) implements CustomPacketPayload {
	public static final Type<MixerSettingsPayload> TYPE = new Type<>(RaveCraft.id("mixer_settings"));
	public static final StreamCodec<ByteBuf, MixerSettingsPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, MixerSettingsPayload::pos,
			MixerCodecs.SETTINGS_STREAM, MixerSettingsPayload::settings,
			MixerSettingsPayload::new);

	@Override
	public Type<MixerSettingsPayload> type() {
		return TYPE;
	}
}
