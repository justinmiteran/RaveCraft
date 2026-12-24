package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Oriented;
import com.ravecraft.mod.core.acoustics.radiation.GroupShape;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerAxis;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups.Group;
import com.ravecraft.mod.core.acoustics.radiation.SpeakerGroups;
import com.ravecraft.mod.core.audio.stream.GroupMatcher.Numbered;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.signal.SpeakerPlace;
import com.ravecraft.mod.core.speaker.ColumnCurve;
import com.ravecraft.mod.core.speaker.ColumnRules;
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
 * its shape, built again only when a member's block changes. Client thread only.
 */
final class LinkedGroup {
	/** From a block's corner to its centre. */
	private static final double HALF = 0.5;

	private final Numbered numbered;
	private final Vec3 centre;
	private final List<Vec> blocks;
	/** The block of each member the shape was built from (null: not read yet). */
	private final @Nullable BlockState[] states;
	private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
	/** Whether a block changed since the shape was built. */
	private boolean changed = true;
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
			places.add(new SpeakerPlace(new DevicePos(pos.getX(), pos.getY(), pos.getZ()), output.kind(), output.channel(),
					output.gainDb(), output.drive(), output.paths(), output.band(), Facing4.NORTH));
		}
		return SpeakerGroups.of(places);
	}

	LinkedGroup(Numbered numbered) {
		this.numbered = numbered;
		Vec middle = numbered.group().centre();
		this.centre = new Vec3(middle.x(), middle.y(), middle.z());
		List<Vec> centres = new ArrayList<>();
		for (SpeakerPlace member : numbered.group().members()) {
			DevicePos pos = member.pos();
			centres.add(new Vec(pos.x() + HALF, pos.y() + HALF + member.kind().centreLift(), pos.z() + HALF));
		}
		this.blocks = List.copyOf(centres);
		this.states = new BlockState[centres.size()];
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

	/** The shape of the group as last read, or null for a level speaker alone. */
	@Nullable GroupShape shape() {
		return shape;
	}

	/** Where the anchor faces, as last read. */
	SpeakerAxis anchorAxis() {
		Direction anchor = Objects.requireNonNull(states[0]).getValue(LinkedSpeakerBlock.FACING);
		return SpeakerAxis.block(anchor.getStepX(), anchor.getStepZ());
	}

	/**
	 * Reads the block of each member in {@code level}, building the shape again when one changed.
	 *
	 * @return whether every member is that speaker's model
	 */
	boolean read(ClientLevel level) {
		List<SpeakerPlace> members = numbered.group().members();
		for (int i = 0; i < members.size(); i++) {
			BlockState state = stateOf(level, members.get(i));
			if (state == null) {
				return false;
			}
			changed |= state != states[i];
			states[i] = state;
		}
		if (changed) {
			changed = false;
			GroupShape read = GroupShape.of(numbered.group().kind(), oriented(members));
			shape = read.plain() ? null : read;
		}
		return true;
	}

	/** The members with their facings and tilts, the anchor first. */
	private List<Oriented> oriented(List<SpeakerPlace> members) {
		List<Oriented> oriented = new ArrayList<>(members.size());
		for (int i = 0; i < members.size(); i++) {
			BlockState state = Objects.requireNonNull(states[i]);
			Direction facing = state.getValue(LinkedSpeakerBlock.FACING);
			int place = state.getValueOrElse(LineArrayBlock.PLACE, ColumnRules.GROUND);
			oriented.add(new Oriented(members.get(i).pos(), facing.getStepX(), facing.getStepZ(), ColumnCurve.aimDeg(place)));
		}
		return oriented;
	}

	/** The block of the linked speaker at {@code place}, or null when {@code level} has not that model there. */
	private @Nullable BlockState stateOf(ClientLevel level, SpeakerPlace place) {
		DevicePos pos = place.pos();
		BlockState state = level.getBlockState(cursor.set(pos.x(), pos.y(), pos.z()));
		if (!(state.getBlock() instanceof LinkedSpeakerBlock speaker) || speaker.kind() != place.kind()) {
			return null;
		}
		return state;
	}
}
