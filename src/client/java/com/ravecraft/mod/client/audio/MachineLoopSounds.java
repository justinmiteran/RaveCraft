package com.ravecraft.mod.client.audio;

import com.ravecraft.mod.world.MachineLoops;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Plays one loop per working machine: started the first tick a machine works, and again whenever the sound engine
 * dropped it (sounds reloaded, sound volume back from zero), until the loop stops on its own ({@link MachineLoopSound}).
 * Lives as long as the connection. Client thread only.
 */
public final class MachineLoopSounds implements MachineLoops {
	private final Map<BlockPos, MachineLoopSound> playing = new HashMap<>();

	/**
	 * Machine {@code machine} at {@code pos} works this tick: starts its loop unless it already plays.
	 *
	 * @param level the client level
	 * @param pos the machine's position
	 * @param machine the machine's block
	 */
	@Override
	public void working(Level level, BlockPos pos, Block machine, SoundEvent loop) {
		SoundManager sounds = Minecraft.getInstance().getSoundManager();
		MachineLoopSound current = playing.get(pos);
		if (current != null && sounds.isActive(current)) {
			return;
		}
		BlockPos key = pos.immutable();
		MachineLoopSound sound = new MachineLoopSound(level, key, machine, loop, () -> playing.remove(key));
		playing.put(key, sound);
		sounds.play(sound);
	}

	/** Stops every loop, as the connection ends. */
	public void stopAll() {
		SoundManager sounds = Minecraft.getInstance().getSoundManager();
		List<MachineLoopSound> loops = List.copyOf(playing.values());
		playing.clear();
		loops.forEach(sounds::stop);
	}
}
