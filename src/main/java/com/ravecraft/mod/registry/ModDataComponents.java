package com.ravecraft.mod.registry;

import com.mojang.serialization.Codec;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.component.AmpCodecs;
import com.ravecraft.mod.component.MixerCodecs;
import com.ravecraft.mod.component.ProcessorCodecs;
import com.ravecraft.mod.component.SceneCodecs;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.Scenes;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.speaker.HoistLinks;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

/**
 * Data components: a speaker's data, whether a linked speaker has its grille, an amplifier's settings, a
 * mixer's settings and scenes, a system processor's settings, the hoists of a remote.
 */
public final class ModDataComponents {
	public static final DataComponentType<SpeakerData> SPEAKER = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			RaveCraft.id("speaker"),
			DataComponentType.<SpeakerData>builder()
					.persistent(SpeakerData.CODEC)
					.networkSynchronized(SpeakerData.STREAM_CODEC)
					.build());

	/** Whether a top or a sub has its grille. */
	public static final DataComponentType<Boolean> GRILLE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			RaveCraft.id("grille"),
			DataComponentType.<Boolean>builder()
					.persistent(Codec.BOOL)
					.networkSynchronized(ByteBufCodecs.BOOL)
					.build());

	/** What is set on an amplifier, kept by its item. */
	public static final DataComponentType<AmpSettings> AMP_SETTINGS = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			RaveCraft.id("amp_settings"),
			DataComponentType.<AmpSettings>builder()
					.persistent(AmpCodecs.SETTINGS)
					.networkSynchronized(AmpCodecs.SETTINGS_STREAM)
					.build());

	/** What is set on a system processor, kept by its item. */
	public static final DataComponentType<ProcessorSettings> PROCESSOR_SETTINGS = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			RaveCraft.id("processor_settings"),
			DataComponentType.<ProcessorSettings>builder()
					.persistent(ProcessorCodecs.SETTINGS)
					.networkSynchronized(ProcessorCodecs.SETTINGS_STREAM)
					.build());

	/** What is set on a mixer block, kept by its item. */
	public static final DataComponentType<MixerSettings> MIXER_SETTINGS = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			RaveCraft.id("mixer_settings"),
			DataComponentType.<MixerSettings>builder()
					.persistent(MixerCodecs.SETTINGS)
					.networkSynchronized(MixerCodecs.SETTINGS_STREAM)
					.build());

	/** The scenes of a digital mixer table, kept by the item of its Master block; absent when there are none. */
	public static final DataComponentType<Scenes> MIXER_SCENES = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			RaveCraft.id("mixer_scenes"),
			DataComponentType.<Scenes>builder()
					.persistent(SceneCodecs.SCENES)
					.networkSynchronized(SceneCodecs.SCENES_STREAM)
					.build());

	/** The hoists linked to a remote; absent when none was ever linked. */
	public static final DataComponentType<List<GlobalPos>> HOISTS = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			RaveCraft.id("hoists"),
			DataComponentType.<List<GlobalPos>>builder()
					.persistent(GlobalPos.CODEC.sizeLimitedListOf(HoistLinks.MAX))
					.networkSynchronized(GlobalPos.STREAM_CODEC.apply(ByteBufCodecs.list(HoistLinks.MAX))
							.map(List::copyOf, Function.identity()))
					.build());

	private ModDataComponents() {
	}

	/** Forces class loading, hence registration. */
	public static void init() {
	}
}
