package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.acoustics.radiation.Propagation;
import com.ravecraft.mod.core.acoustics.debug.StepTimer;
import com.ravecraft.mod.core.acoustics.occlusion.HeadRamp;
import com.ravecraft.mod.core.acoustics.radiation.OutputGain;
import com.ravecraft.mod.core.acoustics.radiation.BandGains;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The audio thread of {@link AcousticRenderer} and everything it owns: the OpenAL sources and the effect slots.
 * Every step weighs the outputs of the attached sessions, gives the loudest ones a source and has each session
 * played in step by its {@link SessionMixer}.
 */
final class AudioWorker extends Thread {
	private static final long LOOP_NANOS = 10_000_000L;
	/** A longer gap between two steps (a stall) does not move the occlusion ramps further. */
	private static final double MAX_RAMP_STEP_MS = 100;

	private final AcousticRenderer renderer;
	private final SpeakerRadiation radiation;
	private volatile boolean running = true;
	/** The attached sessions and their outputs, copied once per step so every pass sees the same ones. */
	private final List<RenderSession> sessions = new ArrayList<>();
	private final List<RenderOutput> outputs = new ArrayList<>();
	private final Map<OutputKey, Double> gains = new HashMap<>();
	/** The medium around the head, smoothed. */
	private final HeadRamp head = new HeadRamp(RenderOutput.OCCLUSION_RAMP_MS);
	private final SourcePool pool;
	private final StepTimer stepTimer = new StepTimer();
	private final EffectSlots slots = new EffectSlots();
	private final SessionMixer mixer;
	private boolean efx;
	private boolean wasPaused;
	private @Nullable AcousticSettings configured;
	/** When the previous step ran, for the occlusion ramps; negative before the first one. */
	private long lastStep = -1;

	/**
	 * A worker for {@code renderer}'s streams.
	 *
	 * @param renderer what to play and where
	 * @param radiation how each kind of speaker radiates
	 */
	AudioWorker(AcousticRenderer renderer, SpeakerRadiation radiation) {
		this.renderer = renderer;
		this.radiation = radiation;
		this.pool = new SourcePool(renderer);
		super("RaveCraft audio");
		this.mixer = new SessionMixer(slots, renderer.headphones());
		setDaemon(true);
	}

	/** Stops the worker and waits until it deleted every source. */
	void shutDown() {
		running = false;
		LockSupport.unpark(this);
		// Its sources must be gone before the context is destroyed, so wait for it however long a step takes.
		boolean interrupted = false;
		while (isAlive()) {
			try {
				join(2_000);
				if (isAlive()) {
					RaveCraft.LOGGER.warn("Speaker audio thread is slow to stop, still waiting");
				}
			} catch (InterruptedException e) {
				interrupted = true;
			}
		}
		if (interrupted) {
			Thread.currentThread().interrupt();
		}
	}

	@Override
	public void run() {
		// Sessions kept playing out while no worker ran (engine reload): start their clocks afresh.
		long start = Util.getMillis();
		renderer.attached().values().forEach(session -> session.pacer.reset(start));
		try {
			setUpEfx();
			while (running) {
				timedStep();
				LockSupport.parkNanos(LOOP_NANOS);
			}
		} finally {
			renderer.headphones().closeAll();
			pool.releaseAll();
			// Every send was detached (by delete) before its slot goes.
			slots.release();
			renderer.stats().publishEfx(false, 0);
		}
	}

	/** One step, timed for the debug screen; a failing step is logged and the next one runs anyway. */
	private void timedStep() {
		long began = System.nanoTime();
		try {
			step(Util.getMillis());
		} catch (RuntimeException e) {
			RaveCraft.LOGGER.error("Speaker audio step failed", e);
		}
		stepTimer.record(System.nanoTime() - began, Util.getMillis());
		renderer.stats().publishStepTimes(stepTimer.averageMs(), stepTimer.maxMs());
	}

	/** Detects EFX and creates the reverb slots; a failure leaves the speakers without reverb, never stops them. */
	private void setUpEfx() {
		try {
			efx = Efx.detect();
			if (!efx) {
				RaveCraft.LOGGER.warn("OpenAL EFX is not available: speakers play without air absorption or muffled treble");
			} else {
				slots.create();
			}
		} catch (RuntimeException e) {
			// Slots created before the failure are deleted by releaseAll(); without sends none is used.
			slots.disable();
			RaveCraft.LOGGER.error("Could not set up OpenAL EFX reverb: speakers play without reverb", e);
		}
	}

