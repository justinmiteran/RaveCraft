package com.ravecraft.mod.blockentity;

import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.ModBlockEntities;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.audio.LinkedSpeaker;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableView;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A placed top or sub: the colour of its grille, which is also that of a rave speaker's inside, and its name. */
public class LinkedSpeakerBlockEntity extends BlockEntity implements FabricTinted, CableDevice, LinkedSpeaker {
	private static final String COLOR_KEY = "color";
	private static final String NAME_KEY = "CustomName";

	/** Dye applied to the grille, or null when undyed; without its grille, only a rave speaker has one. */
	private @Nullable DyedItemColor color;
	private @Nullable Component customName;
	private List<CableView> cables = List.of();

	/**
	 * A speaker with an undyed grille, unnamed.
	 *
	 * @param pos where the block stands
	 * @param state the block's state
	 */
	public LinkedSpeakerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LINKED_SPEAKER, pos, state);
	}

	@Override
	public SpeakerKind kind() {
		return getBlockState().getBlock() instanceof LinkedSpeakerBlock block ? block.kind() : SpeakerKind.RUBBER_TOP;
	}

	@Override
	public @Nullable DyedItemColor dyedColor() {
		return color;
	}

	@Override
	public int fabricColor() {
		return color != null ? color.rgb() : defaultColor();
	}

	@Override
	public Vec3 soundCentre() {
		return getBlockState().getBlock() instanceof LinkedSpeakerBlock block
				? block.soundCentre(worldPosition, getBlockState()) : Vec3.atCenterOf(worldPosition);
	}

	private int defaultColor() {
		return getBlockState().getBlock() instanceof LinkedSpeakerBlock block
				? block.defaultColor(getBlockState()) : LinkedSpeakerBlock.DEFAULT_COLOR;
	}

	/**
	 * Dyes the speaker (null: undyed, or its grille taken off) and sends it to the clients tracking the chunk.
	 *
	 * @param color the new dye, or null
	 */
	public void setDyedColor(@Nullable DyedItemColor color) {
		this.color = color;
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/**
	 * The grille of this speaker as an item, in its dye; an undyed grille comes off undyed, whatever the speaker's
	 * default colour.
	 *
	 * @return one grille
	 */
	public ItemStack grille() {
		ItemStack stack = new ItemStack(ModItems.SPEAKER_GRILLE);
		if (color != null) {
			stack.set(DataComponents.DYED_COLOR, color);
		}
		return stack;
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

	@Override
	public Optional<Device> device() {
		return Optional.of(Device.speaker(kind(), facing(),
				getBlockState().getValueOrElse(LineArrayBlock.PLACE, ColumnRules.GROUND)));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable(COLOR_KEY, DyedItemColor.CODEC, color);
		output.storeNullable(NAME_KEY, ComponentSerialization.CODEC, customName);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		DyedItemColor previous = color;
		color = input.read(COLOR_KEY, DyedItemColor.CODEC).orElse(null);
		customName = parseCustomNameSafe(input, NAME_KEY);
		cables = CableDevice.received(input);
		// The tint is baked into the chunk mesh: rebuild it when the server sends a new colour.
		if (level != null && level.isClientSide() && !Objects.equals(previous, color)) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		color = kind().isRave() || getBlockState().getValue(LinkedSpeakerBlock.GRILLE)
				? components.get(DataComponents.DYED_COLOR) : null;
		customName = components.get(DataComponents.CUSTOM_NAME);
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		components.set(ModDataComponents.GRILLE, getBlockState().getValue(LinkedSpeakerBlock.GRILLE));
		if (color != null) {
			components.set(DataComponents.DYED_COLOR, color);
		}
		if (customName != null) {
			components.set(DataComponents.CUSTOM_NAME, customName);
		}
	}

	@Override
	public void removeComponentsFromTag(ValueOutput output) {
		output.discard(COLOR_KEY);
		output.discard(NAME_KEY);
	}

	/** The client needs the colour to tint the grille, or the inside of a rave speaker. */
	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return CableDevice.send(this, saveCustomOnly(registries));
	}
}
