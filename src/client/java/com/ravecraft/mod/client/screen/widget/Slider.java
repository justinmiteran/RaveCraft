package com.ravecraft.mod.client.screen.widget;

import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.controls.Wheel;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * A control that runs through the values of a {@link SliderScale}: a click or a drag picks the nearest one, the wheel
 * and the arrow keys along it move it a notch. A subclass draws it and says what it shows in {@link #refresh()}.
 */
public abstract class Slider extends AbstractWidget {
	private static final long SEND_INTERVAL_MS = 250;
	private static final long HOLD_LOCAL_MS = 1000;

	private final Kind kind;
	private final IntConsumer onChange;
	private SliderScale scale;
	private int value;
	private int sent;
	private boolean dragging;
	private long lastSendMs;
	private long touchedMs;

	/** When a drag reports its values; the wheel and the keys always report at once. */
	public enum Send {
		/** Each new value, and the last one again on release: the server may have dropped it in a fast drag. */
		EACH_STEP,
		/** At most one every {@value #SEND_INTERVAL_MS} ms, and the last one on release. */
		THROTTLED,
		/** Only the last one, on release. */
		ON_RELEASE
	}

	/**
	 * Where the knob runs inside the widget.
	 *
	 * @param upright true from the bottom up, false from left to right
	 * @param before the pixels left or above the track
	 * @param after the pixels right or below it
	 * @param knob the knob's length along the track
	 */
	public record Track(boolean upright, int before, int after, int knob) {
	}

	/**
	 * What a slider is, whatever it shows.
	 *
	 * @param scale its values
	 * @param track where its knob runs
	 * @param send when a drag reports
	 */
	public record Kind(SliderScale scale, Track track, Send send) {
	}

	/**
	 * A slider on {@code value}.
	 *
	 * @param place its place and size
	 * @param kind its values, track and reports
	 * @param value the value shown first
	 * @param onChange gets the values the player picks
	 */
	protected Slider(ScreenRectangle place, Kind kind, int value, IntConsumer onChange) {
		super(place.left(), place.top(), place.width(), place.height(), Component.empty());
		this.kind = kind;
		this.scale = kind.scale();
		this.value = value;
		this.sent = value;
		this.onChange = onChange;
	}

	/** Updates the message or the tooltip after the value changed. */
	protected abstract void refresh();

	/**
	 * The value shown.
	 *
	 * @return the value
	 */
	public final int value() {
		return value;
	}

	/**
	 * Shows a value set elsewhere, without reporting it. It refreshes even on the same value: a tapped delay time
	 * changes the tooltip while it stays nearest to the same step.
	 *
	 * @param next the value
	 */
	public final void show(int next) {
		sent = next;
		value = next;
		refresh();
	}

	/**
	 * Runs the slider through other values.
	 *
	 * @param next the new scale
	 */
	protected final void rescale(SliderScale next) {
		scale = next;
	}

	/**
	 * Whether the player is dragging it.
	 *
	 * @return true during a drag
	 */
	protected final boolean dragging() {
		return dragging;
	}

	/**
	 * Whether the player moved it a moment ago: an older value from the server would make the knob jump back.
	 *
	 * @return true while the player's value stands
	 */
	protected final boolean held() {
		return dragging || Util.getMillis() < touchedMs + HOLD_LOCAL_MS;
	}

	/**
	 * Where the value sits on the scale.
	 *
	 * @return 0 at the start, 1 at the end
	 */
	protected final double fraction() {
		return scale.fraction(value);
	}

	/**
	 * Whether the value is above the lowest one.
	 *
	 * @return false at the start
	 */
	protected final boolean raised() {
		return value > scale.min();
	}

	/**
	 * The value at a place of the scale.
	 *
	 * @param fraction 0 at the start, 1 at the end
	 * @return the nearest value
	 */
	protected final int at(double fraction) {
		return scale.at(fraction);
	}

	/**
	 * The value under the mouse, the knob centred on it.
	 *
	 * @param mouseX the mouse, from the left
	 * @param mouseY the mouse, from the top
	 * @return the nearest value
	 */
	protected int valueAt(double mouseX, double mouseY) {
		Track track = kind.track();
		double from = (track.upright() ? mouseY - getY() : mouseX - getX()) - track.before() - track.knob() / 2.0;
		double along = from / ((track.upright() ? height : width) - track.before() - track.after() - track.knob());
		return scale.at(track.upright() ? 1 - along : along);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		dragging = true;
		set(valueAt(event.x(), event.y()), kind.send());
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			set(valueAt(event.x(), event.y()), kind.send());
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		if (dragging) {
			dragging = false;
			if (isActive() && (kind.send() == Send.EACH_STEP || value != sent)) {
				report();
			}
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		boolean upright = kind.track().upright();
		boolean more = upright ? event.isUp() : event.isRight();
		boolean less = upright ? event.isDown() : event.isLeft();
		if (!isActive() || !more && !less) {
			return false;
		}
		set(scale.move(value, more ? 1 : -1), Send.EACH_STEP);
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (!isActive() || scrollY == 0) {
			return false;
		}
		set(scale.move(value, Wheel.step(scrollY)), Send.EACH_STEP);
		return true;
	}

	private void set(int next, Send send) {
		touchedMs = Util.getMillis();
		boolean changed = next != value;
		value = next;
		boolean due = send == Send.EACH_STEP || send == Send.THROTTLED && touchedMs - lastSendMs >= SEND_INTERVAL_MS;
		if (due && value != sent) {
			report();
		}
		if (changed) {
			refresh();
		}
	}

	private void report() {
		touchedMs = Util.getMillis();
		lastSendMs = touchedMs;
		sent = value;
		onChange.accept(value);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
