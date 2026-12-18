package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.CableCuts;
import com.ravecraft.mod.core.cable.clip.ClipFace;
import com.ravecraft.mod.core.cable.clip.ClipHit;
import com.ravecraft.mod.core.cable.clip.ClipLoss;
import com.ravecraft.mod.core.cable.clip.Cut;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The clips of a {@link CableGraph}: which blocks hold some, which one a player aims at, taking a cable at a clip and
 * what becomes of the cables when a block loses faces. A live view over its graph.
 */
public final class CableClips {
	private final CableGraph graph;
	private final CableStore store;

	/**
	 * A view over the clips of {@code graph}.
	 *
	 * @param graph the graph the edits go through
	 * @param store its cables
	 */
	CableClips(CableGraph graph, CableStore store) {
		this.graph = graph;
		this.store = store;
	}

	/**
	 * The blocks that hold at least one clip.
	 *
	 * @return a live view, kept up to date as cables are laid and unplugged
	 */
	public Set<DevicePos> hosts() {
		return store.clipHosts();
	}

	/**
	 * Removes the clips a block lost, and judges again each cable that held some there. A cable whose spans still fit
	 * stays, tightened. Any other breaks into loose cables hanging from the clips that remain; a side with no clip
	 * left unplugs. See {@link CableCuts}.
	 *
	 * @param host the block that lost faces
	 * @param lost whether a face of that block can no longer hold a clip
	 * @param limits the server's limits
	 * @return what became of each cable that lost clips, with the items that fall at the block
	 */
	public List<ClipLoss> loseAt(DevicePos host, Predicate<ClipFace> lost, CableLimits limits) {
		return store.clipHosts().contains(host) ? ClipEdits.lose(graph, host, lost, limits) : new ArrayList<>();
	}

	/**
	 * The clip a player aims at.
	 *
	 * @param host the block aimed at
	 * @param face the face aimed at
	 * @param hit the aimed point, in the world
	 * @param reach the farthest a clip may be from the point, in blocks
	 * @return the nearest clip of that block and face within reach, on a cable between two sockets or a loose one
	 */
	public Optional<ClipHit> at(DevicePos host, ClipFace face, Vec hit, double reach) {
		return ClipHit.nearest(store.segments(), store.allLoose(), host, face, hit, reach);
	}

	/**
	 * Takes a cable at a clip. On a cable between two sockets, the side with the fewer clips goes to the hand and the
	 * other stays loose; on a loose cable, the clip and those after it are given back. What goes to the hand leaves
	 * the graph. The clip is pickable only if its cable is still there.
	 *
	 * @param hit the clip, from {@link #at}
	 * @return the hand, the loose cable left behind and the items given back
	 * @throws IllegalArgumentException when no such cable holds that clip
	 */
	public Cut pick(ClipHit hit) {
		return LayEdits.pick(graph, hit);
	}
}
