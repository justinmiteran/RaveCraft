package com.ravecraft.mod.client.screen;

import com.ravecraft.mod.client.screen.widget.MixerToggle;
import com.ravecraft.mod.core.mixer.Scene;
import com.ravecraft.mod.core.mixer.Scenes;
import com.ravecraft.mod.network.payload.MixerScenePayload.Action;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The page of the table's scenes: its memories, and what to do with the one chosen. */
final class ScenesPage implements DigitalPage {
	private static final int X = 6;
	private static final int W = 102;
	private static final int PITCH_X = 104;
	private static final int PER_ROW = 4;
	private static final int MEMORIES_Y = 20;
	private static final int MEMORY_H = 36;
	private static final int PITCH_Y = 38;
	private static final int ACTIONS_Y = 100;
	private static final int ACTION_H = 18;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int FREE = 0xFF5A5A60;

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

	private ScreenTile memory(int memory, int x, int y) {
		Scenes.Label label = table.scenes().get(memory);
		ScreenTile.Look look = new ScreenTile.Look(Component.literal(Integer.toString(memory + 1)), VoieStrip.COPPER, false,
				words(memory, label), label.filled() ? WHITE : FREE);
		return new ScreenTile(new ScreenRectangle(x, y, W, MEMORY_H), look, memory == view.memory(),
				Tooltip.create(tip(memory, label)), () -> {
					view.choose(memory);
					rebuild.run();
				});
	}

	private static Component words(int memory, Scenes.Label label) {
		if (!label.filled()) {
			return MixerText.text("scene.free");
		}
		return label.name().isEmpty() ? MixerText.text("scene", memory + 1) : Component.literal(label.name());
	}

	private static Component tip(int memory, Scenes.Label label) {
		Component detail = label.filled() ? Component.literal(label.name()) : MixerText.text("scene.empty");
		Component number = MixerText.text("scene", memory + 1);
		return detail.getString().isEmpty() ? number : number.copy().append("\n").append(detail);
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
		Component text = MixerText.text(key);
		Tooltip tip = Tooltip.create(MixerText.text(key + ".hint"));
		MixerToggle save = new MixerToggle(x + PITCH_X, y, W, new MixerToggle.Look(text, text, VoieStrip.RED, in -> tip),
				view.replacing(), in -> {
					save(chosen.filled());
					rebuild.run();
				});
		save.setHeight(ACTION_H);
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
		sink.accept(Button.builder(CommonComponents.GUI_OK, b -> rename()).bounds(x + 2 * PITCH_X, y, W, ACTION_H).build());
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
}
