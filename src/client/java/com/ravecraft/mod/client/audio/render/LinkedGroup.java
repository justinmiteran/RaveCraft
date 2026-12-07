package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Oriented;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerAxis;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.audio.stream.GroupMatcher.Numbered;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.SpeakerPlace;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.network.payload.StreamOutputsPayload;
import com.ravecraft.mod.world.audio.StreamOutputsNotice;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A numbered group, with what its output is placed from: its centre and blocks, computed once per notice, and
 * its shape, built again only when a member turns. Client thread only.
 */
final class LinkedGroup {
	/** From a block's corner to its centre. */
	private static final double HALF = 0.5;

	private final Numbered numbered;
	private final Vec3 centre;
	private final List<Vec> blocks;
	/** The facing of each member the shape was built from (null: not read yet). */
	private final @Nullable Direction[] facings;
	private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
	/** Whether a facing changed since the shape was built. */
	private boolean turned = true;
	private @Nullable GroupShape shape;

	/**
	 * The speakers told in {@code now}, grouped.
	 *
	 * @param now the outputs notice
	 * @return its groups, in order
	 */
	static List<Group> groupsOf(StreamOutputsPayload now) {
		List<SpeakerPlace> places = new ArrayList<>();
		for (StreamOutputsNotice.Output output : now.outputs()) {
			BlockPos pos = output.pos();
			places.add(new SpeakerPlace(new DevicePos(pos.getX(), pos.getY(), pos.getZ()), output.kind(), output.channel()));
		}
		return SpeakerGroups.of(places);
	}

	/**
	 * The channel this group plays: that of its first speaker in {@code now}.
	 *
	 * @param now the outputs notice
	 * @return the channel, both mixed when the notice does not list the speaker
	 */
	OutputChannel channelIn(StreamOutputsPayload now) {
		DevicePos first = numbered.group().members().get(0).pos();
		for (StreamOutputsNotice.Output output : now.outputs()) {
			BlockPos pos = output.pos();
			if (pos.getX() == first.x() && pos.getY() == first.y() && pos.getZ() == first.z()) {
				return output.channel();
			}
		}
		return OutputChannel.BOTH;
	}

	LinkedGroup(Numbered numbered) {
		this.numbered = numbered;
		Vec middle = numbered.group().centre();
		this.centre = new Vec3(middle.x(), middle.y(), middle.z());
		List<Vec> centres = new ArrayList<>();
		for (SpeakerPlace member : numbered.group().members()) {
			DevicePos pos = member.pos();
			centres.add(new Vec(pos.x() + HALF, pos.y() + HALF, pos.z() + HALF));
		}
		this.blocks = List.copyOf(centres);
		this.facings = new Direction[centres.size()];
	}

	Numbered numbered() {
		return numbered;
	}

	Vec3 centre() {
		return centre;
	}

	List<Vec> blocks() {
		return blocks;
	}

	/** The shape of the group as last read, or null for a speaker alone. */
	@Nullable GroupShape shape() {
		return shape;
	}

	/** Where the anchor faces, as last read. */
	SpeakerAxis anchorAxis() {
		Direction anchor = Objects.requireNonNull(facings[0]);
		return SpeakerAxis.block(anchor.getStepX(), anchor.getStepZ());
	}

	/**
	 * Reads where each member faces in {@code level}, building the shape again when one turned.
	 *
	 * @return whether every member is that speaker's model
	 */
	boolean read(ClientLevel level) {
		List<SpeakerPlace> members = numbered.group().members();
		for (int i = 0; i < members.size(); i++) {
			Direction facing = facingOf(level, members.get(i));
			if (facing == null) {
				return false;
			}
			turned |= facing != facings[i];
			facings[i] = facing;
		}
		if (turned) {
			turned = false;
			shape = members.size() == 1 ? null : GroupShape.of(numbered.group().kind(), oriented(members));
		}
		return true;
	}

	/** The members with their facings, the anchor first. */
	private List<Oriented> oriented(List<SpeakerPlace> members) {
		List<Oriented> oriented = new ArrayList<>(members.size());
		for (int i = 0; i < members.size(); i++) {
			Direction facing = Objects.requireNonNull(facings[i]);
			oriented.add(new Oriented(members.get(i).pos(), facing.getStepX(), facing.getStepZ()));
		}
		return oriented;
	}

	/** Where the linked speaker at {@code place} faces, or null when {@code level} has not that model there. */
	private @Nullable Direction facingOf(ClientLevel level, SpeakerPlace place) {
		DevicePos pos = place.pos();
		BlockState state = level.getBlockState(cursor.set(pos.x(), pos.y(), pos.z()));
		if (!(state.getBlock() instanceof LinkedSpeakerBlock speaker) || speaker.kind() != place.kind()) {
			return null;
		}
		return state.getValue(LinkedSpeakerBlock.FACING);
	}
}
