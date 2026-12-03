package com.ravecraft.mod.client;

import com.ravecraft.mod.client.audio.render.AcousticRenderer;
import com.ravecraft.mod.client.audio.render.OcclusionScheduler;
import com.ravecraft.mod.client.audio.render.ReverbScheduler;
import com.ravecraft.mod.client.audio.render.SpeakerRadiation;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.block.MachineSounds;
import com.ravecraft.mod.block.SpeakerScreenOpener;
import com.ravecraft.mod.client.audio.stream.ClientRelay;
import com.ravecraft.mod.client.debug.AcousticDebugEntry;
import com.ravecraft.mod.client.debug.SoundViewEntries;
import com.ravecraft.mod.client.debug.SoundViewRenderer;
import com.ravecraft.mod.client.item.property.HasGrille;
import com.ravecraft.mod.client.item.property.SpeakerPowered;
import com.ravecraft.mod.client.render.BackSpeakerRenderer;
import com.ravecraft.mod.client.render.CableRenderer;
import com.ravecraft.mod.client.render.NetworkViewRenderer;
import com.ravecraft.mod.client.render.PendingCableRenderer;
import com.ravecraft.mod.client.screen.SpeakerScreen;
import com.ravecraft.mod.client.screen.machine.MachineScreen;
import com.ravecraft.mod.compat.trinkets.TrinketsClientCompat;
import com.ravecraft.mod.network.payload.SpeakerClosedPayload;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModMenus;
import com.ravecraft.mod.world.cable.LocalCableStart;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.world.level.block.Block;

/** Client-only setup: renderers, screens, key mappings, HUD. Never referenced from {@code src/main}. */
public class RaveCraftClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientEvents.register();
		SpeakerPowered.register();
		HasGrille.register();
		ClientRelay.init();
		installCommonHooks();
		SpeakerRadiation.start();
		AcousticRenderer.register();
		OcclusionScheduler.register();
		ReverbScheduler.register();
		AcousticDebugEntry.registerAll();
		SoundViewEntries.register();
		SoundViewRenderer.register();
		if (FabricLoader.getInstance().isModLoaded("sound_physics_remastered")) {
			RaveCraft.LOGGER.info("Sound Physics Remastered is loaded: RaveCraft speakers keep their own occlusion");
		}
		SpeakerTooltip.register();
		ComponentTooltip.register();
		MenuScreens.register(ModMenus.MACHINE, MachineScreen::new);
		OpenSpeakerKey.register();
		// The server no longer lets this player control the speaker (gone, or out of reach): close its screen.
		ClientPlayNetworking.registerGlobalReceiver(SpeakerClosedPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof SpeakerScreen screen && screen.speakerId().equals(payload.speakerId())) {
				screen.onClose();
			}
		});
		BlockColorRegistry.register(List.of(new SpeakerFabricTint()),
				Stream.concat(ModBlocks.speakers().stream(), ModBlocks.linkedSpeakers().stream()).toArray(Block[]::new));
		BackSpeakerRenderer.register();
		PendingCableRenderer.register();
		NetworkViewRenderer.register();
		BlockEntityRenderers.register(ModBlockEntities.SPEAKER, context -> new CableRenderer<>());
		BlockEntityRenderers.register(ModBlockEntities.LINKED_SPEAKER, context -> new CableRenderer<>());
		if (FabricLoader.getInstance().isModLoaded("trinkets")) {
			initTrinkets();
		}
	}

	/** Gives the common code's client hooks the state of the current connection. */
	private static void installCommonHooks() {
		Minecraft minecraft = Minecraft.getInstance();
		SpeakerScreenOpener.set((speakerId, title) -> SessionParts.current(minecraft)
				.ifPresent(session -> minecraft.gui.setScreen(new SpeakerScreen(session, speakerId, title))));
		MachineSounds.install((level, pos, machine) -> SessionParts.current(minecraft)
				.ifPresent(session -> session.machineLoops().working(level, pos, machine)));
		LocalCableStart.set((player, color) -> SessionParts.current(minecraft)
				.map(session -> session.pendingCables().started(player, color)).orElse(false));
	}

	/** Draws the party speaker in the Trinkets back slot; on failure, only the chest slot one is drawn. */
	private static void initTrinkets() {
		try {
			TrinketsClientCompat.init();
		} catch (LinkageError | RuntimeException e) {
			RaveCraft.LOGGER.warn("Trinkets back render disabled, the chest slot one still draws", e);
		}
	}
}
