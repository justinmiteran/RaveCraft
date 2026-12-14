package com.ravecraft.mod.datagen.model;

import static com.ravecraft.mod.datagen.model.ItemModels.handAndIcon;
import static com.ravecraft.mod.datagen.model.ItemModels.plain;
import static com.ravecraft.mod.datagen.model.ItemModels.powered;
import static com.ravecraft.mod.datagen.model.Models.ON;

import com.ravecraft.mod.block.AudioSourceBlock;
import com.ravecraft.mod.block.MediaPlayerBlock;
import com.ravecraft.mod.registry.ModBlocks;
import java.util.Map;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The media player: its screen follows its power and the playback, its back marks the layout, independently, on a hand-made base
 * model ({@code models/block/media_player.json}).
 */
final class MediaPlayerModels {
	private final Models models;

	MediaPlayerModels(Models models) {
		this.models = models;
	}

	/** Writes the media player's blockstate, models and item model. */
	void generate() {
		Block player = ModBlocks.MEDIA_PLAYER;
		Identifier off = Models.model(player);
		FaceModels faces = models.faces(player, off, Map.of(TextureSlot.FRONT, "_front", TextureSlot.BACK, "_back"));
		models.facing(player, PropertyDispatch.initial(AudioSourceBlock.POWERED, AudioSourceBlock.STEREO, MediaPlayerBlock.PLAYING)
				.generate((powered, stereo, playing) -> Models.variant(faces.model(
						TextureSlot.FRONT, screen(powered, playing),
						TextureSlot.BACK, stereo ? "_back" : "_back_mono"))));
		Item item = player.asItem();
		models.item(item, handAndIcon(
				powered(plain(faces.model(TextureSlot.FRONT, "_front_on")), plain(off)),
				powered(plain(models.icon(item, ON)), plain(models.icon(item, "")))));
	}

	/** The screen texture: dark when off, its playing animation while a track plays. */
	private static String screen(boolean powered, boolean playing) {
		if (!powered) {
			return "_front";
		}
		return playing ? "_front_playing" : "_front_on";
	}
}
