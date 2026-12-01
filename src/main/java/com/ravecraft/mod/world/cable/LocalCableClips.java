package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableCurve;
import com.ravecraft.mod.core.cable.ClipCover;
import com.ravecraft.mod.core.cable.ClipHit;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.LooseAim;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * The clips of the cables a client knows, so that common code can tell whether a click lands on one, as the server
 * will. Client thread only; on a dedicated server it stays empty.
 */
public final class LocalCableClips {
	private static final Map<DevicePos, List<CableView>> DEVICES = new HashMap<>();

	private LocalCableClips() {
	}

	/**
	 * Remembers the cables a device last showed.
	 *
	 * @param device the device
	 * @param views its cables, none when it has none
	 */
	public static void received(DevicePos device, List<CableView> views) {
		if (views.isEmpty()) {
			DEVICES.remove(device);
		} else {
			DEVICES.put(device, views);
		}
	}

	/** Forgets every cable, as on leaving a world. */
	public static void clear() {
		DEVICES.clear();
	}

	/**
	 * Whether a click lands on a clip known to this client.
	 *
	 * @param host the clicked block
	 * @param face the clicked face
	 * @param hit the clicked point
	 * @return true when a known clip of that face is within {@link ClipHit#REACH} of the point
	 */
	public static boolean near(BlockPos host, Direction face, Vec3 hit) {
		DevicePos block = CableDevice.pos(host);
		return DEVICES.values().stream().flatMap(List::stream).flatMap(view -> view.clips().stream())
				.anyMatch(clip -> clip.host().equals(block) && clip.face().name().equals(face.name())
						&& distance(clip.spot(), hit) <= ClipHit.REACH);
	}

	/**
	 * Whether a click lands near the free end of a loose cable known to this client, as {@link LooseAim} sees it.
	 *
	 * @param level the client's level, which the tails rest on
	 * @param hit the clicked point
	 * @return true when a known loose end or its tail is within {@link com.ravecraft.mod.core.cable.LooseTail#LENGTH}
	 */
	public static boolean nearLooseEnd(BlockGetter level, Vec3 hit) {
		CableCurve.Ground ground = CableGround.of(level);
		Vec aimed = new Vec(hit.x, hit.y, hit.z);
		return DEVICES.values().stream().flatMap(List::stream).filter(CableView::loose)
				.filter(view -> LooseAim.near(view.to(), aimed))
				.anyMatch(view -> LooseAim.aims(LooseAim.previous(view.from(), view.clips()), view.to(), ground, aimed));
	}

	/**
	 * Whether a clip known to this client sits in a cell, which a block may then not fill. See {@link ClipCover}.
	 *
	 * @param cell the cell
	 * @return true when a known clip sits in it
	 */
	public static boolean covers(BlockPos cell) {
		DevicePos aimed = CableDevice.pos(cell);
		return DEVICES.values().stream().flatMap(List::stream).flatMap(view -> view.clips().stream())
				.anyMatch(clip -> ClipCover.cell(clip).equals(aimed));
	}

	private static double distance(Vec spot, Vec3 hit) {
		return Math.sqrt(Math.pow(spot.x() - hit.x, 2) + Math.pow(spot.y() - hit.y, 2)
				+ Math.pow(spot.z() - hit.z, 2));
	}
}
