package com.ravecraft.mod.registry;

import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.blockentity.LineModuleBlockEntity;
import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.blockentity.MachineBlockEntity;
import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.blockentity.ProcessorBlockEntity;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.blockentity.SplitterBlockEntity;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Block entity types. */
public final class ModBlockEntities {
	/** Every block with a queue, whatever its kind; keeps the portable's id so existing worlds load unchanged. */
	public static final BlockEntityType<SpeakerBlockEntity> SPEAKER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, RaveCraft.id("portable_speaker"),
			new BlockEntityType<>(SpeakerBlockEntity::new, Set.copyOf(ModBlocks.sources())));

	/** Every linked speaker block, whatever its kind. */
	public static final BlockEntityType<LinkedSpeakerBlockEntity> LINKED_SPEAKER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, RaveCraft.id("linked_speaker"),
			new BlockEntityType<>(LinkedSpeakerBlockEntity::new, Set.copyOf(ModBlocks.linkedSpeakers())));

	/** The line array module. */
	public static final BlockEntityType<LineModuleBlockEntity> LINE_MODULE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, RaveCraft.id("line_array_module"),
			new BlockEntityType<>(LineModuleBlockEntity::new, Set.of(LineArrayBlocks.MODULE)));

	/** Both amplifiers. */
	public static final BlockEntityType<AmplifierBlockEntity> AMPLIFIER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, RaveCraft.id("amplifier"),
			new BlockEntityType<>(AmplifierBlockEntity::new, Set.copyOf(AmpBlocks.all())));

	/** The system processor. */
	public static final BlockEntityType<ProcessorBlockEntity> PROCESSOR = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, RaveCraft.id("system_processor"),
			new BlockEntityType<>(ProcessorBlockEntity::new, Set.of(AmpBlocks.SYSTEM_PROCESSOR)));

	/** The line splitter. */
	public static final BlockEntityType<SplitterBlockEntity> SPLITTER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, RaveCraft.id("line_splitter"),
			new BlockEntityType<>(SplitterBlockEntity::new, Set.of(AmpBlocks.LINE_SPLITTER)));

	/** Every mixer block. */
	public static final BlockEntityType<MixerBlockEntity> MIXER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, RaveCraft.id("mixer"),
			new BlockEntityType<>(MixerBlockEntity::new, Set.copyOf(MixerBlocks.all())));

	/** Every machine block, whatever its kind. */
	public static final BlockEntityType<MachineBlockEntity> MACHINE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, RaveCraft.id("machine"),
			new BlockEntityType<>(MachineBlockEntity::new, Set.copyOf(ModBlocks.machines())));

	private ModBlockEntities() {
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
