package com.ravecraft.mod.client.render;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableCurve;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.LineBudget;
import com.ravecraft.mod.core.cable.NetworkSnapshot;
import com.ravecraft.mod.core.cable.NetworkSummaryText;
import com.ravecraft.mod.core.cable.WireTrace;
import com.ravecraft.mod.network.payload.NetworkViewPayload;
import com.ravecraft.mod.world.cable.CableGround;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the cable system the network tester shows, through the blocks, with vanilla gizmos: an outline round each
 * device with its name and rank above it, a line along each cable on the cable's own curve, a square at each clip, the
 * free end of a loose cable dashed in red; and a summary of the system on the HUD, above the hotbar.
 */
public final class NetworkViewRenderer {
	private static final int CYAN = 0xFF46D2E6;
	private static final int COPPER = 0xFFE0895F;
	private static final int RED = 0xFFE24B4A;
	private static final int WHITE = 0xFFFFFFFF;
	private static final float LINE_WIDTH = 2.5f;
	private static final float OUTLINE_PADDING = 0.02f;
	/** Half the side of the square drawn at a clip. */
	private static final double CLIP_HALF = 0.05;
	private static final double LABEL_HEIGHT = 1.3;
	private static final double DRAW_DISTANCE = 64;
	private static final double DRAW_DISTANCE_SQR = DRAW_DISTANCE * DRAW_DISTANCE;
	private static final int MAX_LINES = 4096;
	/** How often the traces are shaped again on the ground, which may have changed under them. */
	private static final long GROUND_TICKS = 20;
	private static final int HUD_ABOVE_BOTTOM = 72;
	private static final int HUD_PADDING = 2;
	private static final int HUD_BACKGROUND = 0x90000000;
	private static final Identifier HUD_ID = RaveCraft.id("network_view");
	private static final long FAILURE_LOG_MS = 60_000;
	private static long lastFailureLog = Long.MIN_VALUE;
	/** The traces of the view last drawn, and when they were shaped. */
	private static NetworkViewPayload.View traced;
	private static long tracedAt;
	private static List<WireTrace> traces = List.of();
	/** The lines left to draw this frame. */
	private static LineBudget budget = new LineBudget(0);

	private NetworkViewRenderer() {
	}

	/** Registers the drawing of the view in the world and its summary on the HUD. */
	public static void register() {
		LevelExtractionEvents.END_EXTRACTION.register(NetworkViewRenderer::emit);
		HudElementRegistry.addLast(HUD_ID, (graphics, delta) -> hud(graphics));
	}

	/** Never throws: an exception out of level extraction would crash the client. */
	private static void emit(LevelExtractionContext context) {
		Optional<NetworkViewPayload.View> view = ClientNetworkView.current();
		if (view.isEmpty()) {
			traced = null;
			traces = List.of();
			return;
		}
		try {
			Vec3 camera = context.camera().position();
			budget = new LineBudget(MAX_LINES);
			devices(view.get(), camera);
			wires(view.get(), context.level(), camera);
		} catch (RuntimeException e) {
			logFailure(e);
		}
	}

	/** The outline and the label of each device within the draw distance. */
	private static void devices(NetworkViewPayload.View view, Vec3 camera) {
		for (NetworkViewPayload.Entry entry : view.devices()) {
			Vec3 centre = Vec3.atCenterOf(entry.pos());
			if (centre.distanceToSqr(camera) > DRAW_DISTANCE_SQR || !budget.take(LineBudget.CUBOID)) {
				continue;
			}
			Gizmos.cuboid(entry.pos(), OUTLINE_PADDING, GizmoStyle.stroke(CYAN)).setAlwaysOnTop();
			Gizmos.billboardText(label(entry), centre.add(0, LABEL_HEIGHT, 0),
					TextGizmo.Style.forColorAndCentered(WHITE)).setAlwaysOnTop();
		}
	}

