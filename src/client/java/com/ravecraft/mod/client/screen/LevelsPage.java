package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.LevelBars.Level;
import com.ravecraft.mod.core.mixer.LevelGroups;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** A page of levels: a bar for each of them, and the wheels of one group. */
final class LevelsPage implements DigitalPage {
	private final PageContext from;
	private final StripPage page;
	private final List<Level> levels;
	private final int group;
	private final WheelRow wheels = new WheelRow();

	/** The page of some levels, on the group that {@code page} last showed. */
	LevelsPage(PageContext from, StripPage page, List<Level> levels) {
		this.from = from;
		this.page = page;
		this.levels = levels;
		LevelGroups groups = new LevelGroups(levels.size(), DigitalLayout.GLASS_W);
		this.group = groups.settle(from.view().group(page));
		int first = groups.first(group);
		for (Level level : levels.subList(first, first + groups.size(group))) {
			wheels.put(level.name(), level.color(), () -> MixerText.level(level.db().getAsInt()), level.knob());
		}
	}

	@Override
	public boolean wheels() {
		return true;
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		sink.accept(new LevelBars(x + DigitalLayout.GLASS_X, y + DigitalLayout.GLASS_Y, levels, group, next -> {
			from.view().group(page, next);
			from.rebuild().run();
		}));
		wheels.add(sink, x, y);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		wheels.draw(graphics, font, x, y);
	}
}
