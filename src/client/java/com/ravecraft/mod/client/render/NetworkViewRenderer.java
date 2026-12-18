package com.ravecraft.mod.client.render;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.client.SessionParts;
import com.ravecraft.mod.core.cable.network.ChainPlace;
import com.ravecraft.mod.core.cable.shape.LineBudget;
import com.ravecraft.mod.world.cable.NetworkView;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the cable system the network tester shows, through the blocks, with vanilla gizmos, in the colour of each
 * output of the media player: a tinted box round each device with its tag above it, a line along each cable on the
 * cable's own curve, a square at each clip, the free end of a loose cable dashed in red; and a summary of the system on
 * the HUD, above the hotbar. When the player aims at a speaker, the way from the media player to it stays lit, the rest
 * fades, and the speaker shows its full name.
 * Devices are drawn by {@link NetworkDeviceGizmos}, cables by {@link NetworkWireGizmos}, the summary by
 * {@link NetworkViewHud}, all within one line budget per frame.
 */
public final class NetworkViewRenderer {
	/** How far from the camera the view is drawn, in blocks. */
	static final double DRAW_DISTANCE = 64;
	static final double DRAW_DISTANCE_SQR = DRAW_DISTANCE * DRAW_DISTANCE;
	private static final int MAX_LINES = 4096;
	private static final Identifier HUD_ID = RaveCraft.id("network_view");
	private static final long FAILURE_LOG_MS = 60_000;
	private final NetworkWireGizmos wires = new NetworkWireGizmos();
	private long lastFailureLog = Long.MIN_VALUE;

	/** Registers the drawing of the view in the world and its summary on the HUD. */
	public void register() {
		LevelExtractionEvents.END_EXTRACTION.register(this::emit);
		HudElementRegistry.addLast(HUD_ID, (graphics, delta) -> hud(graphics));
	}

	/** Never throws: an exception out of level extraction would crash the client. */
	private void emit(LevelExtractionContext context) {
		Optional<NetworkView> view = current();
		if (view.isEmpty()) {
			wires.forget();
			return;
		}
		try {
			Vec3 camera = context.camera().position();
			LineBudget budget = new LineBudget(MAX_LINES);
			ChainPlace focus = NetworkDeviceGizmos.draw(view.get(), camera, context.camera().forwardVector(), budget);
			wires.draw(view.get(), context.level(), camera, focus, budget);
		} catch (RuntimeException e) {
			logFailure(e);
		}
	}

	/** The summary of the system, one line centred above the hotbar. */
	private void hud(GuiGraphicsExtractor graphics) {
		Optional<NetworkView> view = current();
		if (view.isEmpty()) {
			return;
		}
		try {
			NetworkViewHud.extract(graphics, Minecraft.getInstance().font, view.get());
		} catch (RuntimeException e) {
			logFailure(e);
		}
	}

	private static Optional<NetworkView> current() {
		return SessionParts.current(Minecraft.getInstance()).flatMap(s -> s.networkView().current());
	}

	private void logFailure(RuntimeException e) {
		long now = System.currentTimeMillis();
		if (lastFailureLog == Long.MIN_VALUE || now - lastFailureLog >= FAILURE_LOG_MS) {
			lastFailureLog = now;
			RaveCraft.LOGGER.error("Network view drawing failed", e);
		}
	}
}
