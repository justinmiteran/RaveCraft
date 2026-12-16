package com.ravecraft.mod.datagen.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * The models of a block whose look changes face by face: one hand-made base model, and generated children that only
 * swap some of its face textures. Each distinct set of textures gets one model, written once and named after the
 * textures it changes ({@code <base><texture>...}); asking for the base's own textures gives the base itself.
 */
final class FaceModels {
	private final Block block;
	private final Identifier base;
	private final Map<TextureSlot, String> baseTextures;
	private final BlockModelGenerators generators;
	private final Set<Identifier> written = new HashSet<>();

	/**
	 * Models derived from {@code base}.
	 *
	 * @param block the block, whose name prefixes the textures ({@code <block><texture>})
	 * @param base the hand-made model
	 * @param baseTextures the textures {@code base} already has, per face, as suffixes of the block's name
	 * @param generators where the models go
	 */
	FaceModels(Block block, Identifier base, Map<TextureSlot, String> baseTextures, BlockModelGenerators generators) {
		this.block = block;
		this.base = base;
		this.baseTextures = Map.copyOf(baseTextures);
		this.generators = generators;
	}

	/**
	 * The base with one face textured {@code <block><texture>}.
	 *
	 * @param slot the face
	 * @param texture the texture's suffix
	 * @return the model
	 */
	Identifier model(TextureSlot slot, String texture) {
		return model(Map.of(slot, texture));
	}

	/**
	 * The base with two faces textured {@code <block><texture>}.
	 *
	 * @param slot1 the first face
	 * @param texture1 its texture's suffix
	 * @param slot2 the second face
	 * @param texture2 its texture's suffix
	 * @return the model
	 */
	Identifier model(TextureSlot slot1, String texture1, TextureSlot slot2, String texture2) {
		Map<TextureSlot, String> textures = new LinkedHashMap<>();
		textures.put(slot1, texture1);
		textures.put(slot2, texture2);
		return model(textures);
	}

	/** The base with the faces of {@code textures} retextured, written on first use; the base if none changes. */
	private Identifier model(Map<TextureSlot, String> textures) {
		StringBuilder suffix = new StringBuilder();
		TextureMapping mapping = new TextureMapping();
		List<TextureSlot> changed = new ArrayList<>();
		textures.forEach((slot, texture) -> {
			if (!texture.equals(baseTextures.get(slot))) {
				suffix.append(texture);
				mapping.put(slot, TextureMapping.getBlockTexture(block, texture));
				changed.add(slot);
			}
		});
		if (changed.isEmpty()) {
			return base;
		}
		Identifier id = base.withSuffix(suffix.toString());
		if (written.add(id)) {
			new ModelTemplate(Optional.of(base), Optional.empty(), changed.toArray(TextureSlot[]::new))
					.create(id, mapping, generators.modelOutput);
		}
		return id;
	}
}
