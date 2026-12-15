package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.client.audio.occlusion.WorldAcousticGrid;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.debug.view.RoomView;
import com.ravecraft.mod.core.acoustics.reverb.ProbeSchedule;
import com.ravecraft.mod.core.acoustics.reverb.ReverbParams;
import com.ravecraft.mod.core.acoustics.reverb.ReverbSettings;
import com.ravecraft.mod.core.acoustics.reverb.RoomProbe;
import com.ravecraft.mod.core.acoustics.reverb.RoomShape;
import com.ravecraft.mod.core.acoustics.reverb.SendRoute;
import com.ravecraft.mod.core.acoustics.reverb.SpaceMemory;
import com.ravecraft.mod.core.acoustics.reverb.SpaceSlots;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.audio.stream.OutputKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The spaces of the two loudest audible speakers outside the listener's, in slots S1 and S2, each measured by a room
 * probe from its speaker. A slot keeps its last value until its probe ends. Client thread only.
 */
final class SpeakerSpaces {
	/** The speaker slots S1 and S2 sit at these reverb slot indexes, after the listener's. */
	private static final int FIRST_SPEAKER_SLOT = 1;

	private final Acoustics acoustics;
	private final Map<OutputKey, Double> outside = new HashMap<>();
	private final Map<OutputKey, RenderOutput> byId = new HashMap<>();
	/** Whether each audible output is in the listener's space, with hysteresis. */
	private final SpaceMemory<OutputKey> memory = new SpaceMemory<>();
	private final @Nullable RoomProbe[] probes = new RoomProbe[SpaceSlots.SLOTS];
	private final boolean[] running = new boolean[SpaceSlots.SLOTS];
	private final long[] startTick = new long[SpaceSlots.SLOTS];
	/** Where each slot's probe started (the speaker's centre), for the sound view. */
	private final double[][] origins = new double[SpaceSlots.SLOTS][3];
	private final ReverbParams[] params = {ReverbParams.SILENT, ReverbParams.SILENT};
	private List<@Nullable OutputKey> sessions = new ArrayList<>(Collections.<@Nullable OutputKey>nCopies(SpaceSlots.SLOTS, null));

	/**
	 * The speaker slots.
	 *
	 * @param acoustics the engine: the outputs and where the rooms go
	 */
	SpeakerSpaces(Acoustics acoustics) {
		this.acoustics = acoustics;
	}

	/**
	 * Measures again on {@code grid}, keeping the old values until then.
	 *
	 * @param grid the grid the probes read
	 */
	void reprobe(WorldAcousticGrid grid) {
		for (int i = 0; i < SpaceSlots.SLOTS; i++) {
			probes[i] = new RoomProbe(grid);
			running[i] = false;
			sessions.set(i, null);
		}
	}

	/**
	 * The two loudest audible speakers outside the listener's space take S1 and S2; every output is told its reverb
	 * slot.
	 *
	 * @param settings the acoustic settings in force
	 * @param ear where the listener is
	 * @param pass this tick's probe pass
	 */
	void assign(AcousticSettings settings, Vec3 ear, Pass pass) {
		outside.clear();
		byId.clear();
		double sameSpaceLossDb = pass.reverb().sameSpaceLossDb();
		for (RenderOutput stream : acoustics.renderer().outputs()) {
			boolean audible = OcclusionScheduler.isAudible(settings, stream, ear);
			// Outputs that share a voice are one sound in one room.
			if (audible && stream.playing() == stream
					&& !memory.same(stream.key, stream.occlusionKnown, stream.occlusionLossDb, sameSpaceLossDb)) {
				outside.put(stream.key, stream.heardGain);
				byId.put(stream.key, stream);
			}
		}
		memory.endTick();
		List<@Nullable OutputKey> assigned = SpaceSlots.assign(outside, sessions);
		for (RenderOutput stream : acoustics.renderer().outputs()) {
			stream.reverbSlot = slotOf(assigned, stream.playing().key);
		}
		for (int i = 0; i < SpaceSlots.SLOTS; i++) {
			update(i, assigned.get(i), ear, pass);
		}
		sessions = assigned;
	}

