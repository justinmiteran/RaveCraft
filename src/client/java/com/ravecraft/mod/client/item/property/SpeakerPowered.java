package com.ravecraft.mod.client.item.property;

import com.mojang.serialization.MapCodec;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.registry.ModDataComponents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Item model condition {@code ravecraft:speaker/powered}: true when the speaker or amplifier item carries powered settings. */
public record SpeakerPowered() implements ConditionalItemModelProperty {
	public static final MapCodec<SpeakerPowered> MAP_CODEC = MapCodec.unit(new SpeakerPowered());
	public static final Identifier ID = RaveCraft.id("speaker/powered");

	/**
	 * Registers the property; called by the client and by datagen (which encodes it). Registering it again binds the
	 * same id to the same codec, which changes nothing.
	 */
	public static void register() {
		ConditionalItemModelProperties.ID_MAPPER.put(ID, MAP_CODEC);
	}

	@Override
	public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed,
			ItemDisplayContext displayContext) {
		AmpSettings amp = stack.get(ModDataComponents.AMP_SETTINGS);
		if (amp != null) {
			return amp.on();
		}
		SpeakerData data = stack.get(ModDataComponents.SPEAKER);
		return data != null && data.settings().powered();
	}

	@Override
	public MapCodec<SpeakerPowered> type() {
		return MAP_CODEC;
	}
}
