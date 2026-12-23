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
import com.ravecraft.mod.core.amp.AmpModel;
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
import java.util.Locale;
import java.util.stream.IntStream;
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
 * on the right, for each pair of channels, the routing of its mode above a three-position switch. The window grows
 * with the model's channels; with two pairs, they stack in one column and name their mode in the switch's tooltip
 * ({@link AmpLayout}). Under the faders, each channel's load
 * gauge; the power button blinks while a channel is in protection. Each change goes to the server at once.
 */
public class AmplifierScreen extends PopupScreen {
	private static final String KEY = "screen.ravecraft.amplifier.";
	private static final int HEIGHT = 144;
	private static final int TITLE_X = 8;
	private static final int TITLE_Y = 6;
	private static final int POWER_Y = 3;
	private static final int STRIPS_X = 7;
	private static final int STRIPS_Y = 19;
	private static final int STRIPS_H = 118;
	private static final int GAUGE_Y = 115;
	private static final long BLINK_MS = 400;
	/** Ticks between two sends: four a second, under the eight the server allows. */
	private static final int SEND_TICKS = 5;
	private static final int STRIP_X = 14;
	private static final int STRIP_Y = 23;
	private static final int MODE_LABEL_Y = 22;
	private static final int ROUTING_Y = 32;
	private static final int ROUTING_H = 30;
	private static final int SWITCH_Y = 66;
	private static final int SWITCH_H = 34;
	private static final int MODE_NAME_Y = 104;
	/** In a stacked pair's panel: the routing's top, then the switch's. */
	private static final int PAIR_ROUTING_DY = 4;
	private static final int PAIR_SWITCH_DY = 30;