	/**
	 * Slot {@code i} now holds {@code session}, or nothing. A speaker entering the slot is measured at once, even if
	 * the previous one's probe was running; the slot keeps its last value until the probe ends. A group is probed
	 * from its speaker nearest {@code ear}.
	 */
	private void update(int i, @Nullable OutputKey session, Vec3 ear, Pass pass) {
		if (session == null) {
			running[i] = false;
			params[i] = ReverbParams.SILENT;
			if (pass.showRooms()) {
				acoustics.snapshots().slotRoom(i, null);
			}
			return;
		}
		boolean entered = !Objects.equals(session, sessions.get(i));
		if (ProbeSchedule.slotDue(entered, running[i], pass.tick(), startTick[i])) {
			RenderOutput stream = Objects.requireNonNull(byId.get(session));
			double[] origin = origins[i];
			// A group's room is probed from its speaker nearest the listener, never from inside one of them.
			Vec from = stream.source(ear);
			origin[0] = from.x();
			origin[1] = from.y();
			origin[2] = from.z();
			Objects.requireNonNull(probes[i]).start(origin[0], origin[1], origin[2], pass.rays(), pass.rayLength());
			startTick[i] = pass.tick();
			running[i] = true;
		}
	}

	/**
	 * Runs the slots' probes within what is left of the budget, and takes the measures that end.
	 *
	 * @param pass this tick's probe pass
	 */
	void run(Pass pass) {
		for (int i = 0; i < SpaceSlots.SLOTS; i++) {
			if (running[i] && Objects.requireNonNull(probes[i]).run(pass.budget())) {
				end(i, pass);
			}
		}
	}

	private void end(int i, Pass pass) {
		ReverbSettings reverb = pass.reverb();
		RoomProbe probe = Objects.requireNonNull(probes[i]);
		running[i] = false;
		params[i] = ReverbParams.of(RoomShape.of(probe.hits(), pass.rayLength()), reverb);
		if (pass.showRooms()) {
			double[] origin = origins[i];
			acoustics.snapshots().slotRoom(i, RoomView.of(new Vec(origin[0], origin[1], origin[2]), probe.hits(), reverb));
		}
	}

	/**
	 * Slot {@code i}'s reverb.
	 *
	 * @param i the slot, 0 or 1
	 * @return its reverb
	 */
	ReverbParams params(int i) {
		return params[i];
	}

	/**
	 * The idle slots measure at their next turn (the sound view's rooms layer just turned on).
	 *
	 * @param tick the current tick
	 */
	void forceNext(long tick) {
		for (int i = 0; i < SpaceSlots.SLOTS; i++) {
			if (!running[i]) {
				startTick[i] = tick - ProbeSchedule.SPEAKER_PERIOD;
			}
		}
	}

	/** A probe that failed half-way starts again from scratch at its next turn. */
	void stop() {
		Arrays.fill(running, false);
	}

	/** No world, no grid or reverb off: every slot silent and empty, no probe. */
	void silence() {
		for (int i = 0; i < SpaceSlots.SLOTS; i++) {
			probes[i] = null;
			running[i] = false;
			params[i] = ReverbParams.SILENT;
			sessions.set(i, null);
		}
		outside.clear();
		byId.clear();
		memory.clear();
	}

	/**
	 * How many slot probes are running (debug screen).
	 *
	 * @return 0 to 2
	 */
	int running() {
		int count = 0;
		for (boolean slot : running) {
			count += slot ? 1 : 0;
		}
		return count;
	}

	/** The reverb slot a session sends to: its speaker slot if it holds one, else the listener's. */
	private static int slotOf(List<@Nullable OutputKey> assigned, OutputKey key) {
		for (int i = 0; i < assigned.size(); i++) {
			if (key.equals(assigned.get(i))) {
				return FIRST_SPEAKER_SLOT + i;
			}
		}
		return SendRoute.LISTENER;
	}
}
