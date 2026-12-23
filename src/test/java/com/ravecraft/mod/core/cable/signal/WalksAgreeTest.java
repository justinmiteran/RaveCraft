package com.ravecraft.mod.core.cable.signal;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.amp.AmpMode;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.GraphFixture;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * {@link SignalFlow} and {@link MixPaths} agree: every speaker that sounds has a path, and every speaker with a path is
 * known to the flow, sounding or muted. Mixers face north: the block with the lowest x of a row is the Master.
 */
class WalksAgreeTest {
	private static final DevicePos PLAYER = at(0);
	private static final MixerModel ANALOG = MixerModel.ANALOG;
	private static final MixerModel DIGITAL = MixerModel.DIGITAL;

	private static DevicePos at(int x) {
		return new DevicePos(x, 0, 0);
	}

	/** A graph to build, with a name for the report. */
	private record Case(String name, Consumer<GraphFixture> build) {
		@Override
		public String toString() {
			return name;
		}
	}

	private static void put(GraphFixture store, int x, Device device) {
		store.putDevice(at(x), device);
	}

	private static void cable(GraphFixture store, int x0, int s0, int x1, int s1) {
		store.plugSegment(new Segment(new SocketRef(at(x0), s0), new SocketRef(at(x1), s1), Segment.NO_COLOR));
	}

	private static Device bookshelf() {
		return Device.speaker(SpeakerKind.BOOKSHELF, Facing4.NORTH);
	}

	private static Device top() {
		return Device.speaker(SpeakerKind.RUBBER_TOP, Facing4.NORTH);
	}

	private static Device amp(AmpSettings settings, AmpTrips trips) {
		return Device.amplifier(AmpModel.COMPACT, Facing4.NORTH, settings, trips);
	}

	private static Device mixer(MixerModel model) {
		return Device.mixer(model, Facing4.NORTH);
	}

	/** A player, both outputs into an amp at 2 whose outputs feed passive tops at 4 and 6. */
	private static Consumer<GraphFixture> ampCase(AmpSettings settings, AmpTrips trips) {
		return store -> {
			put(store, 2, amp(settings, trips));
			put(store, 4, top());
			put(store, 6, top());
			cable(store, 0, 0, 2, 0);
			cable(store, 0, 1, 2, 1);
			cable(store, 2, 2, 4, 0);
			cable(store, 2, 3, 6, 0);
		};
	}

	/** A table of {@code model} at 10, the player on voie 1, {@code out} socket into a bookshelf at 4. */
	private static Consumer<GraphFixture> tableCase(MixerModel model, int out) {
		return store -> {
			put(store, 10, mixer(model));
			put(store, 4, bookshelf());
			cable(store, 0, 0, 10, 0);
			cable(store, 10, out, 4, 0);
		};
	}

