package com.ravecraft.mod.client.item;

import com.mojang.serialization.MapCodec;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.registry.ModDataComponents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Item model condition {@code ravecraft:speaker/grille}: true when the linked speaker item has its grille. */
public record SpeakerGrille() implements ConditionalItemModelProperty {
	public static final MapCodec<SpeakerGrille> MAP_CODEC = MapCodec.unit(new SpeakerGrille());
	public static final Identifier ID = RaveCraft.id("speaker/grille");
	private static boolean registered;

	/** Registers the property; called by the client and by datagen (which encodes it), safe to call twice. */
	public static synchronized void register() {
		if (!registered) {
			ConditionalItemModelProperties.ID_MAPPER.put(ID, MAP_CODEC);
			registered = true;
		}
	}

	@Override
	public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed,
			ItemDisplayContext displayContext) {
		return stack.getOrDefault(ModDataComponents.GRILLE, true);
	}

	@Override
	public MapCodec<SpeakerGrille> type() {
		return MAP_CODEC;
	}
}
