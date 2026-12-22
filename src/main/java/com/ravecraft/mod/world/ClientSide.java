package com.ravecraft.mod.world;

import com.ravecraft.mod.world.cable.LocalCables;
import net.minecraft.world.level.Level;

/**
 * What the client knows and does for the common code, which cannot import it: reached through a client level
 * ({@link ModClientLevel}). Any other level, on a dedicated server or in the GameTests, gets {@link #NONE}.
 */
public interface ClientSide {
	/** The side of a level that is not a client's: no screen, no sound, no cable known. */
	ClientSide NONE = new ClientSide() {
		@Override
		public SpeakerScreens speakerScreens() {
			return (speakerId, title, placed) -> {
			};
		}

		@Override
		public AmplifierScreens amplifierScreens() {
			return (pos, title) -> {
			};
		}

		@Override
		public MixerScreens mixerScreens() {
			return (pos, title) -> {
			};
		}

		@Override
		public ProcessorScreens processorScreens() {
			return (pos, title) -> {
			};
		}

		@Override
		public MachineLoops machineLoops() {
			return (level, pos, machine, loop) -> {
			};
		}

		@Override
		public LocalCables localCables() {
			return LocalCables.NONE;
		}
	};

	/**
	 * The side of {@code level}.
	 *
	 * @param level a level
	 * @return its client's side, or {@link #NONE} when it is not a client level
	 */
	static ClientSide of(Level level) {
		return level instanceof ModClientLevel client ? client.ravecraft$side() : NONE;
	}

	/**
	 * Opens the speakers' screens.
	 *
	 * @return the screens
	 */
	SpeakerScreens speakerScreens();

	/**
	 * Opens the amplifiers' screens.
	 *
	 * @return the screens
	 */
	AmplifierScreens amplifierScreens();

	/**
	 * Opens the mixer tables' screens.
	 *
	 * @return the screens
	 */
	MixerScreens mixerScreens();

	/**
	 * Opens the system processors' screens.
	 *
	 * @return the screens
	 */
	ProcessorScreens processorScreens();

	/**
	 * Plays the loops of the working machines.
	 *
	 * @return the machine loops
	 */
	MachineLoops machineLoops();

	/**
	 * The cables the client knows.
	 *
	 * @return the cables
	 */
	LocalCables localCables();
}