	/** One pass of the worker: updates the sources of every live output. */
	private void step(long now) {
		pool.dropDead(now);
		renderer.headphones().closeDetached(renderer.attached());
		sessions.clear();
		sessions.addAll(renderer.attached().values());
		outputs.clear();
		sessions.forEach(session -> outputs.addAll(session.outputs()));
		AcousticSettings settings = renderer.settings();
		configure(settings);
		boolean paused = renderer.listening().paused();
		if (paused != wasPaused) {
			togglePause(paused, now);
		}
		double dt = lastStep < 0 ? 0 : Math.clamp(now - lastStep, 0, MAX_RAMP_STEP_MS);
		lastStep = now;
		if (paused) {
			return;
		}
		head.step(renderer.listening().head(), dt);
		weigh(settings, dt);
		pool.assign(outputs, gains, renderer.listening().maxSources(), efx, now);
		renderer.stats().publishEfx(efx, slots.sends());
		StepMix mix = mix(settings, now, dt);
		slots.glide(mix.reverb() ? renderer.listening().targets() : ReverbTargets.SILENT, now);
		for (RenderSession session : sessions) {
			mixer.render(session, mix);
		}
	}

	/** Configures the new outputs, every output when the settings changed, and an output whose profile changed. */
	private void configure(AcousticSettings settings) {
		boolean reconfigure = settings != configured;
		configured = settings;
		for (RenderOutput output : outputs) {
			if (reconfigure || output.eq == null || output.eqProfile != output.profile) {
				output.configure();
			}
		}
	}

	/** The game paused or resumed: each session's sources and the glides hold together, and the clocks start afresh. */
	private void togglePause(boolean paused, long now) {
		wasPaused = paused;
		if (paused) {
			slots.pause(now);
		} else {
			slots.resume(now);
		}
		renderer.headphones().pause(paused);
		for (RenderSession session : sessions) {
			List<AlSource> started = SessionMixer.started(session);
			if (paused) {
				AlSource.pauseAll(started);
			} else {
				AlSource.playAll(started);
			}
			session.pacer.reset(now);
		}
	}

	/** The gain of every output at the ear, muffled, for the selection of the sources. */
	private void weigh(AcousticSettings settings, double dt) {
		Vec3 ear = renderer.listening().listener();
		gains.clear();
		for (RenderOutput output : outputs) {
			weigh(output, settings, ear, dt);
		}
	}

	/**
	 * The gain of {@code output} at {@code ear}: its direction and propagation, then its occlusion and the head's.
	 * Each band is capped on its own; the gain is the loudest band's and the output's filter brings the others down
	 * (without EFX, the mids' alone), so a group is never quieter than one speaker in any band. A
	 * group is heard in the direction of its centre, at the distance of its nearest speaker. A leaving output with no
	 * source has nothing to fade out: it is gone at once, and never gets a source again.
	 */
	private void weigh(RenderOutput output, AcousticSettings settings, Vec3 ear, double dt) {
		if (output.leaving && output.source == null) {
			output.gone = true;
		}
		if (output.gone) {
			output.gain = 0;
			output.heardGain = 0;
			return;
		}
		double dx = ear.x - output.x;
		double dy = ear.y - output.y;
		double dz = ear.z - output.z;
		double distance = output.nearest(ear.x, ear.y, ear.z);
		BandGains heard = output.axis.heard(radiation.pattern(output.kind, output.shape), dx, dy, dz);
		BandGains bands = Propagation.bandGains(settings, output.profile, output.volume, output.count, distance, heard);
		boolean filter = renderer.listening().efxWanted();
		output.radiation = filter ? bands.relative() : BandGains.FLAT;
		output.distance = distance;
		// Read once: the scheduler may publish meanwhile.
		boolean known = output.occlusionRamp.step(output.occlusionKnown, output.occlusionLossDb,
				output.occlusionHighLossDb, dt);
		output.lossDb = output.occlusionRamp.lossDb();
		output.highLossDb = output.occlusionRamp.highLossDb();
		// Before the selection: the sources go to the speakers that are loudest once muffled. An output not
		// traced yet ranks 0 and gets no source.
		output.gain = OutputGain.heard(bands, filter, output.powered, known, output.lossDb + head.lossDb());
		output.heardGain = output.gain;
		gains.put(output.key, output.gain);
	}

	/** What the outputs of this step are rendered with: the player's volume, the filters, reverb and chorus. */
	private StepMix mix(AcousticSettings settings, long now, double dt) {
		boolean filter = renderer.listening().efxWanted();
		boolean enabled = settings.reverb().enabled();
		boolean reverb = efx && slots.sends() >= 1 && filter && enabled;
		FluidReverb chorus = filter && enabled ? renderer.listening().chorusFluid() : null;
		return new StepMix(settings, now, dt, renderer.listening().playerVolume(), filter, reverb, chorus,
				filter ? head.highLossDb() : 0, head.blur());
	}
}
