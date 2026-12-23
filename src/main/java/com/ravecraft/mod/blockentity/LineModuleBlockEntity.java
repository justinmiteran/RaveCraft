package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.LineModuleBlock;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.speaker.ColumnAngles;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.world.audio.LinkedSpeaker;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableView;
import com.ravecraft.mod.world.speaker.LineColumns;
import com.ravecraft.mod.world.speaker.PlacedLineModule;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A placed line array module: its angle step, and its cables when it is the head of its column. */
public class LineModuleBlockEntity extends BlockEntity implements CableDevice, LinkedSpeaker, PlacedLineModule {
	private static final String STEP_KEY = "step";
	private static final int LAST_STEP = ColumnAngles.STEPS_DEG.size() - 1;

	private int step;
	private List<CableView> cables = List.of();

	/**
	 * A module level with the one above it.
	 *
	 * @param pos where the block stands
	 * @param state the block's state
	 */
	public LineModuleBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LINE_MODULE, pos, state);
	}

	@Override
	public SpeakerKind kind() {
		return SpeakerKind.LINE_ARRAY;
	}

	@Override
	public Vec3 soundCentre() {
		return Vec3.atCenterOf(worldPosition);
	}

	@Override
	public int step() {
		return step;
	}

	@Override
	public void setStep(int step) {
		this.step = Math.clamp(step, 0, LAST_STEP);
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
			LineColumns.refresh(level, worldPosition);
		}
	}

	@Override
	public void show(boolean head, int aim) {
		BlockState state = getBlockState().setValue(LineModuleBlock.HEAD, head).setValue(LineModuleBlock.AIM, aim);
		if (level != null && state != getBlockState()) {
			level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public List<CableView> cables() {
		return CableDevice.cables(this, cables);
	}

	/** Its cables drop. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		CableDevice.removed(this);
	}

	/** Only the head of a column has sockets. */
	@Override
	public Optional<Device> device() {
		BlockState state = getBlockState();
		return state.getValue(LineModuleBlock.HEAD)
				? Optional.of(Device.speaker(kind(), CableDevice.facing(state.getValue(LineModuleBlock.FACING))))
				: Optional.empty();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt(STEP_KEY, step);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		step = Math.clamp(input.getIntOr(STEP_KEY, 0), 0, LAST_STEP);
		cables = CableDevice.received(input);
	}

	/** The client needs the step for the angle screen, and the cables to draw them. */
	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return CableDevice.send(this, saveCustomOnly(registries));
	}
}
