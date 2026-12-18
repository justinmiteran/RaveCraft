package com.ravecraft.mod.client.render;

import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.Clip;
import com.ravecraft.mod.core.cable.network.ChainPlace;
import com.ravecraft.mod.core.cable.network.NetworkFocus;
import com.ravecraft.mod.core.cable.network.NetworkPalette;
import com.ravecraft.mod.core.cable.network.NetworkSnapshot;
import com.ravecraft.mod.core.cable.network.WireTrace;
import com.ravecraft.mod.core.cable.shape.CableCurve;
import com.ravecraft.mod.core.cable.shape.LineBudget;
import com.ravecraft.mod.world.cable.CableGround;
import com.ravecraft.mod.world.cable.NetworkView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The cables of the network tester's view: a line along each cable on the cable's own curve, a square at each clip,
 * the free end of a loose cable dashed in red, faded when off the way to the focus. The curves are shaped on the
 * ground once and kept until the view changes or the ground may have.
 */
final class NetworkWireGizmos {
	/** How often the traces are shaped again on the ground, which may have changed under them. */
	private static final long GROUND_TICKS = 20;
	/** Half the side of the square drawn at a clip. */
	private static final double CLIP_HALF = 0.05;
	/** The traces of the view last drawn, and when they were shaped. */
	private @Nullable NetworkView traced;
	private long tracedAt;
	private List<WireTrace> traces = List.of();

	/** Forgets the traces, when there is no view to draw. */
	void forget() {
		traced = null;
		traces = List.of();
	}

	/**
	 * Draws each cable along its curve, and its clips, faded when off the way to the focus.
	 *
	 * @param view the view
	 * @param level the level, for the ground
	 * @param camera where the camera is
	 * @param focus the place whose way stays lit, or null
	 * @param budget the lines left to draw this frame
	 */
	void draw(NetworkView view, ClientLevel level, Vec3 camera, @Nullable ChainPlace focus, LineBudget budget) {
		List<WireTrace> shaped = traces(view, level);
		List<NetworkSnapshot.Wire> wires = view.wires();
		for (int i = 0; i < wires.size(); i++) {
			NetworkSnapshot.Wire wire = wires.get(i);
			WireTrace trace = shaped.get(i);
			NetworkPalette.Stroke stroke = NetworkPalette.wire(NetworkFocus.lit(focus, wire.place()));
			int colour = NetworkPalette.withAlpha(NetworkPalette.outputColour(wire.place()), stroke.alpha());
			Frame frame = new Frame(camera, budget);
			steps(trace.solid(), colour, stroke.width(), false, frame);
			steps(trace.dashed(), NetworkPalette.withAlpha(NetworkPalette.RED, stroke.alpha()), stroke.width(), true,
					frame);
			clips(wire, NetworkPalette.withAlpha(NetworkPalette.COPPER, stroke.alpha()), frame);
		}
	}

	/** Where the camera is and the lines left this frame. */
	private record Frame(Vec3 camera, LineBudget budget) {
	}

	/** The traces of the view's cables, shaped again when the view changed or the ground may have. */
	private List<WireTrace> traces(NetworkView view, ClientLevel level) {
		long time = level.getGameTime();
		if (view != traced || Math.abs(time - tracedAt) >= GROUND_TICKS) {
			CableCurve.Ground ground = loadedGround(level);
			List<WireTrace> shaped = new ArrayList<>(view.wires().size());
			for (NetworkSnapshot.Wire wire : view.wires()) {
				shaped.add(WireTrace.of(wire, ground));
			}
			traced = view;
			tracedAt = time;
			traces = shaped;
		}
		return traces;
	}

	/** The ground of {@code level} where its chunks are loaded; none elsewhere, where the cable hangs freely. */
	private static CableCurve.Ground loadedGround(ClientLevel level) {
		CableCurve.Ground ground = CableGround.of(level);
		return (x, y, z) -> level.hasChunkAt((int) Math.floor(x), (int) Math.floor(z)) ? ground.top(x, y, z)
				: Double.NaN;
	}

	/** One line per step between neighbouring points; every other step skipped when dashed. */
	private static void steps(List<Vec> points, int argb, float width, boolean dashed, Frame frame) {
		int stride = dashed ? 2 : 1;
		LineBudget budget = frame.budget();
		for (int i = 0; i + 1 < points.size() && budget.left() > 0; i += stride) {
			Vec3 a = vec3(points.get(i));
			Vec3 b = vec3(points.get(i + 1));
			boolean near = a.distanceToSqr(frame.camera()) <= NetworkViewRenderer.DRAW_DISTANCE_SQR
					|| b.distanceToSqr(frame.camera()) <= NetworkViewRenderer.DRAW_DISTANCE_SQR;
			if (near && budget.take(1)) {
				Gizmos.line(a, b, argb, width).setAlwaysOnTop();
			}
		}
	}

	/** A small square at each clip within the draw distance. */
	private static void clips(NetworkSnapshot.Wire wire, int argb, Frame frame) {
		for (Clip clip : wire.clips()) {
			Vec3 spot = vec3(clip.spot());
			if (spot.distanceToSqr(frame.camera()) <= NetworkViewRenderer.DRAW_DISTANCE_SQR
					&& frame.budget().take(LineBudget.CUBOID)) {
				Gizmos.cuboid(new AABB(spot.subtract(CLIP_HALF, CLIP_HALF, CLIP_HALF),
						spot.add(CLIP_HALF, CLIP_HALF, CLIP_HALF)), GizmoStyle.stroke(argb)).setAlwaysOnTop();
			}
		}
	}

	private static Vec3 vec3(Vec v) {
		return new Vec3(v.x(), v.y(), v.z());
	}
}
