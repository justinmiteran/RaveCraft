package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.covered;
import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.plain;
import static com.ravecraft.mod.datagen.model.ItemModels.tinted;
import static com.ravecraft.mod.datagen.model.Models.BARE;
import static com.ravecraft.mod.datagen.model.Models.OVERLAY;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.TowerSpeakerBlock;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The speakers the media player drives: the PA tops and subs, and the home speakers. Each has a model with its
 * grille ({@code <id>}) and one without ({@code <id>_bare}), written by {@code tools/textures}; its LED lights a
 * retextured copy. The inventory shows a flat icon: the grille tinted under its overlay, or the bare front.
 */
final class LinkedSpeakerModels {
	private final Models models;

	LinkedSpeakerModels(Models models) {
		this.models = models;
	}

	/** Writes the blockstates, models and item models of the linked speakers. */
	void generate() {
		ModBlocks.paSpeakers().forEach(this::paSpeaker);
		for (HomeSpeakerWood wood : HomeSpeakerWood.values()) {
			for (SpeakerKind kind : HomeSpeakerWood.homeKinds()) {
				homeSpeaker(HomeSpeakerBlocks.of(kind, wood), kind, wood);
			}
		}
	}

	/** A PA speaker, in one block. */
	void paSpeaker(Block block) {
		models.facing(block, PropertyDispatch.initial(LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT)
				.generate(looks(block)));
		item(block, LinkedSpeakerBlock.DEFAULT_COLOR);
	}

	/** The looks of a speaker whose LED is on its back: with its grille or not, then lit or not. */
	BiFunction<Boolean, Boolean, MultiVariant> looks(Block block) {
		Map<TextureSlot, String> back = Map.of(TextureSlot.BACK, "_back");
		FaceModels withGrille = models.faces(block, Models.model(block), back);
		FaceModels bare = models.faces(block, Models.model(block, BARE), back);
		return (grille, lit) -> Models.variant((grille ? withGrille : bare)
				.model(TextureSlot.BACK, lit ? "_back_on" : "_back"));
	}

	/**
	 * A home speaker: its LED has no model of its own, but a glowing wood's bare front flickers while lit. A tower
	 * draws itself whole from its lower half; its upper half shows the empty top model.
	 */
	private void homeSpeaker(Block block, SpeakerKind kind, HomeSpeakerWood wood) {
		MultiVariant covered = Models.variant(Models.model(block));
		MultiVariant bare = Models.variant(Models.model(block, BARE));
		MultiVariant bareLit = wood.glows()
				? Models.variant(models.withFaceOn(block, Models.model(block, BARE), TextureSlot.FRONT)) : bare;
		if (kind == SpeakerKind.TOWER) {
			MultiVariant top = Models.variant(Models.model(block, "_top"));
			models.facing(block, PropertyDispatch.initial(
					TowerSpeakerBlock.HALF, LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT)
					.generate((half, grille, lit) -> half == DoubleBlockHalf.UPPER ? top : look(grille, lit,
							covered, bare, bareLit)));
		} else {
			models.facing(block, PropertyDispatch.initial(LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT)
					.generate((grille, lit) -> look(grille, lit, covered, bare, bareLit)));
		}
		item(block, wood.grilleColor());
	}

	/** The grille hides the front; without it, the front is lit or not. */
	private static MultiVariant look(boolean grille, boolean lit, MultiVariant covered, MultiVariant bare,
			MultiVariant bareLit) {
		if (grille) {
			return covered;
		}
		return lit ? bareLit : bare;
	}

	/** The item: the 3D model in hand and a flat icon in the inventory, each with or without its grille. */
	void item(Block block, int undyedGrille) {
		Item item = block.asItem();
		models.item(item, handAndIcon(
				covered(tinted(Models.model(block), undyedGrille), plain(Models.model(block, BARE))),
				covered(tinted(models.layeredIcon(item, "", "", OVERLAY), undyedGrille),
						plain(models.icon(item, BARE)))));
	}
}
