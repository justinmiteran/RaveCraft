package com.ravecraft.mod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * What a working machine plays and shows on the client: a sound looped as long as it works, and a particle at its
 * front now and then.
 *
 * @param sound the loop played while it works
 * @param particle the particle shown at the front
 */
public record MachineEffects(SoundEvent sound, ParticleOptions particle) {
	private static final double FRONT_OFFSET = 0.52;
	private static final double SPREAD = 0.6;
	private static final double PARTICLE_HEIGHT = 0.4;

	/**
	 * Shows the particle at a random place on the front of a working machine.
	 *
	 * @param level the level
	 * @param pos the machine
	 * @param facing where its front faces
	 * @param random the source of the place
	 */
	public void showWorking(Level level, BlockPos pos, Direction facing, RandomSource random) {
		double x = pos.getX() + 0.5;
		double y = pos.getY();
		double z = pos.getZ() + 0.5;
		double across = random.nextDouble() * SPREAD - SPREAD / 2;
		double dx = facing.getAxis() == Direction.Axis.X ? facing.getStepX() * FRONT_OFFSET : across;
		double dz = facing.getAxis() == Direction.Axis.Z ? facing.getStepZ() * FRONT_OFFSET : across;
		double dy = PARTICLE_HEIGHT + random.nextDouble() * PARTICLE_HEIGHT;
		level.addParticle(particle, x + dx, y + dy, z + dz, 0, 0, 0);
	}
}
