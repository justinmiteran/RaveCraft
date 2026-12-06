package com.ravecraft.mod.client.audio.render;

import com.ravecraft.mod.client.audio.occlusion.WorldAcousticGrid;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.acoustics.debug.view.RoomView;
import com.ravecraft.mod.core.acoustics.occlusion.AcousticMedium;
import com.ravecraft.mod.core.acoustics.reverb.Echo;
import com.ravecraft.mod.core.acoustics.reverb.EchoFinder;
import com.ravecraft.mod.core.acoustics.reverb.FluidReverb;
import com.ravecraft.mod.core.acoustics.reverb.ProbeSchedule;
import com.ravecraft.mod.core.acoustics.reverb.ReverbDebug;
import com.ravecraft.mod.core.acoustics.reverb.ReverbParams;
import com.ravecraft.mod.core.acoustics.reverb.ReverbSettings;
import com.ravecraft.mod.core.acoustics.reverb.RoomProbe;
import com.ravecraft.mod.core.acoustics.reverb.RoomShape;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The listener's space: measured by a room probe from the ear, or replaced by the fluid around the head, which also
 * silences the echo. Client thread only.
 */
final class ListenerSpace {
	private final Acoustics acoustics;
	private @Nullable RoomProbe probe;
	private boolean running;
	/** Whether a measure was ever started on this grid: if not, one starts at once. */
	private boolean started;
	private double x;
	private double y;
	private double z;
	private long startTick;
	private ReverbParams params = ReverbParams.SILENT;
	private Echo echo = Echo.NONE;
	/** The last measure, for the debug screen; null until one ends. */
	private @Nullable RoomShape shape;

	// The fluid the head was last in, and its reverb, so that staying in it allocates nothing.
	private @Nullable FluidReverb headFluid;
	private ReverbParams headFluidParams = ReverbParams.SILENT;

	/**
	 * The listener's space.
	 *
	 * @param acoustics the engine: where the head's chorus and the rooms go
	 */
	ListenerSpace(Acoustics acoustics) {
		this.acoustics = acoustics;
	}

	/**
	 * Measures again on {@code grid}, keeping the old value until then.
	 *
	 * @param grid the grid the probe reads
	 */
	void reprobe(WorldAcousticGrid grid) {
		probe = new RoomProbe(grid);
		running = false;
		started = false;
	}

	/**
	 * The listener's reverb this tick: the fluid's around the head, or the measure of the space, going on with one in
	 * progress or starting one when due.
	 *
	 * @param grid the grid of the current level
	 * @param ear where the listener is
	 * @param pass this tick's probe pass
	 * @return the listener's reverb
	 */
	ReverbParams measure(WorldAcousticGrid grid, Vec3 ear, Pass pass) {
		AcousticMedium head = grid.headMedium(ear);
		FluidReverb fluid = head == null ? null : pass.reverb().fluid(head.name());
		if (fluid != null) {
			inFluid(fluid, ear, pass.showRooms());
			return headFluidParams;
		}
		measureRoom(ear, pass);
		return params;
	}

	/**
	 * The echo of this tick's space: none in a fluid.
	 *
	 * @return the echo
	 */
	Echo echo() {
		return headFluid == null ? echo : Echo.NONE;
	}

	/** The head is in {@code fluid}: its reverb and chorus replace the listener's space. */
	private void inFluid(FluidReverb fluid, Vec3 ear, boolean showRooms) {
		if (fluid != headFluid) {
			headFluid = fluid;
			headFluidParams = ReverbParams.of(fluid);
		}
		if (showRooms) {
			acoustics.snapshots().listenerRoom(RoomView.fluid(new Vec(ear.x, ear.y, ear.z), fluid.medium()));
		}
		acoustics.renderer().listening().headChorus(fluid);
		// Out of the fluid, the space around is measured again at once.
		running = false;
		started = false;
	}

	/** Out of any fluid: measures the listener's space when it is due, going on with a measure in progress. */
	private void measureRoom(Vec3 ear, Pass pass) {
		if (headFluid != null && pass.showRooms()) {
			// The fluid's view goes; the room shows again once the new measure ends.
			acoustics.snapshots().listenerRoom(null);
		}
		headFluid = null;
		acoustics.renderer().listening().headChorus(null);
		RoomProbe current = Objects.requireNonNull(probe);
		if (!running && ProbeSchedule.listenerDue(started, pass.tick(), startTick, ear.x - x, ear.y - y, ear.z - z)) {
			x = ear.x;
			y = ear.y;
			z = ear.z;
			startTick = pass.tick();
			started = true;
			current.start(ear.x, ear.y, ear.z, pass.rays(), pass.rayLength());
			running = true;
		}
		if (running && current.run(pass.budget())) {
			end(current, pass);
		}
	}

	/** The measure ended: its shape, reverb and echo. */
	private void end(RoomProbe ended, Pass pass) {
		ReverbSettings reverb = pass.reverb();
		running = false;
		shape = RoomShape.of(ended.hits(), pass.rayLength());
		params = ReverbParams.of(shape, reverb);
		echo = EchoFinder.find(ended.hits(), reverb.echo());
		if (pass.showRooms()) {
			acoustics.snapshots().listenerRoom(RoomView.of(new Vec(x, y, z), ended.hits(), reverb));
		}
	}

	/** The next tick measures at once (the sound view's rooms layer just turned on). */
	void forceNext() {
		started = false;
	}

	/** A probe that failed half-way starts again from scratch at its next turn. */
	void stop() {
		running = false;
	}

	/** No world, no grid or reverb off: silent, no echo, no probe. */
	void silence() {
		probe = null;
		running = false;
		started = false;
		params = ReverbParams.SILENT;
		echo = Echo.NONE;
		shape = null;
		headFluid = null;
	}

	/**
	 * Whether its probe is running (debug screen).
	 *
	 * @return true while a measure is in progress
	 */
	boolean running() {
		return running;
	}

	/**
	 * The debug screen lines for the listener's space.
	 *
	 * @param probed whether there is a grid to probe
	 * @return the lines
	 */
	List<String> debugLines(boolean probed) {
		FluidReverb fluid = headFluid;
		if (fluid == null) {
			return ReverbDebug.lines(probed, shape, params, echo, null);
		}
		return ReverbDebug.lines(probed, shape, headFluidParams, Echo.NONE, fluid.medium());
	}
}
