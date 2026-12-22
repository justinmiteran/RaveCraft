package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.LogSteps;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** The page of the table's effects, two side by side, with a pager when the table has more. */
final class EffectsPage implements DigitalPage {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int X = 4;
	private static final int SIDE_W = 148;
	private static final int RULE_H = 90;
	private static final int ROW_Y = 16;
	private static final int KIND_W = 44;
	private static final int KIND_PITCH = 46;
	private static final int TAP_X = 96;
	private static final int TAP_W = 40;
	private static final int KNOBS_Y = 36;
	private static final int CELL = 44;
	private static final int TYPE_W = 60;
	private static final int NOTCH_Y = 48;
	private static final int RETURN_X = 76;
	private static final int RETURN_W = 50;
	private static final int PAGER_Y = 79;
	private static final int PAGER_TEXT_X = 23;
	private static final int PAGER_TEXT_Y = 82;
	private static final int NEXT_X = 50;
	private static final int ARROW_W = 14;
	private static final int ARROW_H = 13;

	private final MixerTable table;
	private final EffectsView view;
	private final Runnable rebuild;
	private final PageKnobs knobs = new PageKnobs();
	/** The time knob of each side that has a delay, which a tap turns. */
	private final MixerKnob[] times = new MixerKnob[EffectsView.SIDES];

	/** The page of the table; {@code rebuild} makes the screen's controls again. */
	EffectsPage(MixerTable table, EffectsView view, Runnable rebuild) {
		this.table = table;
		this.view = view;
		this.rebuild = rebuild;
		for (int side = 0; side < EffectsView.SIDES; side++) {
			if (target(side).now().kind() == EffectKind.REVERB) {
				knobs.put("return", returned(side), side * SIDE_W + RETURN_X, KNOBS_Y, RETURN_W);
			} else {
				int left = side * SIDE_W + X;
				knobs.put("time", time(side), left, KNOBS_Y, CELL)
						.put("repeats", PageKnobs.of(target(side), repeats()), left + CELL, KNOBS_Y, CELL)
						.put("return", returned(side), left + 2 * CELL, KNOBS_Y, CELL);
			}
		}
	}

	private int effect(int side) {
		return view.pair(table) * EffectsView.SIDES + side;
	}

	private PageTarget<EffectSettings> target(int side) {
		return PageTarget.effect(table, effect(side));
	}

	private PageKnobs.Maker returned(int side) {
		int n = effect(side) + 1;
		return PageKnobs.of(target(side), new PageKnobs.Control<>("effect_return", VoieStrip.VIOLET, DbStep.SCALE,
				db -> new Object[] {n, MixerText.db(db)}, EffectSettings::returnDb, EffectSettings::withReturn));
	}

	private static PageKnobs.Control<EffectSettings> repeats() {
		return new PageKnobs.Control<>("delay_repeats", VoieStrip.VIOLET,
				SliderScale.steps(0, EffectSettings.MAX_REPEATS), step -> new Object[] {step},
				EffectSettings::repeats, EffectSettings::withRepeats);
	}

	/** The delay's time. It reads the saved one: a tapped time falls between two steps, and stays until the knob turns. */
	private PageKnobs.Maker time(int side) {
		PageTarget<EffectSettings> target = target(side);
		PageKnobs.Maker knob = PageKnobs.of(target, new PageKnobs.Control<>("delay_time", VoieStrip.VIOLET,
				PageKnobs.log(LogSteps.TIME), step -> new Object[] {MixerText.ms(target.now().timeMs())},
				now -> LogSteps.TIME.step(now.timeMs()),
				(now, step) -> step == LogSteps.TIME.step(now.timeMs()) ? now
						: now.withTime(LogSteps.TIME.value(step))));
		return (x, y) -> {
			times[side] = knob.at(x, y);
			return times[side];
		};
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		for (int side = 0; side < EffectsView.SIDES; side++) {
			int left = x + side * SIDE_W;
			kind(sink, side, EffectKind.REVERB, left + X, y + ROW_Y);
			kind(sink, side, EffectKind.DELAY, left + X + KIND_PITCH, y + ROW_Y);
			PageTarget<EffectSettings> target = target(side);
			if (target.now().kind() == EffectKind.REVERB) {
				sink.accept(BusStrip.reverbType(left + X + (TYPE_W - BusStrip.NOTCH_W) / 2, y + NOTCH_Y,
						target.now().reverb(), type -> target.change(now -> now.withReverb(type))));
			} else {
				tap(sink, side, left + TAP_X, y + ROW_Y);
			}
		}
		knobs.add(sink, x, y);
		if (EffectsView.pairs(table) > 1) {
			arrow(sink, "<", -1, x + X, y + PAGER_Y);
			arrow(sink, ">", 1, x + NEXT_X, y + PAGER_Y);
		}
	}

