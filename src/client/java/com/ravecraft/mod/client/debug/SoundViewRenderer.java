package com.ravecraft.mod.client.debug;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.client.ClientParts;
import com.ravecraft.mod.client.audio.render.SoundViewSnapshots;
import com.ravecraft.mod.client.options.SoundViewLayers;
import com.ravecraft.mod.core.acoustics.debug.view.SoundViewMode;
import com.ravecraft.mod.core.geometry.Vec;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Draws the sound view with vanilla gizmos at the end of level extraction: the paths of the loudest speakers
 * ({@link SoundPathGizmos}) and the room probes ({@link SoundRoomGizmos}). The listener's room is summed up on the
 * HUD ({@link SoundViewHud}). Emits nothing while both layers are off, and never lets a failure out.
 */
public final class SoundViewRenderer {
	private static final Identifier HUD_ID = RaveCraft.id("sound_view");
	private static final long FAILURE_LOG_MS = 60_000;
	private long lastFailureLog = Long.MIN_VALUE;

	/** Registers the drawing of the sound view in the world and its HUD lines. */
	public void register() {
		LevelExtractionEvents.END_EXTRACTION.register(context -> emit());
		HudElementRegistry.addLast(HUD_ID, (graphics, delta) -> hud(graphics));
	}

	/** Never throws: an exception out of level extraction would crash the client. */
	private void emit() {
		SoundViewMode mode = SoundViewLayers.mode();
		if (mode == SoundViewMode.NONE) {
			return;
		}
		try {
			Vec camera = GizmoLines.vec(Minecraft.getInstance().gameRenderer.mainCamera().position());
			if (mode.paths()) {
				SoundPathGizmos.draw(snapshots().paths(), camera);
			}
			if (mode.rooms()) {
				SoundRoomGizmos.draw(snapshots(), camera);
			}
		} catch (RuntimeException e) {
			logFailure(e);
		}
	}

	/** The listener's room on the HUD, while the rooms layer is on. */
	private void hud(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!SoundViewLayers.mode().rooms() || minecraft.level == null) {
			return;
		}
		try {
			SoundViewHud.extract(graphics, minecraft.font, snapshots());
		} catch (RuntimeException e) {
			logFailure(e);
		}
	}

	private static SoundViewSnapshots snapshots() {
		return ClientParts.of(Minecraft.getInstance()).acoustics().snapshots();
	}

	private void logFailure(RuntimeException e) {
		long now = System.currentTimeMillis();
		if (lastFailureLog == Long.MIN_VALUE || now - lastFailureLog >= FAILURE_LOG_MS) {
			lastFailureLog = now;
			RaveCraft.LOGGER.error("Sound view drawing failed", e);
		}
	}
}
