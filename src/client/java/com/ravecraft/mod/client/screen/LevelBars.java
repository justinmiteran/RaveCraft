package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.core.controls.Wheel;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.LevelGroups;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

/**
 * Every level of a page as a bar, in the digital mixer's screen. A frame holds the group that the wheels under it set;
 * pressing a bar, the mouse wheel and the arrow keys choose another group.
 */
final class LevelBars extends AbstractWidget {
	private static final int BAR_Y = 3;
	private static final int BAR_H = 52;
	private static final int NAME_Y = 57;
	private static final int FRAME_Y = 1;
	private static final int FRAME_H = 65;
	/** From this pitch on, a whole name fits under a bar; from the next one on, a short one. */
	private static final int NAME_PITCH = 40;
	private static final int SHORT_PITCH = 20;
	private static final int NAME_BAR_W = 16;
	private static final int SHORT_BAR_W = 9;
	private static final int NUMBER_BAR_W = 7;
	/** What the empty part of a bar keeps of its colour. */
	private static final float DIM = 0.2F;

	private final List<Level> levels;
	private final LevelGroups groups;
	private final int group;
	private final IntConsumer show;

	/**
	 * A level of a page.
	 *
	 * @param name its whole name
	 * @param shortName its name in a letter and a number; without the letter when the bars are close
	 * @param color its role's colour
	 * @param db the level now, in decibels
	 * @param knob the knob that sets it
	 */
	record Level(Component name, String shortName, int color, IntSupplier db, PageKnobs.Maker knob) {
	}

	/**
	 * The bars of some levels.
	 *
	 * @param x the left edge
	 * @param y the top
	 * @param levels the levels, from the left
	 * @param group the group in the frame
	 * @param show gets the group the player chooses
	 */
	LevelBars(int x, int y, List<Level> levels, int group, IntConsumer show) {
		super(x, y, DigitalLayout.GLASS_W, DigitalLayout.GLASS_H, Component.empty());
		this.levels = List.copyOf(levels);
		this.groups = new LevelGroups(levels.size(), DigitalLayout.GLASS_W);
		this.group = group;
		this.show = show;
	}

	private void choose(int next) {
		int settled = groups.settle(next);
		if (settled != group) {
			show.accept(settled);
		}
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		int bar = groups.at(event.x() - getX());
		if (bar >= 0) {
			choose(groups.of(bar));
		}
	}

	/** Used up even at the ends, so that the strips do not scroll once the last group is reached. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (groups.groups() < 2 || scrollY == 0) {
			return false;
		}
		choose(group - Wheel.step(scrollY));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (groups.groups() < 2 || !event.isLeft() && !event.isRight()) {
			return false;
		}
		choose(group + (event.isRight() ? 1 : -1));
		return true;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		CurvePane.glass(graphics, getX(), getY(), width, height);
		int pitch = groups.pitch();
		int left = getX() + groups.left();
		for (int i = 0; i < levels.size(); i++) {
			bar(graphics, levels.get(i), left + i * pitch, pitch);
		}
		Place frame = new Place(left + groups.first(group) * pitch - 1, getY() + FRAME_Y, FRAME_H);
		BankStrip.frame(graphics, frame, groups.size(group) * pitch + 2);
	}

	/** Draws a level, centred in {@code pitch} pixels from {@code x}. */
	private void bar(GuiGraphicsExtractor graphics, Level level, int x, int pitch) {
		int w = pitch >= NAME_PITCH ? NAME_BAR_W : pitch >= SHORT_PITCH ? SHORT_BAR_W : NUMBER_BAR_W;
		int left = x + (pitch - w) / 2;
		int bottom = getY() + BAR_Y + BAR_H;
		int lit = Math.round((float) BAR_H * (level.db().getAsInt() - DbStep.OFF) / (DbStep.MAX - DbStep.OFF));
		graphics.fill(left, bottom - BAR_H, left + w, bottom, ARGB.scaleRGB(level.color(), DIM));
		graphics.fill(left, bottom - lit, left + w, bottom, level.color());
		Font font = Minecraft.getInstance().font;
		String name = pitch >= NAME_PITCH ? level.name().getString()
				: pitch >= SHORT_PITCH ? level.shortName() : level.shortName().substring(1);
		graphics.text(font, name, x + (pitch - font.width(name) + 1) / 2, getY() + NAME_Y, level.color(), false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
