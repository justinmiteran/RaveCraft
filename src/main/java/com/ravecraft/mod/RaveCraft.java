package com.ravecraft.mod;

import com.ravecraft.mod.compat.trinkets.TrinketsCompat;
import com.ravecraft.mod.config.ConfigFiles;
import com.ravecraft.mod.network.AmplifierNetwork;
import com.ravecraft.mod.network.AudioRelay;
import com.ravecraft.mod.network.MixerNetwork;
import com.ravecraft.mod.network.ModPayloads;
import com.ravecraft.mod.network.ProcessorNetwork;
import com.ravecraft.mod.network.SocketsNetwork;
import com.ravecraft.mod.network.SpeakerNetwork;
import com.ravecraft.mod.registry.AmpBlocks;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModCreativeTabs;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.registry.ModMenus;
import com.ravecraft.mod.registry.ModRecipes;
import com.ravecraft.mod.registry.ModSounds;
import com.ravecraft.mod.registry.RaveBlocks;
import com.ravecraft.mod.world.ServerParts;
import com.ravecraft.mod.world.audio.SpeakerEvents;
import com.ravecraft.mod.world.audio.StreamOutputNotices;
import com.ravecraft.mod.world.cable.AmpTripService;
import com.ravecraft.mod.world.cable.CableEvents;
import com.ravecraft.mod.world.cable.HandClipGesture;
import com.ravecraft.mod.world.cable.NetworkSelections;
import com.ravecraft.mod.world.cable.NetworkTesterGesture;
import com.ravecraft.mod.world.cable.PendingCables;
import com.ravecraft.mod.world.gen.ModWorldgen;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The mod's entry point: registers its content, payloads, config and server handlers. */
public class RaveCraft implements ModInitializer {
	public static final String MOD_ID = "ravecraft";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// Order matters when registries reference each other (e.g. a creative tab references items).
		ModSounds.init();
		ModDataComponents.init();
		ModBlocks.init();
		HomeSpeakerBlocks.init();
		AmpBlocks.init();
		MixerBlocks.init();
		LineArrayBlocks.init();
		RaveBlocks.init();
		ModBlockEntities.init();
		ModItems.init();
		ModRecipes.init();
		ModMenus.init();
		ModWorldgen.init();
		ModCreativeTabs.init();
		ModPayloads.init();
		ConfigFiles.init();
		ServerParts.init();
		AudioRelay.init();
		SpeakerNetwork.init();
		AmplifierNetwork.init();
		ProcessorNetwork.init();
		MixerNetwork.init();
		SocketsNetwork.init();
		SpeakerEvents.init();
		CableEvents.init();
		StreamOutputNotices.init();
		PendingCables.init();
		AmpTripService.init();
		HandClipGesture.init();
		NetworkSelections.init();
		NetworkTesterGesture.init();
		if (FabricLoader.getInstance().isModLoaded("trinkets")) {
			initTrinkets();
		}
		LOGGER.info("RaveCraft initialized");
	}

	/** Accepts the party speaker in the Trinkets back slot; on failure, the vanilla chest slot keeps working. */
	private static void initTrinkets() {
		try {
			TrinketsCompat.init();
		} catch (LinkageError | RuntimeException e) {
			LOGGER.warn("Trinkets integration disabled, the chest slot still holds a back speaker", e);
		}
	}

	/**
	 * An identifier in the mod's namespace.
	 *
	 * @param path the identifier's path
	 * @return the identifier
	 */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
