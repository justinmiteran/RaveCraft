package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerKnob;
import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

/**
 * The row of wheels under the digital mixer's screen: six places, each with a knob and a small glass that tells its
 * name and its value. A page puts its wheels first, then its switch or button in the next place.
 */
final class WheelRow {
	/** The places of the row. */
	static final int PLACES = 6;
	private static final int LEFT = 4;
	private static final int PITCH = 70;
	private static final int KNOB_Y = 11;
	private static final int GLASS_X = 16;
	private static final int GLASS_Y = 3;
	private static final int GLASS_W = 51;
	private static final int GLASS_H = 31;
	private static final int LABEL_Y = 7;
	private static final int VALUE_Y = 20;
	private static final int BUTTON_X = 2;
	private static final int BUTTON_Y = 10;
	private static final int BUTTON_W = 64;
	private static final int BUTTON_H = 16;
	private static final int LABEL = 0xFFD0D0D0;

	private final List<Wheel> wheels = new ArrayList<>();
	private final List<Function<ScreenRectangle, AbstractWidget>> buttons = new ArrayList<>();
	private final List<Runnable> refreshes = new ArrayList<>();

	/** A knob, and the name and value its glass shows. */
	private record Wheel(Component label, int color, Supplier<Component> value, PageKnobs.Maker knob) {
	}

	/** Puts a wheel in the next place; its value is read again at each frame. */
	WheelRow put(Component label, int color, Supplier<Component> value, PageKnobs.Maker knob) {
		checkRoom();
		wheels.add(new Wheel(label, color, value, knob));
		return this;
	}

	/** Puts the wheel of a page's setting in the next place. */
	<T> WheelRow put(String label, PageTarget<T> target, PageKnobs.Control<T> control, Function<T, Component> value) {
		return put(MixerText.text("label." + label), control.color(), () -> value.apply(target.now()), (x, y) -> {
			MixerKnob knob = PageKnobs.of(target, control).at(x, y);
			refreshes.add(() -> knob.show(control.get().applyAsInt(target.now())));
			return knob;
		});
	}

	/** Puts a button in the next place, made to fill it. */
	WheelRow button(Function<ScreenRectangle, AbstractWidget> maker) {
		checkRoom();
		buttons.add(maker);
		return this;
	}

	/** Puts the page's switch in the next place. */
	WheelRow toggle(MixerToggle.Look look, boolean on, Consumer<Boolean> change) {
		return button(at -> toggle(at, look, on, change));
	}

	/** A switch that fills a place. */
	static MixerToggle toggle(ScreenRectangle at, MixerToggle.Look look, boolean on, Consumer<Boolean> change) {
		MixerToggle toggle = new MixerToggle(at.left(), at.top(), at.width(), look, on, change);
		toggle.setHeight(at.height());
		return toggle;
	}

	private void checkRoom() {
		if (wheels.size() + buttons.size() >= PLACES) {
			throw new IllegalStateException("A row holds " + PLACES + " places");
		}
	}

	/** Adds the wheels and buttons under a screen whose corner is at (x, y). */
	void add(Consumer<AbstractWidget> sink, int x, int y) {
		int top = y + DigitalLayout.WHEELS_Y;
		for (int i = 0; i < wheels.size(); i++) {
			sink.accept(wheels.get(i).knob().at(place(x, i), top + KNOB_Y));
		}
		for (int i = 0; i < buttons.size(); i++) {
			sink.accept(buttons.get(i).apply(new ScreenRectangle(place(x, wheels.size() + i) + BUTTON_X, top + BUTTON_Y,
					BUTTON_W, BUTTON_H)));
		}
	}

	/** Turns the knobs of the page's settings to what they are now. */
	void refresh() {
		refreshes.forEach(Runnable::run);
	}

	private static int place(int x, int i) {
		return x + LEFT + i * PITCH;
	}

	/** Draws the names and values. */
	void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		int top = y + DigitalLayout.WHEELS_Y;
		for (int i = 0; i < wheels.size(); i++) {
			Wheel wheel = wheels.get(i);
			int left = place(x, i) + GLASS_X;
			CurvePane.glass(graphics, left, top + GLASS_Y, GLASS_W, GLASS_H);
			centred(graphics, font, wheel.label(), left, top + LABEL_Y, LABEL);
			centred(graphics, font, wheel.value().get(), left, top + VALUE_Y, wheel.color());
		}
	}

	private static void centred(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
		String fitted = SpeakerSprites.fit(font, text.getString(), GLASS_W - 2);
		graphics.text(font, fitted, x + (GLASS_W - font.width(fitted) + 1) / 2, y, color, false);
	}
}
