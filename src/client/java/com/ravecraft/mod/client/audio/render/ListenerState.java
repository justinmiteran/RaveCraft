package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.core.acoustics.occlusion.ListenerPerception;
import com.ravecraft.mod.core.acoustics.reverb.Echo;
import com.ravecraft.mod.core.acoustics.reverb.EchoSettings;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.ReverbParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the client and render threads publish about the listener and the mix, read by the audio thread: where the
 * listener is and what surrounds their head, the player's volume options, the pause, and the reverb targets.
 */
final class ListenerState {
	private volatile Vec3 listener = Vec3.ZERO;
	/** How the medium around the listener's head changes what they hear; published by the occlusion scheduler. */
	private volatile ListenerPerception head = ListenerPerception.NONE;
	private volatile float playerVolume = 1f;
	private volatile int maxSources = 8;
	private volatile boolean efxWanted = true;
	private volatile boolean paused;
	/** The fluid reverb whose chorus the head is in, or null; published by the scheduler. */
	private volatile @Nullable FluidReverb headChorus;
	/** The reverb and echo every slot moves toward; published whole by the reverb scheduler. */
	private volatile ReverbTargets reverbTargets = ReverbTargets.SILENT;

	/** Render thread: the listener is now at {@code camera}. */
	void listener(Vec3 camera) {
		listener = camera;
	}

	/** Where the listener was last placed. */
	Vec3 listener() {
		return listener;
	}

	/** Client thread: the perception of the medium the listener's head is in. */
	void headPerception(ListenerPerception perception) {
		head = perception;
	}

	/** The perception of the medium around the head, as last published. */
	ListenerPerception head() {
		return head;
	}

	/** Client thread: the fluid the listener's head is in, whose chorus the streams apply (null for none). */
	void headChorus(@Nullable FluidReverb fluid) {
		headChorus = fluid;
	}

	/** The fluid whose chorus the streams apply, or null. */
	@Nullable FluidReverb chorusFluid() {
		return headChorus;
	}

	/**
	 * Client thread: what the listener reverb, the two speaker-space reverbs and the echo should become. Published
	 * as one snapshot, so the audio thread never mixes two updates.
	 */
	void reverbTargets(ReverbParams listenerReverb, ReverbParams s1, ReverbParams s2, Echo echo,
			EchoSettings echoSettings) {
		reverbTargets = new ReverbTargets(listenerReverb, s1, s2, echo, echoSettings);
	}

	/** The reverb and echo targets last published. */
	ReverbTargets targets() {
		return reverbTargets;
	}

	/** Client thread: the player's options, their volume, how many sources at most and whether they want EFX. */
	void options(float volume, int sources, boolean efx) {
		playerVolume = volume;
		maxSources = sources;
		efxWanted = efx;
	}

	float playerVolume() {
		return playerVolume;
	}

	int maxSources() {
		return maxSources;
	}

	/** Whether the player wants the acoustic effects (filters, reverb, chorus). */
	boolean efxWanted() {
		return efxWanted;
	}

	/** The game paused or resumed: the sources follow. */
	void paused(boolean now) {
		paused = now;
	}

	boolean paused() {
		return paused;
	}
}