	/** Adds the button that gives an effect a kind: lit for the one it has, and pressing that one changes nothing. */
	private void kind(Consumer<AbstractWidget> sink, int side, EffectKind kind, int x, int y) {
		PageTarget<EffectSettings> target = target(side);
		String key = kind == EffectKind.REVERB ? "reverb" : "delay";
		Component name = MixerText.text("label." + key);
		Tooltip tip = Tooltip.create(MixerText.text("effect_" + key + ".hint"));
		sink.accept(new MixerToggle(x, y, KIND_W, new MixerToggle.Look(name, name, VoieStrip.VIOLET, on -> tip),
				target.now().kind() == kind, on -> {
					target.change(now -> now.withKind(kind));
					rebuild.run();
				}));
	}

	/** Adds the button that sets a delay's time from presses in time with the music. */
	private void tap(Consumer<AbstractWidget> sink, int side, int x, int y) {
		PageTarget<EffectSettings> target = target(side);
		sink.accept(Button.builder(MixerText.text("label.tap"),
				b -> view.taps(side).tap(Util.getMillis()).ifPresent(ms -> {
					target.change(now -> now.withTime(ms));
					times[side].show(LogSteps.TIME.step(ms));
				})).bounds(x, y, TAP_W, MixerToggle.HEIGHT)
				.tooltip(Tooltip.create(MixerText.text("tap.hint"))).build());
	}

	/** A text centred in {@code w} pixels from {@code x}. */
	private static void centred(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int w) {
		graphics.text(font, text, x + (w - font.width(text) + 1) / 2, y, VoieStrip.VIOLET, false);
	}

	/** Adds an arrow of the pager, out of use at its end. */
	private void arrow(Consumer<AbstractWidget> sink, String text, int by, int x, int y) {
		int next = view.pair(table) + by;
		Button arrow = Button.builder(Component.literal(text), b -> {
			view.show(next);
			rebuild.run();
		}).bounds(x, y, ARROW_W, ARROW_H).build();
		arrow.active = next >= 0 && next < EffectsView.pairs(table);
		sink.accept(arrow);
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		graphics.fill(x + SIDE_W - 1, y + X, x + SIDE_W, y + X + RULE_H, VoieStrip.RULE);
		for (int side = 0; side < EffectsView.SIDES; side++) {
			int left = x + side * SIDE_W;
			graphics.text(font, MixerText.text("label.effect", effect(side) + 1), left + X, y + X, VoieStrip.VIOLET, false);
			EffectSettings now = target(side).now();
			if (now.kind() == EffectKind.REVERB) {
				centred(graphics, font, BusStrip.reverbName(now.reverb()), left + X, y + KNOBS_Y, TYPE_W);
			} else {
				graphics.text(font, MixerText.ms(now.timeMs()), left + TAP_X, y + X, WHITE, false);
			}
		}
		knobs.draw(graphics, font, x, y);
		int pairs = EffectsView.pairs(table);
		if (pairs > 1) {
			graphics.text(font, view.pair(table) + 1 + " / " + pairs, x + PAGER_TEXT_X, y + PAGER_TEXT_Y, VoieStrip.STEEL, false);
		}
	}
}
