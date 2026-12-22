package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.TextTab;
import com.ravecraft.mod.core.controls.SliderScale;
import com.ravecraft.mod.core.mixer.EffectKind;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.LogSteps;
import com.ravecraft.mod.core.mixer.ReverbType;
import com.ravecraft.mod.core.mixer.TableStrip;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** The page of an effect: its kind in place of the pages' tabs, what it does to a hit, and its settings. */
final class EffectPage implements DigitalPage {
	private static final PageKnobs.Control<EffectSettings> TYPE = new PageKnobs.Control<>("reverb", VoieStrip.VIOLET,
			SliderScale.steps(0, ReverbType.values().length - 1),
			step -> new Object[] {BusStrip.reverbName(ReverbType.byIndex(step))}, now -> now.reverb().ordinal(),
			(now, step) -> now.withReverb(ReverbType.byIndex(step)));
	private static final PageKnobs.Control<EffectSettings> REPEATS = new PageKnobs.Control<>("delay_repeats",
			VoieStrip.VIOLET, SliderScale.steps(0, EffectSettings.MAX_REPEATS), step -> new Object[] {step},
			EffectSettings::repeats, EffectSettings::withRepeats);

	private final PageContext from;
	private final TableStrip strip;
	private final PageTarget<EffectSettings> target;
	private final WheelRow wheels = new WheelRow();

	/** The page of an effect of the table. */
	EffectPage(PageContext from, TableStrip strip) {
		this.from = from;
		this.strip = strip;
		this.target = PageTarget.effect(from.table(), strip.index());
		// another effect chosen: the taps start afresh
		from.view().taps(strip);
		if (target.now().kind() == EffectKind.REVERB) {
			wheels.put("type", target, TYPE, now -> BusStrip.reverbName(now.reverb()));
		} else {
			wheels.put("time", target, time(), now -> MixerText.ms(now.timeMs()))
					.put("repeats", target, REPEATS, now -> Component.literal(now.repeats() + " %"))
					.button(this::tap);
		}
	}

	/** The delay's time. It reads the saved one: a tapped time falls between two steps, and stays until the knob turns. */
	private PageKnobs.Control<EffectSettings> time() {
		return new PageKnobs.Control<>("delay_time", VoieStrip.VIOLET, PageKnobs.log(LogSteps.TIME),
				step -> new Object[] {MixerText.ms(target.now().timeMs())}, now -> LogSteps.TIME.step(now.timeMs()),
				(now, step) -> step == LogSteps.TIME.step(now.timeMs()) ? now : now.withTime(LogSteps.TIME.value(step)));
	}

	/** The button that sets a delay's time from presses in time with the music. */
	private AbstractWidget tap(ScreenRectangle at) {
		return Button.builder(MixerText.text("label.tap"),
				b -> from.view().taps(strip).tap(Util.getMillis()).ifPresent(ms -> {
					target.change(now -> now.withTime(ms));
					wheels.refresh();
				})).bounds(at.left(), at.top(), at.width(), at.height())
				.tooltip(Tooltip.create(MixerText.text("tap.hint"))).build();
	}

	@Override
	public boolean wheels() {
		return true;
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		TextTab reverb = kind(EffectKind.REVERB, "reverb", x + DigitalLayout.TABS_X, y + DigitalLayout.TABS_Y);
		sink.accept(reverb);
		sink.accept(kind(EffectKind.DELAY, "delay", reverb.getRight() + ScreenHead.GAP, reverb.getY()));
		wheels.add(sink, x, y);
	}

	/** The tab that gives the effect a kind: lit for the one it has, and pressing that one changes nothing. */
	private TextTab kind(EffectKind kind, String key, int x, int y) {
		boolean on = target.now().kind() == kind;
		TextTab tab = new TextTab(x, y, MixerText.text("label." + key), VoieStrip.VIOLET, on, () -> {
			if (!on) {
				target.change(now -> now.withKind(kind));
				from.rebuild().run();
			}
		});
		tab.setTooltip(Tooltip.create(MixerText.text("effect_" + key + ".hint")));
		return tab;
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		TailPane.draw(graphics, font, target.now(), x + DigitalLayout.GLASS_X, y + DigitalLayout.GLASS_Y);
		wheels.draw(graphics, font, x, y);
	}
}
