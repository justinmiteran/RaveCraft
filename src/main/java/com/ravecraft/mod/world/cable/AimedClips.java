package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.CableUnclips;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.ClipHit;
import com.ravecraft.mod.core.cable.ClipLoss;
import com.ravecraft.mod.core.cable.Cut;
import com.ravecraft.mod.core.cable.Segment;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * The clips players aim at on the cables of one {@link CableNetwork}: finding the one aimed, taking the cable there to
 * lay it on, or taking clips off with an empty hand. Each change saves the graph and updates what it touched.
 */
public final class AimedClips {
	private final CableNetwork network;

	AimedClips(CableNetwork network) {
		this.network = network;
	}

	/**
	 * The clip a player aims at, on a cable between two sockets or a loose one.
	 *
	 * @param host the block aimed at
	 * @param face the face aimed at
	 * @param hit the aimed point
	 * @return the nearest clip of that face within {@link ClipHit#REACH}, if any
	 */
	public Optional<ClipHit> at(BlockPos host, Direction face, Vec3 hit) {
		return network.graph().clips().at(CableDevice.pos(host), ClipFace.valueOf(face.name()), new Vec(hit.x, hit.y, hit.z),
				ClipHit.REACH);
	}

	/**
	 * Takes a cable at a clip. See {@link CableGraph#pick}.
	 *
	 * @param hit the clip, from {@link #at}
	 * @return what goes to the hand, what stays and the refund; nothing when that cable is no longer there
	 */
	public Optional<Cut> pick(ClipHit hit) {
		Optional<Segment> laid = hit.loose() ? Optional.empty() : network.graph().at(hit.owner());
		Cut cut;
		try {
			cut = network.graph().clips().pick(hit);
		} catch (IllegalArgumentException gone) {
			return Optional.empty();
		}
		network.touched(hit.owner().pos());
		laid.ifPresent(network::touchedEnds);
		network.touched(cut.hand().start().pos());
		cut.left().ifPresent(cable -> network.touched(cable.socket().pos()));
		return Optional.of(cut);
	}

	/**
	 * Takes clips off a cable with an empty hand. See {@link CableUnclips}.
	 *
	 * @param hit the clip, from {@link #at}
	 * @param whole whether the whole cable comes off, or only that clip
	 * @return what became of the cable, with the items to give back; nothing when it is no longer there
	 */
	public Optional<ClipLoss> unclip(ClipHit hit, boolean whole) {
		CableGraph graph = network.graph();
		Optional<ClipLoss> loss = whole ? CableUnclips.whole(graph, hit) : CableUnclips.one(graph, hit, network.limits());
		loss.ifPresent(lost -> lost.ends().forEach(network::touched));
		return loss;
	}
}
