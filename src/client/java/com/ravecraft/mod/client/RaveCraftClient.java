package com.ravecraft.mod.client;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.client.audio.stream.ClientRelay;
import com.ravecraft.mod.client.debug.AcousticDebugEntry;
import com.ravecraft.mod.client.debug.SoundViewEntries;
import com.ravecraft.mod.client.debug.SoundViewRenderer;
import com.ravecraft.mod.client.item.property.HasGrille;
import com.ravecraft.mod.client.item.property.SpeakerPowered;
import com.ravecraft.mod.client.render.BackSpeakerRenderer;
import com.ravecraft.mod.client.render.CableRenderer;
import com.ravecraft.mod.client.render.GlideRenderer;
import com.ravecraft.mod.client.render.HiddenCells;
import com.ravecraft.mod.client.render.MixerRenderer;
import com.ravecraft.mod.client.render.NetworkViewRenderer;
import com.ravecraft.mod.client.render.PendingCableRenderer;
import com.ravecraft.mod.client.screen.PopupScreen;
import com.ravecraft.mod.client.screen.SpeakerScreen;
import com.ravecraft.mod.client.screen.machine.MachineScreen;
import com.ravecraft.mod.compat.trinkets.TrinketsClientCompat;
import com.ravecraft.mod.network.payload.SocketsPayload;
import com.ravecraft.mod.network.payload.SpeakerClosedPayload;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModMenus;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.loader.api.FabricLoader;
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
		AcousticDebugEntry.registerAll();
		SoundViewEntries.register();
		new SoundViewRenderer().register();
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
		ClientPlayNetworking.registerGlobalReceiver(SocketsPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof PopupScreen screen) {
				screen.sockets(payload.pos(), payload.blocks());
			}
		});
		BlockColorRegistry.register(List.of(new SpeakerFabricTint()),
				Stream.concat(ModBlocks.speakers().stream(), ModBlocks.linkedSpeakers().stream()).toArray(Block[]::new));
		HiddenCells.register();
		new GlideRenderer().register();
		BackSpeakerRenderer.register();
		new PendingCableRenderer().register();
		new NetworkViewRenderer().register();
		BlockEntityRenderers.register(ModBlockEntities.SPEAKER, context -> new CableRenderer<>());
		BlockEntityRenderers.register(ModBlockEntities.LINKED_SPEAKER, context -> new CableRenderer<>());
		BlockEntityRenderers.register(ModBlockEntities.AMPLIFIER, context -> new CableRenderer<>());
		BlockEntityRenderers.register(ModBlockEntities.PROCESSOR, context -> new CableRenderer<>());
		BlockEntityRenderers.register(ModBlockEntities.SPLITTER, context -> new CableRenderer<>());
		BlockEntityRenderers.register(ModBlockEntities.MIXER, context -> new MixerRenderer(
				ClientParts.of(Minecraft.getInstance()).acoustics().meters()));
		if (FabricLoader.getInstance().isModLoaded("trinkets")) {
			initTrinkets();
		}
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
