package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.blockentity.ProcessorBlockEntity;
import com.ravecraft.mod.client.audio.render.ProcessorLevels;
import com.ravecraft.mod.client.screen.widget.AmpPanel;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.mixer.MeterScale;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSends;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.sockets.RearPlan;
import com.ravecraft.mod.network.payload.ProcessorSettingsPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * A system processor's screen: on top, the band of each group of outputs on one pane; under it, a strip per output
 * with the inputs it takes, its gain, cuts and limiter, its meter, its mute and two presets. Each change goes to the
 * server paced, the last one when the screen closes.
 */
public class ProcessorScreen extends PopupScreen implements ProcessorStrip.Host {
	private static final int WIDTH = 292;
	private static final int HEIGHT = 215;
	private static final int TITLE_X = 8;
	private static final int TITLE_Y = 6;
	private static final int BUTTON_SIZE = 15;
	private static final int BUTTON_Y = 3;
	private static final int SOCKETS_X = WIDTH - BUTTON_SIZE - 3;
	private static final int PANE_X = 7;
	private static final int PANE_Y = 19;
	private static final int PANE_W = WIDTH - 2 * PANE_X;
	private static final int PANE_H = 44;
	private static final int STRIPS_Y = 67;
	private static final int STRIP_GAP = 2;
	/** Ticks between two sends, all outputs together: under seven a second, within the server's eight. */
	private static final int SEND_TICKS = 3;
	/** Ticks after a send before the block's value of that output shows again: time for the server to answer. */
	private static final int HOLD_TICKS = 20;

	private final BlockPos pos;
	private final DevicePos device;
	private final ProcessorLevels sound;
	private ProcessorSettings settings;
	private final ProcessorSends sends = new ProcessorSends(SEND_TICKS, HOLD_TICKS);
	/** The preset toggles of each strip, lit while their output matches them. */
	private final List<ProcessorStrip.Presets> presets = new ArrayList<>();
	/** What each output's meter shows: its last peak, falling each tick. */
	private final float[] levels = new float[ProcessorSettings.OUTPUTS];
	private long ticks;
	private int left;
	private int top;

	/**
	 * The screen of the processor at {@code pos}, showing the settings its block entity last received.
	 *
	 * @param pos the processor
	 * @param title the title
	 * @param sound the levels its meters and limiter lights follow
	 */
	public ProcessorScreen(BlockPos pos, Component title, ProcessorLevels sound) {
		super(title);
		this.pos = pos;
		this.device = new DevicePos(pos.getX(), pos.getY(), pos.getZ());
		this.sound = sound;
		this.settings = Minecraft.getInstance().level != null
				&& Minecraft.getInstance().level.getBlockEntity(pos) instanceof ProcessorBlockEntity processor
				? processor.settings() : ProcessorSettings.DEFAULT;
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		addRenderableWidget(SocketsPopup.button(left + SOCKETS_X, top + BUTTON_Y, BUTTON_SIZE,
				() -> openPopup(new SocketsPopup(this, pos, title, RearPlan::processor, this::socketNotes))));
		presets.clear();
		for (int i = 0; i < ProcessorSettings.OUTPUTS; i++) {
			ProcessorStrip.Controls controls = ProcessorStrip.widgets(this, i, stripX(i), top + STRIPS_Y);
			controls.widgets().forEach(this::addRenderableWidget);
			presets.add(controls.presets());
		}
	}

	@Override
	public ProcessorOutput output(int index) {
		return settings.output(index);
	}

	/** Shows the change at once and sends it paced, so that a fast drag never loses its last step. */
	@Override
	public void change(int index, ProcessorOutput value, boolean redraw) {
		settings = settings.with(index, value);
		sends.offer(index, value, ticks).ifPresent(this::post);
		if (redraw) {
			rebuildWidgets();
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (minecraft.level == null || !(minecraft.level.getBlockEntity(pos) instanceof ProcessorBlockEntity block)) {
			onClose();
			return;
		}
		ticks++;
		sends.tick(ticks).ifPresent(this::post);
		for (int i = 0; i < ProcessorSettings.OUTPUTS; i++) {
			levels[i] = Math.max(levels[i] * MeterScale.DECAY, sound.level(device, i));
		}
		resync(block.settings());
	}

	/**
	 * Shows what the block received, for each output nothing waits on (a dropped send, another player), unless the mouse
	 * holds a control: rebuilding would drop it.
	 */
	private void resync(ProcessorSettings server) {
		ProcessorSettings merged = sends.resync(settings, server, ticks);
		if (!merged.equals(settings) && !isDragging()) {
			settings = merged;
			rebuildWidgets();
		}
	}

	private void post(ProcessorSends.Send send) {
		ClientPlayNetworking.send(new ProcessorSettingsPayload(pos, send.output(), send.value()));
	}

	@Override
	public void removed() {
		sends.flush().forEach(this::post);
		super.removed();
	}

	/** An output socket's band and inputs, for its tooltip in the sockets popup; nothing for an input. */
	private List<Component> socketNotes(int socket) {
		for (int i = 0; i < ProcessorSettings.OUTPUTS; i++) {
			if (SocketPlan.PROCESSOR.socket(Port.PROCESSOR_OUT, i, Side.NONE) == socket) {
				return ProcessorText.socketNotes(settings.output(i));
			}
		}
		return List.of();
	}

	private int stripX(int index) {
		return left + PANE_X + index * (ProcessorStrip.W + STRIP_GAP);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SpeakerSprites.WINDOW, left, top, WIDTH, HEIGHT);
		for (int i = 0; i < ProcessorSettings.OUTPUTS; i++) {
			AmpPanel.recessed(graphics, stripX(i), top + STRIPS_Y, ProcessorStrip.W, ProcessorStrip.H);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.text(font, SpeakerSprites.fit(font, title.getString(), SOCKETS_X - TITLE_X - 2), left + TITLE_X,
				top + TITLE_Y, SpeakerSprites.LABEL, false);
		ProcessorCurvePane.draw(graphics, font, new int[] {left + PANE_X, top + PANE_Y, PANE_W, PANE_H}, settings);
		for (int i = 0; i < ProcessorSettings.OUTPUTS; i++) {
			int[] at = {stripX(i), top + STRIPS_Y};
			double reductionDb = sound.reductionDb(device, i);
			presets.get(i).show(settings.output(i));
			ProcessorStripView.draw(graphics, font, at, i, settings.output(i), new ProcessorStripView.Sound(
					ProcessorCurvePane.color(settings, i), levels[i], reductionDb));
			List<Component> tip = ProcessorStripView.ledTooltip(at, mouseX, mouseY, reductionDb);
			if (!tip.isEmpty()) {
				graphics.setComponentTooltipForNextFrame(font, tip, mouseX, mouseY);
			}
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}
}
