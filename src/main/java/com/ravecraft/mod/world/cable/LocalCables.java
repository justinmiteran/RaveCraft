package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.cable.clip.ClipHit;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * The cables a client knows, so that common code can tell what a click does there as the server will. Every method
 * answers as a level that knows no cable: that is the server's and the GameTests' answer.
 */
public interface LocalCables {
	/** A level that knows no cable. */
	LocalCables NONE = new LocalCables() {
	};

	/**
	 * Whether the client's player started a cable of {@code color}.
	 *
	 * @param player the client's player
	 * @param color the colour of the cable in hand, or {@link com.ravecraft.mod.core.cable.clip.Segment#NO_COLOR}
	 * @return true when the server told this client that the player started such a cable
	 */
	default boolean started(Player player, int color) {
		return false;
	}

	/**
	 * Remembers the cables a device last showed.
	 *
	 * @param device the device
	 * @param views its cables, none when it has none
	 */
	default void received(DevicePos device, List<CableView> views) {
		// A level that knows no cable keeps none.
	}

	/**
	 * Whether a click lands on a known clip.
	 *
	 * @param host the clicked block
	 * @param face the clicked face
	 * @param hit the clicked point
	 * @return true when a known clip of that face is within {@link ClipHit#REACH} of the point
	 */
	default boolean near(BlockPos host, Direction face, Vec3 hit) {
		return false;
	}

	/**
	 * Whether a click lands near the free end of a known loose cable.
	 *
	 * @param level the client's level, which the tails rest on
	 * @param hit the clicked point
	 * @return true when a known loose end or its tail is near the point
	 */
	default boolean nearLooseEnd(BlockGetter level, Vec3 hit) {
		return false;
	}

	/**
	 * Whether a known clip sits in a cell, which a block may then not fill.
	 *
	 * @param cell the cell
	 * @return true when a known clip sits in it
	 */
	default boolean covers(BlockPos cell) {
		return false;
	}
}
