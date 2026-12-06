package com.ravecraft.mod.client.debug;

import static com.ravecraft.mod.client.debug.GizmoLines.oneDecimal;
import static com.ravecraft.mod.client.debug.GizmoLines.twoDecimals;

import com.ravecraft.mod.client.audio.render.SoundViewSnapshots;
import com.ravecraft.mod.core.acoustics.debug.view.RoomView;
import com.ravecraft.mod.core.acoustics.reverb.Echo;
import com.ravecraft.mod.core.acoustics.reverb.RoomShape;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/** The listener's room on the HUD, at the top of the screen, since it is measured from the player's own head. */
final class SoundViewHud {
	private static final int HUD_TOP = 4;
	private static final int HUD_PADDING = 2;
	private static final int HUD_BACKGROUND = 0x90000000;
	private static final int WHITE = 0xFFFFFFFF;

	private SoundViewHud() {
	}

	/**
	 * Draws the HUD lines, centred, each on its dark band.
	 *
	 * @param graphics where to draw
	 * @param font the font
	 * @param snapshots the rooms last measured
	 */
	static void extract(GuiGraphicsExtractor graphics, Font font, SoundViewSnapshots snapshots) {
		int centre = graphics.guiWidth() / 2;
		int y = HUD_TOP;
		for (String line : lines(snapshots)) {
			int width = font.width(line);
			graphics.fill(centre - width / 2 - HUD_PADDING, y - 1, centre + width / 2 + HUD_PADDING,
					y + font.lineHeight, HUD_BACKGROUND);
			graphics.text(font, line, centre - width / 2, y, WHITE, false);
			y += font.lineHeight + 1;
		}
	}

	/** The HUD lines about the listener's room. */
	private static List<String> lines(SoundViewSnapshots snapshots) {
		List<String> lines = new ArrayList<>(3);
		RoomView room = snapshots.listenerRoom();
		RoomShape shape = room == null ? null : room.shape();
		String fluid = room == null ? null : room.fluid();
		if (fluid != null) {
			lines.add(I18n.get("debug.ravecraft.sound_view.fluid", fluid));
		} else if (room == null || shape == null) {
			lines.add(I18n.get("debug.ravecraft.sound_view.measuring"));
		} else {
			lines.add(I18n.get("debug.ravecraft.sound_view.room", String.format(Locale.ROOT, "%.0f",
					shape.openness() * 100), oneDecimal(shape.meanFreePath()), twoDecimals(shape.absorption()),
					twoDecimals(shape.irregularity())));
			Echo echo = room.echo();
			lines.add(echo.equals(Echo.NONE)
					? I18n.get("debug.ravecraft.sound_view.reverb_no_echo", twoDecimals(room.rt60()))
					: I18n.get("debug.ravecraft.sound_view.reverb", twoDecimals(room.rt60()),
							twoDecimals(echo.delaySeconds()), twoDecimals(echo.gain())));
		}
		int slots = 0;
		for (int slot = 0; slot < 2; slot++) {
			if (snapshots.slotRoom(slot) != null) {
				slots++;
			}
		}
		lines.add(I18n.get("debug.ravecraft.sound_view.slots", slots));
		return lines;
	}
}
