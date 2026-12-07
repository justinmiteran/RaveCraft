package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A speaker placed as a block. */
record BlockHandle(ServerLevel level, BlockPos pos, SpeakerBlockEntity speaker) implements SpeakerHandle {
	@Override
	public UUID id() {
		return speaker.data().id();
	}

	@Override
	public Optional<SpeakerKind> kind() {
		return speaker.kind();
	}

	@Override
	public SpeakerHost host() {
		return new SpeakerHost.Block(level.dimension(), pos);
	}

	@Override
	public SpeakerData data() {
		return speaker.data();
	}

	@Override
	public void setData(SpeakerData data) {
		speaker.setData(data);
		SpeakerHosts.of(level().getServer()).stored(data.id(), data.queue());
		SpeakerWatchers.of(level().getServer()).markDirty(id());
	}

	@Override
	public Vec3 position() {
		return Vec3.atCenterOf(pos);
	}

	@Override
	public boolean canControl(ServerPlayer player) {
		return player.level() == level && player.isWithinBlockInteractionRange(pos, 1.0);
	}

	@Override
	public Collection<ServerPlayer> trackers() {
		return PlayerLookup.tracking(level, pos);
	}

	/** A media player sounds from its loaded speakers, a speaker from itself. */
	@Override
	public List<SpeakerOutput> outputs() {
		return speaker.kind().isPresent() ? SpeakerHandle.super.outputs() : AudioParts.of(level.getServer()).outputs().loaded(level, pos, id(), layout());
	}

	private ChannelLayout layout() {
		return speaker.data().settings().layout();
	}

	/** The group sizes of the loaded speakers of a media player; a speaker alone is its own group. */
	@Override
	public List<Integer> groupSizes() {
		return speaker.kind().isPresent() ? SpeakerHandle.super.groupSizes() : AudioParts.of(level.getServer()).outputs().groupSizes(level, pos, id(), layout());
	}

	/** The players tracking the chunk of the output. */
	@Override
	public Collection<ServerPlayer> trackers(SpeakerOutput output) {
		return output.block().map(block -> PlayerLookup.tracking(level, block)).orElseGet(this::trackers);
	}
}
