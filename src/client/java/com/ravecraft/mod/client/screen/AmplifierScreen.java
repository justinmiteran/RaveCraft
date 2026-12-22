package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.client.audio.render.AmpLevels;
import com.ravecraft.mod.client.screen.widget.AmpFader;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.IconButton;
import com.ravecraft.mod.client.screen.widget.ModeSwitch;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.ChannelLoad;
import com.ravecraft.mod.core.amp.GainScale;
import com.ravecraft.mod.core.amp.LoadState;
import com.ravecraft.mod.core.controls.SendPacer;
import com.ravecraft.mod.core.mixer.MeterScale;
import com.ravecraft.mod.core.sockets.RearPlan;
import com.ravecraft.mod.network.payload.AmplifierSettingsPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An amplifier's screen, drawn like the player's: a fader and a level meter per channel in a recessed panel, and
 * on the right the routing of the current mode above a three-position switch. Under the faders, each channel's load
 * gauge; the power button blinks while a channel is in protection. Each change goes to the server at once.
 */
public class AmplifierScreen extends PopupScreen {
	private static final String KEY = "screen.ravecraft.amplifier.";
	private static final int WIDTH = 176;
	private static final int HEIGHT = 144;
	private static final int TITLE_X = 8;
	private static final int TITLE_Y = 6;
	private static final int POWER_X = 158;
	private static final int POWER_Y = 3;
	private static final int POWER_SIZE = 15;
	private static final int SOCKETS_X = POWER_X - POWER_SIZE - 2;
	private static final int STRIPS_X = 7;
	private static final int STRIPS_Y = 19;
	private static final int STRIPS_W = 92;
	private static final int STRIPS_H = 118;
	private static final int GAUGE_Y = 115;
	private static final long BLINK_MS = 400;
	/** Ticks between two sends: four a second, under the eight the server allows. */
	private static final int SEND_TICKS = 5;
	private static final int STRIP_X = 14;
	private static final int STRIP_Y = 23;
	private static final int COLUMN_X = 103;
	private static final int COLUMN_W = 66;
	private static final int MODE_LABEL_Y = 22;
	private static final int ROUTING_Y = 32;
	private static final int ROUTING_H = 30;
	private static final int SWITCH_Y = 66;
	private static final int SWITCH_H = 34;
	private static final int MODE_NAME_Y = 104;

	private final BlockPos pos;
	private final AmpLevels music;
	/** What each channel's meter shows of the music: its last peak, falling each tick. */
	private final float[] levels = new float[2];
	private AmpSettings settings;
	private final SendPacer<AmpSettings> pacer = new SendPacer<>(SEND_TICKS);
	private long ticks;
	private IconButton power;
	private final AmpFader[] faders = new AmpFader[2];
	private int left;
	private int top;

	/**
	 * The screen of the amplifier at {@code pos}, showing the settings its block entity last received.
	 *
	 * @param pos the amplifier
	 * @param title the title
	 * @param music the levels the meters follow
	 */
	public AmplifierScreen(BlockPos pos, Component title, AmpLevels music) {
		super(title);
		this.pos = pos;
		this.music = music;
		this.settings = Minecraft.getInstance().level != null
				&& Minecraft.getInstance().level.getBlockEntity(pos) instanceof AmplifierBlockEntity amp
				? amp.settings() : AmpSettings.DEFAULT;
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		power = addRenderableWidget(new IconButton(left + POWER_X, top + POWER_Y, POWER_SIZE, powerIcon(),
				text(power()), this::togglePower));
		addRenderableWidget(SocketsPopup.button(left + SOCKETS_X, top + POWER_Y, POWER_SIZE,
				() -> openPopup(new SocketsPopup(this, pos, title, RearPlan::amp))));
		for (int channel = 0; channel < 2; channel++) {
			int ch = channel;
			int gain = ch == 0 ? settings.gainA() : settings.gainB();
			faders[ch] = addRenderableWidget(new AmpFader(left + STRIP_X + ch * AmpPanel.CHANNEL_W,
					top + STRIP_Y + AmpPanel.FADER_DY, AmpPanel.FADER_H, gain,
					g -> Component.translatable(KEY + "gain_" + (ch == 0 ? "a" : "b"), gainText(g)),
					g -> send(ch == 0 ? settings.withGainA(g) : settings.withGainB(g))));
		}
		addRenderableWidget(new ModeSwitch(left + COLUMN_X + (COLUMN_W - ModeSwitch.WIDTH) / 2, top + SWITCH_Y + 3,
				settings.mode(), mode -> text("mode." + mode.id()), mode -> text("mode." + mode.id() + ".tooltip"),
				mode -> send(settings.withMode(mode))));
	}

	@Override
	public void tick() {
		super.tick();
		pacer.tick(++ticks).ifPresent(this::post);
		for (int channel = 0; channel < levels.length; channel++) {
			levels[channel] = Math.max(levels[channel] * MeterScale.DECAY, level(channel));
		}
	}

	/** The level of the music a channel amplifies, read on the first speaker of its chain. */
	private float level(int channel) {
		return minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof AmplifierBlockEntity amp
				? amp.fedBy(channel).map(music::level).orElse(0f) : 0;
	}