	static Stream<Case> cases() {
		return Stream.of(
				new Case("speakers in a chain", store -> {
					put(store, 2, bookshelf());
					put(store, 4, bookshelf());
					put(store, 6, top());
					cable(store, 0, 0, 2, 0);
					cable(store, 2, 1, 4, 0);
					cable(store, 4, 1, 6, 0);
				}),
				new Case("amp in stereo", ampCase(AmpSettings.DEFAULT, AmpTrips.NONE)),
				new Case("amp in parallel", ampCase(AmpSettings.DEFAULT.withMode(0, AmpMode.PARALLEL), AmpTrips.NONE)),
				new Case("amp bridged", ampCase(AmpSettings.DEFAULT.withMode(0, AmpMode.BRIDGED), AmpTrips.NONE)),
				new Case("amp off", ampCase(AmpSettings.DEFAULT.withOn(false), AmpTrips.NONE)),
				new Case("amp protected", ampCase(AmpSettings.DEFAULT, AmpTrips.NONE.with(0))),
				new Case("table Master", tableCase(ANALOG, ANALOG.plan().socket(Port.MASTER_OUT, 0, Side.LEFT))),
				new Case("table Aux", tableCase(ANALOG, ANALOG.plan().socket(Port.AUX_OUT, 0, Side.NONE))),
				new Case("table Matrix", tableCase(DIGITAL, DIGITAL.plan().socket(Port.MATRIX_OUT, 0, Side.LEFT))),
				new Case("amp into a table", store -> {
					tableCase(ANALOG, ANALOG.plan().socket(Port.MASTER_OUT, 0, Side.LEFT)).accept(store);
					put(store, 2, amp(AmpSettings.DEFAULT, AmpTrips.NONE));
					put(store, 9, mixer(ANALOG));
					cable(store, 0, 1, 2, 1);
					cable(store, 2, 3, 9, 0);
				}),
				new Case("processor between a Master and an amp", store -> {
					put(store, 10, mixer(ANALOG));
					put(store, 12, Device.processor(Facing4.NORTH, ProcessorSettings.DEFAULT));
					put(store, 2, amp(AmpSettings.DEFAULT, AmpTrips.NONE));
					put(store, 4, top());
					cable(store, 0, 0, 10, 0);
					cable(store, 10, ANALOG.plan().socket(Port.MASTER_OUT, 0, Side.LEFT), 12, 0);
					cable(store, 12, 2, 2, 0);
					cable(store, 2, 2, 4, 0);
				}),
				new Case("splitter", store -> {
					put(store, 2, Device.splitter(Facing4.NORTH));
					put(store, 4, bookshelf());
					put(store, 6, top());
					cable(store, 0, 0, 2, 0);
					cable(store, 2, 1, 4, 0);
					cable(store, 2, 4, 6, 0);
				}),
				new Case("two tables", store -> {
					put(store, 10, mixer(ANALOG));
					put(store, 20, mixer(ANALOG));
					put(store, 4, bookshelf());
					cable(store, 0, 0, 10, 0);
					cable(store, 10, ANALOG.plan().socket(Port.AUX_OUT, 0, Side.NONE), 20, 0);
					cable(store, 20, ANALOG.plan().socket(Port.MASTER_OUT, 0, Side.LEFT), 4, 0);
				}),
				new Case("five tables", store -> {
					put(store, 4, bookshelf());
					for (int table = 1; table <= 5; table++) {
						put(store, table * 10, mixer(ANALOG));
						cable(store, (table - 1) * 10, table == 1 ? 0 : ANALOG.plan().socket(Port.MASTER_OUT, 0, Side.LEFT), table * 10, 0);
					}
					cable(store, 50, ANALOG.plan().socket(Port.MASTER_OUT, 0, Side.LEFT), 4, 0);
				}),
				new Case("loop", store -> {
					put(store, 10, mixer(ANALOG));
					put(store, 4, bookshelf());
					cable(store, 0, 0, 10, 0);
					cable(store, 10, ANALOG.plan().socket(Port.AUX_OUT, 0, Side.NONE), 10, 2);
					cable(store, 10, ANALOG.plan().socket(Port.MASTER_OUT, 0, Side.LEFT), 4, 0);
				}));
	}

	@ParameterizedTest
	@MethodSource("cases")
	void theWalksAgree(Case wiring) {
		CableGraph graph = new CableGraph();
		GraphFixture store = new GraphFixture(graph);
		store.putDevice(PLAYER, Device.player(Facing4.NORTH, true));
		wiring.build().accept(store);
		Flow flow = SignalFlow.from(graph, PLAYER);
		Map<DevicePos, List<MixPath>> paths = MixPaths.of(graph, PLAYER);
		for (DevicePos speaker : flow.speakers()) {
			assertTrue(paths.containsKey(speaker), wiring + ": " + speaker + " sounds without a path");
		}
		Set<DevicePos> known = new HashSet<>(flow.speakers());
		known.addAll(flow.muted().keySet());
		for (DevicePos speaker : paths.keySet()) {
			assertTrue(known.contains(speaker), wiring + ": " + speaker + " has a path the flow does not know");
		}
	}
}
