package com.ravecraft.mod.datagen.model;

import com.ravecraft.mod.client.item.property.HasGrille;
import com.ravecraft.mod.client.item.property.SpeakerPowered;
import java.util.function.BiConsumer;
import net.minecraft.client.color.item.Dye;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;

/** The item model building blocks the mod's items share. */
final class ItemModels {
	private ItemModels() {
	}

	/**
	 * The 3D model in hand, on the ground and in frames, and a flat icon in the inventory, like the trident.
	 *
	 * @param inHand what shows everywhere but the inventory
	 * @param icon what shows in the inventory
	 * @return the item model
	 */
	static ItemModel.Unbaked handAndIcon(ItemModel.Unbaked inHand, ItemModel.Unbaked icon) {
		return ItemModelUtils.select(new DisplayContext(), inHand, ItemModelUtils.when(ItemDisplayContext.GUI, icon));
	}

	/** {@code on} while the item carries powered settings, {@code off} otherwise. */
	static ItemModel.Unbaked powered(ItemModel.Unbaked on, ItemModel.Unbaked off) {
		return ItemModelUtils.conditional(new SpeakerPowered(), on, off);
	}

	/** {@code withGrille} while the speaker item has its grille, {@code bare} otherwise. */
	static ItemModel.Unbaked covered(ItemModel.Unbaked withGrille, ItemModel.Unbaked bare) {
		return ItemModelUtils.conditional(new HasGrille(), withGrille, bare);
	}

	/** {@code model} as it is. */
	static ItemModel.Unbaked plain(Identifier model) {
		return ItemModelUtils.plainModel(model);
	}

	/**
	 * {@code model} with its tint layer 0 in the item's dye colour, or {@code undyed}, like leather armour. Item tints
	 * are ARGB: without an opaque alpha the undyed item would be invisible.
	 */
	static ItemModel.Unbaked tinted(Identifier model, int undyed) {
		return ItemModelUtils.tintedModel(model, new Dye(ARGB.opaque(undyed)));
	}

	/** A flat icon of one layer, {@code item/<id><suffix>}. */
	static Identifier icon(Item item, String suffix, BiConsumer<Identifier, ModelInstance> modelOutput) {
		return ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(item, suffix),
				TextureMapping.layer0(TextureMapping.getItemTexture(item, suffix)), modelOutput);
	}

	/** A flat icon of two layers, {@code <item><base>} under {@code <item><overlay>}, saved as {@code <item><suffix>}. */
	static Identifier layeredIcon(Item item, String suffix, String base, String overlay,
			BiConsumer<Identifier, ModelInstance> modelOutput) {
		return ModelTemplates.TWO_LAYERED_ITEM.create(ModelLocationUtils.getModelLocation(item, suffix),
				TextureMapping.layered(TextureMapping.getItemTexture(item, base), TextureMapping.getItemTexture(item, overlay)),
				modelOutput);
	}
}
