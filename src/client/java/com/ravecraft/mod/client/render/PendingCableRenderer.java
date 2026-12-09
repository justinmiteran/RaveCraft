package com.ravecraft.mod.client.render;

import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.world.cable.PendingStart;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.ClippedCurve;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketSpots;
import com.ravecraft.mod.world.cable.CableGround;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Draws the cables players hold: from the socket they were started at to the holder's hand, the same tube as a laid
 * cable. In first person the local player's cable reaches the hand seen on screen; otherwise it reaches the model's
 * hand. Positions are taken at the end of each frame's extraction, between ticks, and submitted with the frame.
 */
public final class PendingCableRenderer {
	/** The first-person hand, from the eye: ahead, aside (towards the main arm) and below, in blocks. */
	private static final double HAND_AHEAD = 0.6;
	private static final double HAND_ASIDE = 0.35;
	private static final double HAND_BELOW = 0.35;
	/** What this frame draws: filled at extraction, submitted with the frame's other features. */
	private final List<Drawn> frame = new ArrayList<>();

	/**
	 * One held cable ready to submit.
	 *
	 * @param socket the socket it was started at, in the world
	 * @param points its points, from its socket, in the world
	 * @param lights the light at each point
	 * @param color its colour as 0xRRGGBB
	 * @param out the way out of the started device's back, if known
	 * @param clips the clips laid so far, how they sit and the light at each
	 * @param width the width of the started device's sockets
	 */
	private record Drawn(Vec socket, List<Vec> points, int[] lights, int color, Optional<Direction> out,
			Clips clips, int width) {
	}

	/**
	 * The clips of a held cable.
	 *
	 * @param held the clips and how they sit
	 * @param lights the light at each
	 */
	private record Clips(ClippedCable.Held held, int[] lights) {
	}

	/** Takes the held cables at the end of each extraction and submits them with the frame. */
	public void register() {
		LevelExtractionEvents.END_EXTRACTION.register(this::extract);
		LevelRenderEvents.COLLECT_SUBMITS.register(this::submit);
	}

	private void extract(LevelExtractionContext context) {
		frame.clear();
		ClientLevel level = context.level();
		float partialTicks = context.deltaTracker().getGameTimeDeltaPartialTick(false);
		for (Map.Entry<Integer, PendingStart> held : SessionParts.current(Minecraft.getInstance())
				.map(s -> s.pendingCables().all()).orElse(Map.of()).entrySet()) {
			if (level.getEntity(held.getKey()) instanceof Player player) {
				drawn(level, held.getValue(), hand(player, context.camera(), partialTicks)).ifPresent(frame::add);
			}
		}
	}

	/** The cable from {@code start} to {@code hand}, when its device is still there. */
	private Optional<Drawn> drawn(ClientLevel level, PendingStart start, Vec hand) {
		if (!(level.getBlockEntity(start.pos()) instanceof CableDevice device)) {
			return Optional.empty();
		}
		return device.device().map(found -> {
			Vec socket = SocketSpots.of(found, CableDevice.pos(start.pos()), start.socket());
			Optional<Direction> out = level.getBlockState(start.pos())
					.getOptionalValue(HorizontalDirectionalBlock.FACING).map(Direction::getOpposite);
			Vec tip = CablePlug.tip(socket, out.orElse(null));
			List<Vec> curve = ClippedCurve.points(tip, start.clips(), hand, CableGround.of(level));
			List<Vec> points = CablePlug.throughPlugs(socket, out.orElse(null), curve, hand, null);
			int color = start.color() == Segment.NO_COLOR ? CableMesh.UNDYED : start.color();
			Clips clips = new Clips(new ClippedCable.Held(start.clips(), ClippedCable.poses(tip, start.clips(), hand)),
					ClippedCable.lights(start.clips(), level));
			return new Drawn(socket, points, CableMesh.lights(points, level), color, out, clips, SocketSpots.width(found));
		});
	}

	/** Where {@code player}'s cable reaches: the hand on screen in first person, the model's hand otherwise. */
	private Vec hand(Player player, Camera camera, float partialTicks) {
		if (player != Minecraft.getInstance().player || camera.isDetached()) {
			Vec3 rope = player.getRopeHoldPosition(partialTicks);
			return new Vec(rope.x, rope.y, rope.z);
		}
		Vec3 eye = camera.position();
		Vector3fc ahead = camera.forwardVector();
		Vector3fc left = camera.leftVector();
		Vector3fc up = camera.upVector();
		double aside = player.getMainArm() == HumanoidArm.RIGHT ? -HAND_ASIDE : HAND_ASIDE;
		return new Vec(eye.x + ahead.x() * HAND_AHEAD + left.x() * aside - up.x() * HAND_BELOW,
				eye.y + ahead.y() * HAND_AHEAD + left.y() * aside - up.y() * HAND_BELOW,
				eye.z + ahead.z() * HAND_AHEAD + left.z() * aside - up.z() * HAND_BELOW);
	}

	private void submit(LevelRenderContext context) {
		Vec3 camera = context.levelState().cameraRenderState.pos;
		Vec origin = new Vec(camera.x, camera.y, camera.z);
		for (Drawn drawn : frame) {
			CableMesh.submit(context.poseStack(), context.submitNodeCollector(), drawn.points(), drawn.lights(),
					drawn.color(), origin);
			ClippedCable.submit(context.poseStack(), context.submitNodeCollector(), drawn.clips().held(),
					drawn.clips().lights(), origin);
			drawn.out().ifPresent(out -> CablePlug.submit(context.poseStack(), context.submitNodeCollector(),
					drawn.socket(), new CablePlug.Back(out, drawn.width()), CablePlug.paint(drawn.lights()[0], drawn.color()), origin));
		}
	}
}
