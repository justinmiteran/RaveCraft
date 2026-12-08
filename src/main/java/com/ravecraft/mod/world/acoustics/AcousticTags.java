package com.ravecraft.mod.world.acoustics;

import com.ravecraft.mod.RaveCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

/**
 * The tags that map blocks to acoustic materials and fluids to media; datapacks can override them. Not cached:
 * Minecraft interns tag keys.
 */
public final class AcousticTags {
	private AcousticTags() {
	}

	/**
	 * {@code ravecraft:acoustic/<name>}: the blocks made of the material {@code name}.
	 *
	 * @param name the material's name
	 * @return the block tag
	 */
	public static TagKey<Block> material(String name) {
		return TagKey.create(Registries.BLOCK, RaveCraft.id("acoustic/" + name));
	}

	/**
	 * {@code ravecraft:medium/<name>}: the fluids that form the medium {@code name}.
	 *
	 * @param name the medium's name
	 * @return the fluid tag
	 */
	public static TagKey<Fluid> medium(String name) {
		return TagKey.create(Registries.FLUID, RaveCraft.id("medium/" + name));
	}
}
