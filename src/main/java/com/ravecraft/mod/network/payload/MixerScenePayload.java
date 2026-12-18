package com.ravecraft.mod.network.payload;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.mixer.Scene;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C→S: the player did something with a scene of the mixer table that has a block at {@code pos}; {@code name} is empty but
 * to rename.
 */
public record MixerScenePayload(BlockPos pos, Action action, int memory, String name) implements CustomPacketPayload {
	public static final Type<MixerScenePayload> TYPE = new Type<>(RaveCraft.id("mixer_scene"));
	public static final StreamCodec<ByteBuf, MixerScenePayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, MixerScenePayload::pos,
			ByteBufCodecs.VAR_INT.map(Action::byIndex, Action::ordinal), MixerScenePayload::action,
			ByteBufCodecs.VAR_INT, MixerScenePayload::memory,
			ByteBufCodecs.stringUtf8(Scene.MAX_NAME), MixerScenePayload::name,
			MixerScenePayload::new);

	/** What to do with the scene. */
	public enum Action {
		/** Give it another name. The first, as an unknown action reads as it: it loses the least. */
		RENAME,
		/** Save the table in it. */
		SAVE,
		/** Give its settings to the table. */
		RECALL;

		private static Action byIndex(int index) {
			return index >= 0 && index < values().length ? values()[index] : RENAME;
		}
	}

	@Override
	public Type<MixerScenePayload> type() {
		return TYPE;
	}
}
