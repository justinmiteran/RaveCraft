package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.ClipHit;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.LooseAim;
import com.ravecraft.mod.core.cable.shape.CableCurve;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The free ends of the loose cables: which one a click lands near, and which clip ends a cable. Stateless. */
final class LooseEnds {
	private LooseEnds() {
	}

	/**
	 * The free end of the loose cable a click lands near, on any block, when it aims no clip exactly. See
	 * {@link LooseAim}. Only the loose ends in loaded chunks count, and their tails never load a chunk either.
	 */
	static Optional<ClipHit> looseEndNear(ServerPlayer player, CableNetwork network, Vec3 hit) {
		ServerLevel level = player.level();
		CableCurve.Ground world = CableGround.of(level);
		CableCurve.Ground ground = (x, y, z) -> CableChanges.loaded(level, BlockPos.containing(x, y, z))
				? world.top(x, y, z) : Double.NaN;
		return LooseAim.nearest(network.graph(), ground, new Vec(hit.x, hit.y, hit.z),
				cable -> CableChanges.loaded(level, CableDevice.blockPos(cable.end().host())))
				.map(cable -> new ClipHit(cable.socket(), cable.clips().size() - 1, true));
	}

	/** The colour of the cable a clip belongs to. */
	static Optional<Integer> colorOf(CableGraph graph, ClipHit hit) {
		return hit.loose() ? graph.loose().at(hit.owner()).map(LooseCable::color)
				: graph.at(hit.owner()).map(segment -> segment.color());
	}

	/** Whether a clip is the free end of a loose cable. */
	static boolean isEnd(CableGraph graph, ClipHit hit) {
		return hit.loose() && graph.loose().at(hit.owner()).filter(cable -> cable.clips().size() - 1 == hit.index())
				.isPresent();
	}
}
