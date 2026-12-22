package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.network.payload.CablePendingPayload;
import com.ravecraft.mod.world.cable.CableView;
import com.ravecraft.mod.world.cable.LocalCableClips;
import com.ravecraft.mod.world.cable.LocalCables;
import com.ravecraft.mod.world.cable.PendingStart;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * The cables this client knows: those hanging from the hands of the players it sees, and the clips of the laid ones.
 * Lives as long as the connection. Client thread only.
 */
public final class ClientPendingCables implements LocalCables {
	private final Map<Integer, PendingStart> starts = new HashMap<>();
	private final LocalCableClips clips = new LocalCableClips();

	/**
	 * Takes what the server said of the cable a player holds.
	 *
	 * @param payload the notice
	 */
	public void put(CablePendingPayload payload) {
		payload.start().ifPresentOrElse(start -> starts.put(payload.playerEntityId(), start),
				() -> starts.remove(payload.playerEntityId()));
	}

	/**
	 * Forgets the cable of a player no longer seen.
	 *
	 * @param entityId the network id of the player
	 */
	public void forget(int entityId) {
		starts.remove(entityId);
	}

	/**
	 * Whether a player started a cable of a colour.
	 *
	 * @param player the player
	 * @param color the colour, or {@link com.ravecraft.mod.core.cable.clip.Segment#NO_COLOR}
	 * @return true when the server told this client of such a cable
	 */
	@Override
	public boolean started(Player player, int color) {
		PendingStart start = starts.get(player.getId());
		return start != null && start.color() == color;
	}

	/**
	 * The cables started, by the network id of the player who holds each.
	 *
	 * @return where each starts
	 */
	public Map<Integer, PendingStart> all() {
		return Map.copyOf(starts);
	}

	@Override
	public void received(DevicePos device, List<CableView> views) {
		clips.received(device, views);
	}

	@Override
	public boolean near(BlockPos host, Direction face, Vec3 hit) {
		return clips.near(host, face, hit);
	}

	@Override
	public boolean nearLooseEnd(BlockGetter level, Vec3 hit) {
		return clips.nearLooseEnd(level, hit);
	}

	@Override
	public boolean covers(BlockPos cell) {
		return clips.covers(cell);
	}
}
