package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.client.screen.widget.SpeakerSprites;
import com.ravecraft.mod.core.mixer.Scene;
import com.ravecraft.mod.core.mixer.Scenes;
import com.ravecraft.mod.network.payload.MixerScenePayload.Action;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The page of the table's scenes: its memories, and what to do with the one chosen. */
final class ScenesPage implements DigitalPage {
	private static final int X = 4;
	private static final int TITLE_Y = 4;
	private static final int W = 71;
	private static final int PITCH_X = 72;
	private static final int PER_ROW = 4;
	private static final int MEMORIES_Y = 16;
	private static final int MEMORY_H = 21;
	private static final int PITCH_Y = 23;
	/** What a memory's text leaves free in its button. */
	private static final int MARGIN = 6;
	private static final int ACTIONS_Y = 74;
	private static final int ACTION_H = 15;

	private final MixerTable table;
	private final ScenesView view;
	private final Runnable rebuild;
	private @Nullable EditBox name;

	/** The page of the table; {@code rebuild} makes the screen's controls again. */
	ScenesPage(MixerTable table, ScenesView view, Runnable rebuild) {
		this.table = table;
		this.view = view;
		this.rebuild = rebuild;
	}

	@Override
	public void add(Consumer<AbstractWidget> sink, int x, int y) {
		for (int memory = 0; memory < Scenes.COUNT; memory++) {
			sink.accept(memory(memory, x + X + memory % PER_ROW * PITCH_X, y + MEMORIES_Y + memory / PER_ROW * PITCH_Y));
		}
		Scenes.Label chosen = table.scenes().get(view.memory());
		if (view.typed() != null && chosen.filled()) {
			addName(sink, x + X, y + ACTIONS_Y);
		} else {
			addActions(sink, chosen, x + X, y + ACTIONS_Y);
		}
	}

	private MixerToggle memory(int memory, int x, int y) {
		Scenes.Label label = table.scenes().get(memory);
		Component text = Component.literal(
				SpeakerSprites.fit(Minecraft.getInstance().font, words(memory, label), W - MARGIN));
		MixerToggle button = toggle(text, VoieStrip.COPPER, tip(memory, label), memory == view.memory(),
				() -> view.choose(memory));
		button.setRectangle(W, MEMORY_H, x, y);
		return button;
	}

	private static String words(int memory, Scenes.Label label) {
		if (!label.filled()) {
			return memory + 1 + " -";
		}
		return label.name().isEmpty() ? MixerText.text("scene", memory + 1).getString() : memory + 1 + " " + label.name();
	}

	private static Component tip(int memory, Scenes.Label label) {
		Component detail = label.filled() ? Component.literal(label.name()) : MixerText.text("scene.empty");
		Component number = MixerText.text("scene", memory + 1);
		return detail.getString().isEmpty() ? number : number.copy().append("\n").append(detail);
	}

	/** A button that makes the page again once pressed. */
	private MixerToggle toggle(Component text, int color, Component tip, boolean on, Runnable press) {
		Tooltip tooltip = Tooltip.create(tip);
		return new MixerToggle(0, 0, W, new MixerToggle.Look(text, text, color, in -> tooltip), on, in -> {
			press.run();
			rebuild.run();
		});
	}

	/** Adds the buttons that recall, save and rename; only the save works on an empty memory. */
	private void addActions(Consumer<AbstractWidget> sink, Scenes.Label chosen, int x, int y) {
		Button recall = button("scene.recall", x, y, () -> {
			view.cancel();
			table.scene(Action.RECALL, view.memory(), "");
		});
		recall.setTooltip(Tooltip.create(MixerText.text("scene.recall.hint")));
		recall.active = chosen.filled();
		sink.accept(recall);
		String key = view.replacing() ? "scene.replace" : "scene.save";
		MixerToggle save = toggle(MixerText.text(key), VoieStrip.RED, MixerText.text(key + ".hint"), view.replacing(),
				() -> save(chosen.filled()));
		save.setRectangle(W, ACTION_H, x + PITCH_X, y);
		sink.accept(save);
		Button rename = button("scene.rename", x + 2 * PITCH_X, y, () -> {
			view.cancel();
			view.type(chosen.name());
		});
		rename.active = chosen.filled();
		sink.accept(rename);
	}

	private Button button(String key, int x, int y, Runnable press) {
		return Button.builder(MixerText.text(key), b -> {
			press.run();
			rebuild.run();
		}).bounds(x, y, W, ACTION_H).build();
	}

	/** Saves the table; over a scene, only on the second press. */
	private void save(boolean filled) {
		if (filled && !view.replacing()) {
			view.askToReplace();
			return;
		}
		view.cancel();
		table.scene(Action.SAVE, view.memory(), "");
	}

	/** Adds the text box of the new name, in place of the buttons, and the one that ends it, as Enter does. */
	private void addName(Consumer<AbstractWidget> sink, int x, int y) {
		name = new EditBox(Minecraft.getInstance().font, x, y, 2 * PITCH_X - 1, ACTION_H, MixerText.text("scene.rename")) {
			@Override
			public boolean keyPressed(KeyEvent event) {
				if (event.isConfirmation()) {
					rename();
					return true;
				}
				return super.keyPressed(event);
			}
		};
		name.setMaxLength(Scene.MAX_NAME);
		name.setValue(view.typed());
		name.setResponder(view::type);
		sink.accept(name);
		sink.accept(Button.builder(Component.literal("OK"), b -> rename()).bounds(x + 2 * PITCH_X, y, W, ACTION_H).build());
	}

	private void rename() {
		String typed = view.typed();
		if (typed != null) {
			view.cancel();
			table.scene(Action.RENAME, view.memory(), typed);
			rebuild.run();
		}
	}

	@Override
	public @Nullable AbstractWidget focus() {
		return name;
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		graphics.text(font, MixerText.text("layer.scenes"), x + X, y + TITLE_Y, VoieStrip.STEEL, false);
	}
}
