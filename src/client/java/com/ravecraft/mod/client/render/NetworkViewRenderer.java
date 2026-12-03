package com.ravecraft.mod.client.render;

import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.world.cable.NetworkView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.AimPick;
import com.ravecraft.mod.core.cable.CableCurve;
import com.ravecraft.mod.core.cable.ChainPlace;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.LineBudget;
import com.ravecraft.mod.core.cable.NetworkFocus;
import com.ravecraft.mod.core.cable.NetworkSnapshot;
import com.ravecraft.mod.core.cable.NetworkSummaryText;
import com.ravecraft.mod.core.cable.WireTrace;
import com.ravecraft.mod.world.cable.CableGround;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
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
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Draws the cable system the network tester shows, through the blocks, with vanilla gizmos, in the colour of each
 * output of the media player: a tinted box round each device with its tag above it, a line along each cable on the
 * cable's own curve, a square at each clip, the free end of a loose cable dashed in red; and a summary of the system on
 * the HUD, above the hotbar. When the player aims at a speaker, the way from the media player to it stays lit, the rest
 * fades, and the speaker shows its full name.
 */
public final class NetworkViewRenderer {
	/** The colour of output 1. */
	private static final int BLUE = 0xFF5AA9F0;
	/** The colour of output 2. */
	private static final int ORANGE = 0xFFF0A030;
	/** The colour of what is behind no media player. */
	private static final int TEAL = 0xFF7FC8D0;
	/** The colour of the media player. */
	private static final int IVORY = 0xFFF1EFE8;
	private static final int COPPER = 0xFFE0895F;
	private static final int RED = 0xFFE24B4A;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int OUTPUT_TWO = 2;
	private static final int LIT_ALPHA = 0xFF;
	private static final int DIM_ALPHA = 0x50;
	private static final int FILL_ALPHA = 0x40;
	private static final int DIM_FILL_ALPHA = 0x10;
	private static final int AIMED_FILL_ALPHA = 0x70;
	private static final int ALPHA_SHIFT = 24;
	private static final int RGB = 0xFFFFFF;
	private static final float LINE_WIDTH = 4f;
	private static final float DIM_LINE_WIDTH = 2f;
	private static final float AIMED_LINE_WIDTH = 5f;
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
	private static NetworkView traced;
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
		Optional<NetworkView> view = SessionParts.current(Minecraft.getInstance()).flatMap(s -> s.networkView().current());
		if (view.isEmpty()) {
			traced = null;
			traces = List.of();
			return;
		}
		try {
			Vec3 camera = context.camera().position();
			budget = new LineBudget(MAX_LINES);
			OptionalInt aimed = aimed(view.get(), camera, context.camera().forwardVector());
			ChainPlace focus = focus(view.get(), aimed);
			devices(view.get(), camera, aimed, focus);
			wires(view.get(), context.level(), camera, focus);
		} catch (RuntimeException e) {
			logFailure(e);
		}
	}

	/** The device the player looks at, through the blocks. */
	private static OptionalInt aimed(NetworkView view, Vec3 camera, Vector3fc forward) {
		List<Vec> centres = view.devices().stream().map(entry -> vec(Vec3.atCenterOf(entry.pos()))).toList();
		return AimPick.nearest(vec(camera), new Vec(forward.x(), forward.y(), forward.z()), centres, DRAW_DISTANCE);
	}

	/** The place whose way from the media player stays lit: null when nothing, or the media player, is aimed at. */
	private static @Nullable ChainPlace focus(NetworkView view, OptionalInt aimed) {
		if (aimed.isEmpty() || view.devices().get(aimed.getAsInt()).player()) {
			return null;
		}
		return view.devices().get(aimed.getAsInt()).place();
	}

	/** The box and the label of each device within the draw distance. */
	private static void devices(NetworkView view, Vec3 camera, OptionalInt aimed,
			@Nullable ChainPlace focus) {
		List<NetworkView.Entry> entries = view.devices();
		for (int i = 0; i < entries.size(); i++) {
			NetworkView.Entry entry = entries.get(i);
			if (Vec3.atCenterOf(entry.pos()).distanceToSqr(camera) <= DRAW_DISTANCE_SQR
					&& budget.take(LineBudget.CUBOID)) {
				device(entry, aimed.isPresent() && aimed.getAsInt() == i, focus);
			}
		}
	}

	/** One device's box, and its label when it stays lit. */
	private static void device(NetworkView.Entry entry, boolean aimed, @Nullable ChainPlace focus) {
		boolean lit = aimed || entry.player() || NetworkFocus.lit(focus, entry.place());
		int colour = entry.player() ? IVORY : outputColour(entry.place());
		Gizmos.cuboid(entry.pos(), OUTLINE_PADDING, box(colour, lit, aimed)).setAlwaysOnTop();
		String label = label(entry, aimed);
		if (lit && !label.isEmpty()) {
			Gizmos.billboardText(label, Vec3.atCenterOf(entry.pos()).add(0, LABEL_HEIGHT, 0),
					TextGizmo.Style.forColorAndCentered(entry.player() ? WHITE : colour)).setAlwaysOnTop();
		}
	}

	/** The stroke and fill of a device's box: strongest when aimed at, faint when faded. */
	private static GizmoStyle box(int colour, boolean lit, boolean aimed) {
		if (aimed) {
			return GizmoStyle.strokeAndFill(colour, AIMED_LINE_WIDTH, withAlpha(colour, AIMED_FILL_ALPHA));
		}
		if (lit) {
			return GizmoStyle.strokeAndFill(colour, LINE_WIDTH, withAlpha(colour, FILL_ALPHA));
		}
		return GizmoStyle.strokeAndFill(withAlpha(colour, DIM_ALPHA), DIM_LINE_WIDTH, withAlpha(colour, DIM_FILL_ALPHA));
	}

	/**
	 * The label of a device: the media player's name; a speaker's tag, followed by its name when aimed at; the name
	 * alone of a device behind no media player, when aimed at.
	 */
	private static String label(NetworkView.Entry entry, boolean aimed) {
		if (entry.player()) {
			return I18n.get(entry.nameKey());
		}
		String tag = NetworkFocus.tag(entry.place());
		if (!aimed) {
			return tag;
		}
		String name = I18n.get(entry.nameKey());
		return tag.isEmpty() ? name : tag + " " + name;
	}

	/** The colour of the output a device or cable is on. */
	private static int outputColour(ChainPlace place) {
		if (place.output() == ChainPlace.NO_OUTPUT) {
			return TEAL;
		}
		return place.output() == OUTPUT_TWO ? ORANGE : BLUE;
	}

	private static int withAlpha(int argb, int alpha) {
		return alpha << ALPHA_SHIFT | argb & RGB;
	}

	/** Each cable along its curve, and its clips, faded when off the way to the focus. */
	private static void wires(NetworkView view, ClientLevel level, Vec3 camera,
			@Nullable ChainPlace focus) {
		List<WireTrace> shaped = traces(view, level);
		List<NetworkSnapshot.Wire> wires = view.wires();
		for (int i = 0; i < wires.size(); i++) {
			NetworkSnapshot.Wire wire = wires.get(i);
			WireTrace trace = shaped.get(i);
			boolean lit = NetworkFocus.lit(focus, wire.place());
			int alpha = lit ? LIT_ALPHA : DIM_ALPHA;
			float width = lit ? LINE_WIDTH : DIM_LINE_WIDTH;
			steps(trace.solid(), withAlpha(outputColour(wire.place()), alpha), width, false, camera);
			steps(trace.dashed(), withAlpha(RED, alpha), width, true, camera);
			clips(wire, withAlpha(COPPER, alpha), camera);
		}
	}

	/** The traces of the view's cables, shaped again when the view changed or the ground may have. */
	private static List<WireTrace> traces(NetworkView view, ClientLevel level) {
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
	private static void steps(List<Vec> points, int argb, float width, boolean dashed, Vec3 camera) {
		int stride = dashed ? 2 : 1;
		for (int i = 0; i + 1 < points.size() && budget.left() > 0; i += stride) {
			Vec3 a = vec3(points.get(i));
			Vec3 b = vec3(points.get(i + 1));
			boolean near = a.distanceToSqr(camera) <= DRAW_DISTANCE_SQR || b.distanceToSqr(camera) <= DRAW_DISTANCE_SQR;
			if (near && budget.take(1)) {
				Gizmos.line(a, b, argb, width).setAlwaysOnTop();
			}
		}
	}

	/** A small square at each clip within the draw distance. */
	private static void clips(NetworkSnapshot.Wire wire, int argb, Vec3 camera) {
		for (Clip clip : wire.clips()) {
			Vec3 spot = vec3(clip.spot());
			if (spot.distanceToSqr(camera) <= DRAW_DISTANCE_SQR && budget.take(LineBudget.CUBOID)) {
				Gizmos.cuboid(new AABB(spot.subtract(CLIP_HALF, CLIP_HALF, CLIP_HALF),
						spot.add(CLIP_HALF, CLIP_HALF, CLIP_HALF)), GizmoStyle.stroke(argb)).setAlwaysOnTop();
			}
		}
	}

	/** The summary of the system, one line centred above the hotbar. */
	private static void hud(GuiGraphicsExtractor graphics) {
		Optional<NetworkView> view = SessionParts.current(Minecraft.getInstance()).flatMap(s -> s.networkView().current());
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

	private static Vec vec(Vec3 v) {
		return new Vec(v.x, v.y, v.z);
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
