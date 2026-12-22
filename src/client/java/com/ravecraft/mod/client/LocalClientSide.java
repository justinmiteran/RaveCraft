package com.ravecraft.mod.client;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.client.audio.render.Acoustics;
import com.ravecraft.mod.client.screen.AmplifierScreen;
import com.ravecraft.mod.client.screen.DigitalScreen;
import com.ravecraft.mod.client.screen.MixerScreen;
import com.ravecraft.mod.client.screen.ProcessorScreen;
import com.ravecraft.mod.client.screen.SpeakerScreen;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.world.AmplifierScreens;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.MachineLoops;
import com.ravecraft.mod.world.MixerScreens;
import com.ravecraft.mod.world.ProcessorScreens;
import com.ravecraft.mod.world.SpeakerScreens;
import com.ravecraft.mod.world.cable.LocalCables;
import net.minecraft.client.Minecraft;

/**
 * The client's side of its level, as the common code sees it: what the level's connection knows and plays.
 *
 * @param session the state of the level's connection
 */
public record LocalClientSide(SessionParts session) implements ClientSide {
	@Override
	public SpeakerScreens speakerScreens() {
		return (speakerId, title, placed) -> Minecraft.getInstance().gui.setScreen(
				new SpeakerScreen(session, ClientParts.of(Minecraft.getInstance()), speakerId, title, placed));
	}

	@Override
	public AmplifierScreens amplifierScreens() {
		return (pos, title) -> Minecraft.getInstance().gui.setScreen(new AmplifierScreen(pos, title,
				ClientParts.of(Minecraft.getInstance()).acoustics().ampLevels()));
	}

	@Override
	public MixerScreens mixerScreens() {
		return (pos, title) -> {
			Acoustics acoustics = ClientParts.of(Minecraft.getInstance()).acoustics();
			boolean digital = Minecraft.getInstance().level.getBlockState(pos).getBlock() instanceof MixerBlock mixer
					&& mixer.model() == MixerModel.DIGITAL;
			Minecraft.getInstance().gui.setScreen(digital
					? new DigitalScreen(pos, title, acoustics.meters(), acoustics.pfl())
					: new MixerScreen(pos, title, acoustics.meters(), acoustics.pfl()));
		};
	}

	@Override
	public ProcessorScreens processorScreens() {
		return (pos, title) -> Minecraft.getInstance().gui.setScreen(new ProcessorScreen(pos, title,
				ClientParts.of(Minecraft.getInstance()).acoustics().processorLevels()));
	}

	@Override
	public MachineLoops machineLoops() {
		return session.machineLoops();
	}

	@Override
	public LocalCables localCables() {
		return session.pendingCables();
	}
}
