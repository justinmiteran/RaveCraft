package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.block.SpeakerBlock;
import com.ravecraft.mod.core.cable.signal.ProcessorBand;
import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerAxis;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.SpeakerSettings;
import com.ravecraft.mod.network.payload.SpeakerHostPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where a speaker's host points and how loud it is set, read from its host notice and the client's level. */
final class HostPointing {
	private HostPointing() {
	}

	/** The host's volume, from 0 to 1. */
	static double volumeOf(SpeakerHostPayload host) {
		return host.volume() / (double) SpeakerSettings.MAX_VOLUME;
	}

	/**
	 * Places a speaker's own output at {@code at}, pointing where {@code host} points; mutes it when the host is not
	 * here or its block is no longer a speaker.
	 *
	 * @param output the speaker's output
	 * @param at where the host is, or null when it is not here
	 * @param host the host notice
	 * @param level the client's level
	 * @param kind the speaker's kind
	 * @param profile the device profile of that kind
	 */
	static void placeAlone(RenderOutput output, @Nullable Vec3 at, SpeakerHostPayload host, ClientLevel level,
			SpeakerKind kind, DeviceProfile profile) {
		SpeakerAxis pointing = at == null ? null : axisOf(host, level);
		if (at == null || pointing == null) {
			output.mute();
			return;
		}
		output.place(at, kind, pointing, volumeOf(host), host.powered());
		output.tone(profile, ProcessorBand.NONE);
	}

	/**
	 * The way {@code host} points: a block along its facing, a carrier along its look or behind its body, the
	 * ground every way. Null when its block is no longer a speaker.
	 */
	private static @Nullable SpeakerAxis axisOf(SpeakerHostPayload host, ClientLevel level) {
		if (host.block().isPresent()) {
			BlockState state = level.getBlockState(host.block().get());
			if (!(state.getBlock() instanceof SpeakerBlock)) {
				return null;
			}
			Direction facing = state.getValue(SpeakerBlock.FACING);
			return SpeakerAxis.block(facing.getStepX(), facing.getStepZ());
		}
		Entity entity = level.getEntity(host.entityId());
		if (host.place().isPresent() && entity instanceof LivingEntity carrier) {
			return SpeakerAxis.carried(host.place().get(), carrier.getYRot(), carrier.yBodyRot);
		}
		return SpeakerAxis.GROUND;
	}
}
