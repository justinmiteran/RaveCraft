package com.ravecraft.mod.gametest;

import com.ravecraft.mod.world.gen.ModWorldgen;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Where the ores and shale generate. */
public class MaterialsWorldgenGameTest {
	@GameTest
	public void overworldBiomesHaveOres(GameTestHelper h) {
		for (ResourceKey<Biome> biome : List.of(Biomes.PLAINS, Biomes.DESERT)) {
			for (ResourceKey<PlacedFeature> ore : List.of(ModWorldgen.PLACED_SHALE, ModWorldgen.PLACED_OIL_SHALE,
					ModWorldgen.PLACED_NEODYMIUM)) {
				h.assertTrue(hasOre(h, biome, ore), biome.identifier() + " has " + ore.identifier());
			}
		}
		h.succeed();
	}

	@GameTest
	public void extraShaleOnlyInDryBiomes(GameTestHelper h) {
		h.assertTrue(hasOre(h, Biomes.DESERT, ModWorldgen.PLACED_OIL_SHALE_EXTRA), "desert has extra oil shale");
		h.assertTrue(hasOre(h, Biomes.BADLANDS, ModWorldgen.PLACED_OIL_SHALE_EXTRA), "badlands has extra oil shale");
		h.assertFalse(hasOre(h, Biomes.PLAINS, ModWorldgen.PLACED_OIL_SHALE_EXTRA), "plains has no extra oil shale");
		h.succeed();
	}

	@GameTest
	public void noOresOutsideOverworld(GameTestHelper h) {
		for (ResourceKey<Biome> biome : List.of(Biomes.NETHER_WASTES, Biomes.THE_END)) {
			for (ResourceKey<PlacedFeature> ore : List.of(ModWorldgen.PLACED_SHALE, ModWorldgen.PLACED_OIL_SHALE,
					ModWorldgen.PLACED_OIL_SHALE_EXTRA, ModWorldgen.PLACED_NEODYMIUM)) {
				h.assertFalse(hasOre(h, biome, ore), biome.identifier() + " has no " + ore.identifier());
			}
		}
		h.succeed();
	}

	@GameTest
	public void oilShaleRunsAfterShale(GameTestHelper h) {
		for (ResourceKey<Biome> biome : List.of(Biomes.PLAINS, Biomes.DESERT)) {
			List<Holder<PlacedFeature>> ores = ores(h, biome);
			int shale = indexOf(ores, ModWorldgen.PLACED_SHALE);
			h.assertTrue(shale >= 0 && shale < indexOf(ores, ModWorldgen.PLACED_OIL_SHALE),
					biome.identifier() + ": shale pockets placed before the oil shale veins");
		}
		h.succeed();
	}

	private static List<Holder<PlacedFeature>> ores(GameTestHelper h, ResourceKey<Biome> biome) {
		List<HolderSet<PlacedFeature>> steps = h.getLevel().registryAccess().lookupOrThrow(Registries.BIOME)
				.getOrThrow(biome).value().getGenerationSettings().features();
		int step = GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
		return steps.size() > step ? steps.get(step).stream().toList() : List.of();
	}

	private static int indexOf(List<Holder<PlacedFeature>> features, ResourceKey<PlacedFeature> key) {
		for (int i = 0; i < features.size(); i++) {
			if (features.get(i).is(key)) {
				return i;
			}
		}
		return -1;
	}

	private static boolean hasOre(GameTestHelper h, ResourceKey<Biome> biome, ResourceKey<PlacedFeature> ore) {
		return indexOf(ores(h, biome), ore) >= 0;
	}
}
