package com.ravecraft.mod.block;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.world.cable.DeviceBlock;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A device that stands on what is below it (speaker, player, amplifier, mixer): it faces the player who placed it, can
 * sit in water, is outlined by its shape turned to its facing, and drops when what it stands on no longer holds it
 * ({@link #canSurvive}).
 */
public abstract class StandingDeviceBlock extends FacingEntityBlock implements SimpleWaterloggedBlock, DeviceBlock {
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	private final Map<Direction, VoxelShape> shapes;
	private final Predicate<Device> device;

	/**
	 * A device outlined by {@code north} when it faces north.
	 *
	 * @param properties the block's properties
	 * @param north its outline when it faces north
	 * @param device which devices of the cable graph it stands for
	 */
	protected StandingDeviceBlock(BlockBehaviour.Properties properties, VoxelShape north, Predicate<Device> device) {
		super(properties);
		this.shapes = Shapes.rotateHorizontal(north);
		this.device = device;
	}

	@Override
	public boolean isDevice(Device other) {
		return device.test(other);
	}

	/**
	 * The default state facing the player who places the device, waterlogged when placed in water.
	 *
	 * @param context the placement
	 * @return the placed state, before the device's own properties
	 */
	protected BlockState placed(BlockPlaceContext context) {
		return facingPlayer(context)
				.setValue(WATERLOGGED, Waterlogging.inWater(context));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		Waterlogging.flow(state, level, ticks, pos);
		if (directionToNeighbour == Direction.DOWN && !state.canSurvive(level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return Waterlogging.fluid(state, super.getFluidState(state));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return outline(state);
	}

	/**
	 * The outline of the device in {@code state}, turned to its facing.
	 *
	 * @param state the device's state
	 * @return its outline
	 */
	protected VoxelShape outline(BlockState state) {
		return shapes.get(state.getValue(FACING));
	}
}
