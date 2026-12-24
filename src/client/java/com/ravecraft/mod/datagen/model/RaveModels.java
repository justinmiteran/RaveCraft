package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.covered;
import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.tinted;
import static com.ravecraft.mod.datagen.model.Models.BARE;
import static com.ravecraft.mod.datagen.model.Models.OVERLAY;

import com.mojang.math.Transformation;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.WideSpeakerBlock;
import com.ravecraft.mod.client.item.property.HasGrille;
import com.ravecraft.mod.registry.RaveBlocks;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.joml.Vector3f;

/**
 * The rave speakers, written by {@code tools/textures/rave_wall.py}. The main half of a wide one draws it whole; its
 * filler has an empty model that only gives the colour of its particles. Without the grille, the inside is tinted.
 */
final class RaveModels {
	/** Colour of an undyed inside on the icon, lighter than on the block so that its shape shows. */
	private static final int BARE_ICON_COLOR = 0x514E4C;
	/** The suffix of the tinted layer of the icon without its grille. */
	private static final String PAINT = BARE + "_paint";

	/** Moves a wide model, drawn from -1 to 1 block round its main half, to the middle of the item's block, in blocks. */
	private static final Transformation CENTRED = new Transformation(new Vector3f(0.5F, 0, 0), null, null, null);

	private final Models models;
	private final LinkedSpeakerModels speakers;

	RaveModels(Models models) {
		this.models = models;
		speakers = new LinkedSpeakerModels(models);
	}

	/** Writes the blockstates, models and item models of the rave speakers. */
	void generate() {
		wide(RaveBlocks.SUB);
		models.facing(RaveBlocks.MID, PropertyDispatch.initial(LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT)
				.generate(speakers.looks(RaveBlocks.MID)));
		wide(RaveBlocks.HIGH);
		RaveBlocks.all().forEach(this::item);
	}

	private void wide(Block block) {
		BiFunction<Boolean, Boolean, MultiVariant> looks = speakers.looks(block);
		MultiVariant filler = Models.variant(ModelTemplates.PARTICLE_ONLY.createWithSuffix(block, "_filler",
				TextureMapping.particle(TextureMapping.getBlockTexture(block, "_side")), models.generators().modelOutput));
		models.facing(block, PropertyDispatch.initial(
				WideSpeakerBlock.FILLER, LinkedSpeakerBlock.GRILLE, LinkedSpeakerBlock.LIT)
				.generate((fills, grille, lit) -> fills ? filler : looks.apply(grille, lit)));
	}

	/** The item: like the other linked speakers, but its inside is tinted too. */
	private void item(Block block) {
		Item item = block.asItem();
		models.item(item, handAndIcon(
				ItemModelUtils.conditional(block instanceof WideSpeakerBlock ? Optional.of(CENTRED) : Optional.empty(),
						new HasGrille(), tinted(Models.model(block), LinkedSpeakerBlock.DEFAULT_COLOR),
						tinted(Models.model(block, BARE), LinkedSpeakerBlock.BARE_RAVE_COLOR)),
				covered(tinted(models.layeredIcon(item, "", "", OVERLAY), LinkedSpeakerBlock.DEFAULT_COLOR),
						tinted(models.layeredIcon(item, BARE, PAINT, BARE), BARE_ICON_COLOR))));
	}
}