	private final BlockPos pos;
	private final AmpLevels music;
	private final AmpModel model;
	private final AmpLayout layout;
	/** What each channel's meter shows of the music: its last peak, falling each tick. */
	private final float[] levels;
	private AmpSettings settings;
	private final SendPacer<AmpSettings> pacer = new SendPacer<>(SEND_TICKS);
	private long ticks;
	private IconButton power;
	private final AmpFader[] faders;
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
		AmplifierBlockEntity amp = Minecraft.getInstance().level != null
				&& Minecraft.getInstance().level.getBlockEntity(pos) instanceof AmplifierBlockEntity found ? found : null;
		this.settings = amp == null ? AmpSettings.DEFAULT : amp.settings();
		this.model = amp == null ? AmpModel.COMPACT : amp.model();
		this.layout = new AmpLayout(model, STRIPS_X);
		this.levels = new float[model.channels()];
		this.faders = new AmpFader[model.channels()];
	}

	@Override
	protected void init() {
		left = (width - layout.windowWidth()) / 2;
		top = (height - HEIGHT) / 2;
		power = addRenderableWidget(new IconButton(left + layout.powerX(), top + POWER_Y, AmpLayout.POWER_SIZE,
				powerIcon(), text(power()), this::togglePower));
		addRenderableWidget(SocketsPopup.button(left + layout.socketsX(), top + POWER_Y, AmpLayout.POWER_SIZE,
				() -> openPopup(new SocketsPopup(this, pos, title, () -> RearPlan.amp(model)))));
		for (int channel = 0; channel < model.channels(); channel++) {
			int ch = channel;
			String key = KEY + "gain_" + AmpPanel.letter(ch).toLowerCase(Locale.ROOT);
			faders[ch] = addRenderableWidget(new AmpFader(left + STRIP_X + ch * layout.channelW(),
					top + STRIP_Y + AmpPanel.FADER_DY, AmpPanel.FADER_H, settings.gain(ch),
					g -> Component.translatable(key, gainText(g)), g -> send(settings.withGain(ch, g))));
		}
		for (int pair = 0; pair < model.pairs(); pair++) {
			int p = pair;
			int y = layout.stacked() ? layout.pairY(p, STRIPS_Y, STRIPS_H) + PAIR_SWITCH_DY : SWITCH_Y + 3;
			addRenderableWidget(new ModeSwitch(left + layout.columnX(p) + (AmpLayout.COLUMN_W - ModeSwitch.WIDTH) / 2,
					top + y, settings.mode(p), mode -> text("mode." + mode.id()), mode -> modeTooltip(mode, p),
					mode -> send(settings.withMode(p, mode))));
		}
	}

	/** What a pair's mode does, with its letters; a stacked pair, which shows no mode name, names it first. */
	private Component modeTooltip(AmpMode mode, int pair) {
		Component does = Component.translatable(KEY + "mode." + mode.id() + ".tooltip", AmpPanel.letter(2 * pair),
				AmpPanel.letter(2 * pair + 1));
		return layout.stacked() ? text("mode." + mode.id()).copy().append("\n").append(does) : does;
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
		return settings.on() ? "on" : "off";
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
	 * Under each channel's gain, a warning mark once the channel tripped, named on hover; a bridged pair shows only its
	 * first channel's. A hovered fader shows its gain and its channel's load.
	 */
	private void gauges(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		for (int ch = 0; ch < model.channels(); ch++) {
			if (ch % 2 == 1 && settings.mode(ch / 2) == AmpMode.BRIDGED) {
				continue;
			}
			int x = left + STRIP_X + ch * layout.channelW() + AmpPanel.GAIN_CENTRE - SpeakerSprites.ICON / 2;
			int y = top + GAUGE_Y;
			boolean over = mouseX >= x && mouseX < x + SpeakerSprites.ICON
					&& mouseY >= y && mouseY < y + SpeakerSprites.ICON;
			if (AmpPanel.protection(graphics, x, y, load(ch)) && over) {
				graphics.setComponentTooltipForNextFrame(font,
						List.of(Component.translatable("screen.ravecraft.amplifier.protection")), mouseX, mouseY);
			}
		}
		faderTooltips(graphics, mouseX, mouseY);
		boolean protectedChannel = IntStream.range(0, model.channels())
				.anyMatch(ch -> load(ch).state() == LoadState.PROTECTED);
		boolean dark = protectedChannel ? Util.getMillis() / BLINK_MS % 2 == 0 : !settings.on();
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

	/** Whether a signal reaches an output channel: the amplifier is on and its block shows a signal on its pair's inputs. */
	private boolean fed(int channel) {
		BlockState state = minecraft.level == null ? null : minecraft.level.getBlockState(pos);
		if (!settings.on() || state == null) {
			return false;
		}
		int first = channel - channel % 2;
		return GainScale.fed(settings.mode(channel / 2), channel % 2, AmplifierBlock.led(state, first).light().sounds(),
				AmplifierBlock.led(state, first + 1).light().sounds());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.WINDOW, left, top, layout.windowWidth(), HEIGHT);
		AmpPanel.recessed(graphics, left + STRIPS_X, top + STRIPS_Y, layout.stripsWidth(), STRIPS_H);
		for (int pair = 0; pair < model.pairs(); pair++) {
			int x = left + layout.columnX(pair);
			if (layout.stacked()) {
				AmpPanel.recessed(graphics, x, top + layout.pairY(pair, STRIPS_Y, STRIPS_H), AmpLayout.COLUMN_W,
						layout.pairH(STRIPS_H));
			} else {
				AmpPanel.recessed(graphics, x, top + ROUTING_Y, AmpLayout.COLUMN_W, ROUTING_H);
				AmpPanel.recessed(graphics, x, top + SWITCH_Y, AmpLayout.COLUMN_W, SWITCH_H);
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.text(font, SpeakerSprites.fit(font, title.getString(), layout.socketsX() - TITLE_X - 2), left + TITLE_X,
				top + TITLE_Y, SpeakerSprites.LABEL, false);
		for (int channel = 0; channel < model.channels(); channel++) {
			int gain = settings.gain(channel);
			AmpPanel.channel(graphics, font, left + STRIP_X + channel * layout.channelW(), top + STRIP_Y,
					new AmpPanel.Strip(channel, fed(channel), gain, gainText(gain), load(channel), levels[channel]));
		}
		gauges(graphics, mouseX, mouseY);
		for (int pair = 0; pair < model.pairs(); pair++) {
			modeColumn(graphics, pair);
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}

	/** A pair's mode label, its routing and its mode's name; a stacked pair only shows its routing. */
	private void modeColumn(GuiGraphicsExtractor graphics, int pair) {
		int x = left + layout.columnX(pair);
		int routingX = x + (AmpLayout.COLUMN_W - AmpPanel.ROUTING_W) / 2;
		if (layout.stacked()) {
			AmpPanel.routing(graphics, font, routingX, top + layout.pairY(pair, STRIPS_Y, STRIPS_H) + PAIR_ROUTING_DY,
					settings.mode(pair), pair);
			return;
		}
		graphics.text(font, text("mode"), x + 1, top + MODE_LABEL_Y, SpeakerSprites.LABEL, false);
		AmpPanel.routing(graphics, font, routingX, top + ROUTING_Y + 3,
				settings.mode(pair), pair);
		Component name = text("mode." + settings.mode(pair).id());
		graphics.text(font, name, x + (AmpLayout.COLUMN_W - font.width(name)) / 2, top + MODE_NAME_Y, SpeakerSprites.LABEL, false);
	}

	private static Component gainText(int gain) {
		return gain <= AmpSettings.GAIN_OFF ? text("gain_off") : Component.literal(gain + " dB");
	}

	private static Component text(String key) {
		return Component.translatable(KEY + key);
	}
}