	private void togglePower() {
		send(settings.withOn(!settings.on()));
		rebuildWidgets();
	}

	private String power() {
		return settings.on() ? "power.off" : "power.on";
	}

	private Identifier powerIcon() {
		return settings.on() ? SpeakerSprites.POWER_ON : SpeakerSprites.POWER_OFF;
	}

	/** The load of a channel, as the amplifier's block entity last received it. */
	private ChannelLoad load(int channel) {
		return minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof AmplifierBlockEntity amp
				? amp.load(channel) : ChannelLoad.NONE;
	}

	/**
	 * Under each channel's gain, a warning mark once the channel tripped, named on hover; bridged, only A's. A hovered
	 * fader shows its gain and its channel's load.
	 */
	private void gauges(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int channels = settings.mode() == AmpMode.BRIDGED ? 1 : 2;
		for (int ch = 0; ch < channels; ch++) {
			int x = left + STRIP_X + ch * AmpPanel.CHANNEL_W + AmpPanel.GAIN_CENTRE - SpeakerSprites.ICON / 2;
			int y = top + GAUGE_Y;
			boolean over = mouseX >= x && mouseX < x + SpeakerSprites.ICON
					&& mouseY >= y && mouseY < y + SpeakerSprites.ICON;
			if (AmpPanel.protection(graphics, x, y, load(ch)) && over) {
				graphics.setComponentTooltipForNextFrame(font,
						List.of(Component.translatable("screen.ravecraft.amplifier.protection")), mouseX, mouseY);
			}
		}
		faderTooltips(graphics, mouseX, mouseY);
		boolean dark = load(0).state() == LoadState.PROTECTED || load(1).state() == LoadState.PROTECTED
				? Util.getMillis() / BLINK_MS % 2 == 0 : !settings.on();
		power.show(dark ? SpeakerSprites.POWER_OFF : SpeakerSprites.POWER_ON, text(power()));
	}

	/** A hovered fader's gain and its channel's load. */
	private void faderTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		for (int ch = 0; ch < faders.length; ch++) {
			if (faders[ch] != null && faders[ch].isHovered()) {
				List<Component> lines = new ArrayList<>(List.of(faders[ch].getMessage()));
				lines.addAll(AmpPanel.loadLine(load(ch)));
				graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
			}
		}
	}

	/** Shows {@code value} at once and sends it paced, so that a fast drag never loses its last step to the rate limit. */
	private void send(AmpSettings value) {
		settings = value;
		pacer.offer(value, ticks).ifPresent(this::post);
	}

	private void post(AmpSettings value) {
		ClientPlayNetworking.send(new AmplifierSettingsPayload(pos, value));
	}

	@Override
	public void removed() {
		pacer.flush().ifPresent(this::post);
		super.removed();
	}

	/** Whether a signal reaches an output channel: the amplifier is on and its block shows a signal on the input. */
	private boolean fed(int channel) {
		BlockState state = minecraft.level == null ? null : minecraft.level.getBlockState(pos);
		if (!settings.on() || state == null || !state.hasProperty(AmplifierBlock.LED_A)) {
			return false;
		}
		return GainScale.fed(settings.mode(), channel, state.getValue(AmplifierBlock.LED_A).light().sounds(),
				state.getValue(AmplifierBlock.LED_B).light().sounds());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.WINDOW, left, top, WIDTH, HEIGHT);
		AmpPanel.recessed(graphics, left + STRIPS_X, top + STRIPS_Y, STRIPS_W, STRIPS_H);
		AmpPanel.recessed(graphics, left + COLUMN_X, top + ROUTING_Y, COLUMN_W, ROUTING_H);
		AmpPanel.recessed(graphics, left + COLUMN_X, top + SWITCH_Y, COLUMN_W, SWITCH_H);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.text(font, SpeakerSprites.fit(font, title.getString(), SOCKETS_X - TITLE_X - 2), left + TITLE_X,
				top + TITLE_Y, SpeakerSprites.LABEL, false);
		graphics.text(font, text("mode"), left + COLUMN_X + 1, top + MODE_LABEL_Y, SpeakerSprites.LABEL, false);
		for (int channel = 0; channel < 2; channel++) {
			int gain = channel == 0 ? settings.gainA() : settings.gainB();
			AmpPanel.channel(graphics, font, left + STRIP_X + channel * AmpPanel.CHANNEL_W, top + STRIP_Y,
					new AmpPanel.Strip(channel, fed(channel), gain, gainText(gain), load(channel), levels[channel]));
		}
		gauges(graphics, mouseX, mouseY);
		AmpPanel.routing(graphics, font, left + COLUMN_X + (COLUMN_W - AmpPanel.ROUTING_W) / 2, top + ROUTING_Y + 3,
				settings.mode());
		Component name = text("mode." + settings.mode().id());
		graphics.text(font, name, left + COLUMN_X + (COLUMN_W - font.width(name)) / 2, top + MODE_NAME_Y,
				SpeakerSprites.LABEL, false);
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}

	private static Component gainText(int gain) {
		return gain <= AmpSettings.GAIN_OFF ? text("gain_off") : Component.literal(gain + " dB");
	}

	private static Component text(String key) {
		return Component.translatable(KEY + key);
	}
}
