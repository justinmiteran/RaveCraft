package com.ravecraft.mod.world.cable;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.RaveCraft;
import com.ravecraft.mod.component.AmpCodecs;
import com.ravecraft.mod.component.CoreCodecs;
import com.ravecraft.mod.component.ProcessorCodecs;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.SavedCables;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * How the cables of a level are saved: its devices, segments and loose cables, built from the value codecs of
 * {@link CableCodecs}. What cannot be read is left out, without losing the rest.
 */
public final class CableGraphCodec {
	/** The model and settings of an amplifier; whether it is on is saved as {@code powered}. */
	private static final Codec<Device.Amplifier> AMP = RecordCodecBuilder.create(i -> i.group(
			CableCodecs.AMP_MODEL.fieldOf("model").forGetter(Device.Amplifier::model),
			AmpCodecs.SETTINGS_FIELDS.forGetter(Device.Amplifier::settings))
			.apply(i, (model, settings) -> new Device.Amplifier(model, Facing4.NORTH, settings, AmpTrips.NONE)));

	/**
	 * A device: an amplifier if it has an amplifier part, a mixer or a processor if it has their part, a speaker if it
	 * has a kind, a splitter if marked so, else a media player.
	 */
	private static final Codec<Placed> PLACED = RecordCodecBuilder.create(i -> i.group(
			CoreCodecs.POS.fieldOf("pos").forGetter(Placed::pos),
			CableCodecs.KIND.optionalFieldOf("kind").forGetter(p -> p.device.kind()),
			AMP.optionalFieldOf("amplifier").forGetter(Placed::amplifier),
			CableCodecs.MIXER_MODEL.optionalFieldOf("mixer").forGetter(Placed::mixer),
			ProcessorCodecs.SETTINGS.optionalFieldOf("processor").forGetter(Placed::processor),
			Codec.BOOL.optionalFieldOf("splitter", false).forGetter(p -> p.device instanceof Device.Splitter),
			CableCodecs.FACING.fieldOf("facing").forGetter(p -> p.device.facing()),
			Codec.BOOL.optionalFieldOf("powered", false).forGetter(p -> p.device.powered()),
			Codec.INT.optionalFieldOf("place", 0).forGetter(Placed::place))
			.apply(i, (pos, kind, amp, mixer, processor, splitter, facing, powered, place) -> new Placed(pos,
					amp.<Device>map(a -> Device.amplifier(a.model(), facing, a.settings().withOn(powered)))
							.or(() -> mixer.map(model -> Device.mixer(model, facing)))
							.or(() -> processor.map(settings -> Device.processor(facing, settings)))
							.or(() -> kind.map(model -> Device.speaker(model, facing, place)))
							.orElseGet(() -> splitter ? Device.splitter(facing) : Device.player(facing, powered)))));

	/** The cables of a level and the devices they link. */
	public static final Codec<CableGraph> GRAPH = RecordCodecBuilder.create(i -> i.group(
			readable(PLACED).optionalFieldOf("devices", List.of()).forGetter(CableGraphCodec::placed),
			readable(CableCodecs.SEGMENT).optionalFieldOf("cables", List.of()).forGetter(graph -> List.copyOf(graph.all())),
			readable(CableCodecs.LOOSE).optionalFieldOf("loose", List.of())
					.forGetter(graph -> List.copyOf(graph.loose().all())))
			.apply(i, CableGraphCodec::restore));

	private CableGraphCodec() {
	}

	/** A device and its place. */
	private record Placed(DevicePos pos, Device device) {
		/** The amplifier part saved for an amplifier, empty for any other device. */
		Optional<Device.Amplifier> amplifier() {
			return device instanceof Device.Amplifier amp ? Optional.of(amp) : Optional.empty();
		}

		Optional<MixerModel> mixer() {
			return device instanceof Device.Mixer mixer ? Optional.of(mixer.model()) : Optional.empty();
		}

		/** The place saved for a speaker, 0 for any other device. */
		int place() {
			return device instanceof Device.Speaker speaker ? speaker.place() : 0;
		}

		Optional<ProcessorSettings> processor() {
			return device instanceof Device.Processor processor ? Optional.of(processor.settings()) : Optional.empty();
		}
	}


	private static List<Placed> placed(CableGraph graph) {
		return graph.devices().entrySet().stream().map(e -> new Placed(e.getKey(), e.getValue())).toList();
	}

	private static CableGraph restore(List<Placed> placed, List<Segment> segments, List<LooseCable> loose) {
		Map<DevicePos, Device> devices = placed.stream()
				.collect(Collectors.toMap(Placed::pos, Placed::device, (first, second) -> first));
		CableGraph graph = SavedCables.restore(devices, segments, loose);
		if (graph.loose().all().size() < loose.size()) {
			RaveCraft.LOGGER.warn("Skipped {} loose cables the saved cables cannot hold", loose.size() - graph.loose().all().size());
		}
		return graph;
	}

	/** A list that leaves out the elements it cannot read. */
	private static <T> Codec<List<T>> readable(Codec<T> element) {
		return Codec.either(element, Codec.PASSTHROUGH).listOf().xmap(
				list -> list.stream().peek(CableGraphCodec::warnIfUnreadable).flatMap(value -> value.left().stream()).toList(),
				list -> list.stream().map(value -> Either.<T, Dynamic<?>>left(value)).toList());
	}

	private static void warnIfUnreadable(Either<?, Dynamic<?>> value) {
		value.right().ifPresent(dynamic -> RaveCraft.LOGGER.warn("Skipped a cable entry that cannot be read: {}", dynamic));
	}
}