	/** The translated name of a device, after its rank when it has one. */
	private static String label(NetworkViewPayload.Entry entry) {
		String name = I18n.get(entry.nameKey());
		return entry.rank() > NetworkSnapshot.NO_RANK ? entry.rank() + NetworkSummaryText.SEPARATOR + name : name;
	}

	/** Each cable along its curve, and its clips. */
	private static void wires(NetworkViewPayload.View view, ClientLevel level, Vec3 camera) {
		List<WireTrace> shaped = traces(view, level);
		List<NetworkSnapshot.Wire> wires = view.wires();
		for (int i = 0; i < wires.size(); i++) {
			WireTrace trace = shaped.get(i);
			steps(trace.solid(), CYAN, false, camera);
			steps(trace.dashed(), RED, true, camera);
			clips(wires.get(i), camera);
		}
	}

	/** The traces of the view's cables, shaped again when the view changed or the ground may have. */
	private static List<WireTrace> traces(NetworkViewPayload.View view, ClientLevel level) {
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
	private static void steps(List<Vec> points, int argb, boolean dashed, Vec3 camera) {
		int stride = dashed ? 2 : 1;
		for (int i = 0; i + 1 < points.size() && budget.left() > 0; i += stride) {
			Vec3 a = vec3(points.get(i));
			Vec3 b = vec3(points.get(i + 1));
			boolean near = a.distanceToSqr(camera) <= DRAW_DISTANCE_SQR || b.distanceToSqr(camera) <= DRAW_DISTANCE_SQR;
			if (near && budget.take(1)) {
				Gizmos.line(a, b, argb, LINE_WIDTH).setAlwaysOnTop();
			}
		}
	}

	/** A small square at each clip within the draw distance. */
	private static void clips(NetworkSnapshot.Wire wire, Vec3 camera) {
		for (Clip clip : wire.clips()) {
			Vec3 spot = vec3(clip.spot());
			if (spot.distanceToSqr(camera) <= DRAW_DISTANCE_SQR && budget.take(LineBudget.CUBOID)) {
				Gizmos.cuboid(new AABB(spot.subtract(CLIP_HALF, CLIP_HALF, CLIP_HALF),
						spot.add(CLIP_HALF, CLIP_HALF, CLIP_HALF)), GizmoStyle.stroke(COPPER)).setAlwaysOnTop();
			}
		}
	}

	/** The summary of the system, one line centred above the hotbar. */
	private static void hud(GuiGraphicsExtractor graphics) {
		Optional<NetworkViewPayload.View> view = ClientNetworkView.current();
		if (view.isEmpty()) {
			return;
		}
		try {
			Font font = Minecraft.getInstance().font;
			String line = summary(view.get().summary());
			int width = font.width(line);
			int left = graphics.guiWidth() / 2 - width / 2;
			int y = graphics.guiHeight() - HUD_ABOVE_BOTTOM;
			graphics.fill(left - HUD_PADDING, y - 1, left + width + HUD_PADDING, y + font.lineHeight,
					HUD_BACKGROUND);
			graphics.text(font, line, left, y, WHITE, false);
		} catch (RuntimeException e) {
			logFailure(e);
		}
	}

	/** The summary line, translated. */
	private static String summary(NetworkSnapshot.Summary summary) {
		StringJoiner line = new StringJoiner(NetworkSummaryText.SEPARATOR);
		for (NetworkSummaryText.Part part : NetworkSummaryText.parts(summary)) {
			line.add(part.count().isPresent() ? I18n.get(part.key(), part.count().getAsInt()) : I18n.get(part.key()));
		}
		return line.toString();
	}

	private static Vec3 vec3(Vec v) {
		return new Vec3(v.x(), v.y(), v.z());
	}

	private static void logFailure(RuntimeException e) {
		long now = System.currentTimeMillis();
		if (lastFailureLog == Long.MIN_VALUE || now - lastFailureLog >= FAILURE_LOG_MS) {
			lastFailureLog = now;
			RaveCraft.LOGGER.error("Network view drawing failed", e);
		}
	}
}
