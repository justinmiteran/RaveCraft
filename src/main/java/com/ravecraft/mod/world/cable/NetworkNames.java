package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.speaker.ColumnCurve;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** The names the network tester shows above the devices of a system, and the angle of a tilted speaker. */
public final class NetworkNames {
	private static final String AIM = "hud.ravecraft.network.aim";
	private static final String BLOCK = "block";
	private static final String MEDIA_PLAYER = "media_player";
	private static final String PORTABLE = "portable_speaker";
	private static final String PARTY = "party_speaker";
	private static final String SPLITTER = "line_splitter";

	private NetworkNames() {
	}

	/**
	 * The translation key of a device's name: that of its block when it is loaded, else the one of its kind. The
	 * chunk is never loaded for this.
	 *
	 * @param level the level
	 * @param pos where the device is
	 * @param device the device, as the cable graph knows it
	 * @return the translation key of its block
	 */
	public static String key(Level level, DevicePos pos, Device device) {
		BlockPos block = CableDevice.blockPos(pos);
		LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(block.getX()),
				SectionPos.blockToSectionCoord(block.getZ()));
		if (chunk != null) {
			BlockState state = chunk.getBlockState(block);
			if (CableDevice.matches(state, device)) {
				return state.getBlock().getDescriptionId();
			}
		}
		return RaveCraft.id(blockName(device)).toLanguageKey(BLOCK);
	}

	/**
	 * How far down the speaker at {@code pos} aims, as the network tester says it.
	 *
	 * @param level the level
	 * @param pos where the speaker is
	 * @return the angle in words, empty for a level speaker or any other block
	 */
	public static Optional<Component> aim(Level level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof CableDevice block
				&& block.device().orElse(null) instanceof Device.Speaker speaker) {
			int aimDeg = ColumnCurve.aimDeg(speaker.place());
			return aimDeg == 0 ? Optional.empty() : Optional.of(Component.translatable(AIM, aimDeg));
		}
		return Optional.empty();
	}

	/** The id of the block a device of that kind is. */
	private static String blockName(Device device) {
		if (device instanceof Device.Splitter) {
			return SPLITTER;
		}
		if (device.kind().isEmpty()) {
			return MEDIA_PLAYER;
		}
		SpeakerKind kind = device.kind().get();
		return switch (kind) {
			case PORTABLE -> PORTABLE;
			case PARTY -> PARTY;
			default -> kind.id();
		};
	}
}
