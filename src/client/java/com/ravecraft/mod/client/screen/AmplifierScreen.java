package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.network.payload.AmplifierSettingsPayload;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * An amplifier's screen: its power, the gain of each channel and its mode. Each change goes to the server at once.
 */
public class AmplifierScreen extends Screen {
	private static final int WIDTH = 200;
	private static final int ROW = 24;
	private static final int BUTTON_H = 20;
	private static final int STEPS = AmpSettings.MAX_GAIN - AmpSettings.GAIN_OFF;

	private final BlockPos pos;
	private AmpSettings settings;

	/**
	 * The screen of the amplifier at {@code pos}, showing the settings its block entity last received.
	 *
	 * @param pos the amplifier
	 * @param title the title
	 */
	public AmplifierScreen(BlockPos pos, Component title) {
		super(title);
		this.pos = pos;
		this.settings = Minecraft.getInstance().level != null
				&& Minecraft.getInstance().level.getBlockEntity(pos) instanceof AmplifierBlockEntity amp
				? amp.settings() : AmpSettings.DEFAULT;
	}

	@Override
	protected void init() {
		int x = (width - WIDTH) / 2;
		int y = height / 2 - 2 * ROW;
		addRenderableWidget(Button.builder(power(), b -> {
			send(settings.withOn(!settings.on()));
			b.setMessage(power());
		}).bounds(x, y, WIDTH, BUTTON_H).build());
		addRenderableWidget(new GainSlider(x, y + ROW, "a", () -> settings.gainA(), g -> settings.withGainA(g)));
		addRenderableWidget(new GainSlider(x, y + 2 * ROW, "b", () -> settings.gainB(), g -> settings.withGainB(g)));
		int w = WIDTH / AmpMode.values().length;
		for (AmpMode mode : AmpMode.values()) {
			Button button = Button.builder(text("mode." + mode.id()), b -> modeChosen(mode))
					.bounds(x + mode.ordinal() * w, y + 3 * ROW, w - 2, BUTTON_H)
					.tooltip(Tooltip.create(text("mode." + mode.id() + ".tooltip"))).build();
			button.active = mode != settings.mode();
			addRenderableWidget(button);
		}
	}

	private void modeChosen(AmpMode mode) {
		send(settings.withMode(mode));
		rebuildWidgets();
	}

	private Component power() {
		return text(settings.on() ? "on" : "off");
	}

	private void send(AmpSettings value) {
		settings = value;
		ClientPlayNetworking.send(new AmplifierSettingsPayload(pos, value));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static Component text(String key) {
		return Component.translatable("screen.ravecraft.amplifier." + key);
	}

	/** The gain of one channel, from off through −30 dB to 0 dB, sent when it moves to another step. */
	private final class GainSlider extends AbstractSliderButton {
		private final String channel;
		private final IntFunction<AmpSettings> with;
		private int sent;

		GainSlider(int x, int y, String channel, IntSupplier gain, IntFunction<AmpSettings> with) {
			super(x, y, WIDTH, BUTTON_H, Component.empty(), (gain.getAsInt() - AmpSettings.GAIN_OFF) / (double) STEPS);
			this.channel = channel;
			this.with = with;
			this.sent = gain.getAsInt();
			updateMessage();
		}

		private int gain() {
			return AmpSettings.GAIN_OFF + (int) Math.round(value * STEPS);
		}

		@Override
		protected void updateMessage() {
			int gain = gain();
			Component level = gain <= AmpSettings.GAIN_OFF ? text("gain_off") : Component.literal(gain + " dB");
			setMessage(Component.translatable("screen.ravecraft.amplifier.gain_" + channel, level));
		}

		@Override
		protected void applyValue() {
			if (gain() != sent) {
				sent = gain();
				send(with.apply(sent));
			}
		}

		/** The last step goes again on release, in case the server dropped one while dragging. */
		@Override
		public void onRelease(MouseButtonEvent event) {
			super.onRelease(event);
			send(with.apply(gain()));
		}
	}
}
