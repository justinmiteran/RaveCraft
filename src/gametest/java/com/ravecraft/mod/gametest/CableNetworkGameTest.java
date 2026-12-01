package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.Pixels;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.CableEnd;
import com.ravecraft.mod.core.cable.CableGraph;
import com.ravecraft.mod.core.cable.CableLimits;
import com.ravecraft.mod.core.cable.Clip;
import com.ravecraft.mod.core.cable.ClipFace;
import com.ravecraft.mod.core.cable.ConnectResult;
import com.ravecraft.mod.core.cable.Lay;
import com.ravecraft.mod.core.cable.Device;
import com.ravecraft.mod.core.cable.DevicePos;
import com.ravecraft.mod.core.cable.Facing4;
import com.ravecraft.mod.core.cable.Segment;
import com.ravecraft.mod.core.cable.SocketRef;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.CableCodecs;
import com.ravecraft.mod.world.cable.CableDrops;
import com.ravecraft.mod.world.cable.CableNetwork;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The cables of a level: what they light, drop, save and send. */
public class CableNetworkGameTest {
	private static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	private static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos SUB = new BlockPos(5, 2, 1);
	private static final BlockPos OTHER = new BlockPos(1, 2, 4);
	private static final int RED = 0xB02E26;
	private static final int REACH = 8;

	static CableNetwork network(GameTestHelper h) {
		return CableNetwork.get(h.getLevel());
	}

	/** Lays a cable between two sockets, which must work. */
	static void link(GameTestHelper h, BlockPos a, int socketA, BlockPos b, int socketB, int color) {
		ConnectResult result = network(h).connect(h.absolutePos(a), socketA, h.absolutePos(b), socketB, color);
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable from " + a + " to " + b);
	}

	/** Player, top, sub, linked by a red and an undyed cable. */
	private static void chain(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_SUB, SUB);
		link(h, PLAYER, 0, TOP, 0, RED);
		link(h, TOP, 1, SUB, 0, Segment.NO_COLOR);
	}

	private static void toggle(GameTestHelper h) {
		h.getBlockEntity(PLAYER, SpeakerBlockEntity.class).togglePower();
	}

	private static void lit(GameTestHelper h, boolean top, boolean sub) {
		h.assertBlockProperty(TOP, LinkedSpeakerBlock.LIT, top);
		h.assertBlockProperty(SUB, LinkedSpeakerBlock.LIT, sub);
	}

	/** How many cables of {@code color} lie around. */
	static int dropped(GameTestHelper h, int color) {
		return h.getEntities(EntityTypes.ITEM, TOP, REACH).stream().map(ItemEntity::getItem)
				.filter(stack -> stack.is(ModItems.AUDIO_CABLE) && AudioCableItem.color(stack) == color)
				.mapToInt(ItemStack::getCount).sum();
	}

	private static DevicePos core(GameTestHelper h, BlockPos pos) {
		return CableDevice.pos(h.absolutePos(pos));
	}

	private static void noCableLeft(GameTestHelper h, BlockPos... devices) {
		for (BlockPos pos : devices) {
			h.assertFalse(network(h).graph().devices().containsKey(core(h, pos)), pos + " left the graph");
		}
	}

	@GameTest(maxTicks = 40)
	public void ledFollowsThePowerOfThePlayer(GameTestHelper h) {
		chain(h);
		lit(h, false, false);
		toggle(h);
		h.runAfterDelay(2, () -> {
			lit(h, true, true);
			toggle(h);
		});
		h.runAfterDelay(4, () -> {
			lit(h, false, false);
			toggle(h);
		});
		h.runAfterDelay(6, () -> {
			lit(h, true, true);
			Optional<Segment> unplugged = network(h).unplug(h.absolutePos(SUB), 0);
			h.assertValueEqual(unplugged.map(Segment::color), Optional.of(Segment.NO_COLOR), "unplugged cable");
		});
		h.runAfterDelay(8, () -> {
			lit(h, true, false);
			h.succeed();
		});
	}

	@GameTest
	public void brokenSpeakerDropsItsCablesInTheirColours(GameTestHelper h) {
		chain(h);
		h.getLevel().destroyBlock(h.absolutePos(TOP), true);
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(dropped(h, RED), 1, "red cables");
			h.assertValueEqual(dropped(h, Segment.NO_COLOR), 1, "undyed cables");
			noCableLeft(h, PLAYER, TOP, SUB);
			h.succeed();
		});
	}

	@GameTest
	public void replacedByACommandLeavesTheGraph(GameTestHelper h) {
		chain(h);
		h.setBlock(TOP, Blocks.STONE);
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(dropped(h, RED), 1, "red cables");
			h.assertTrue(network(h).loadedSpeakers(h.absolutePos(PLAYER)).isEmpty(), "no speaker left");
			h.succeed();
		});
	}

	@GameTest
	public void replacedWithoutSideEffectsLeavesTheGraph(GameTestHelper h) {
		chain(h);
		h.getLevel().setBlock(h.absolutePos(TOP), Blocks.STONE.defaultBlockState(),
				Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(dropped(h, RED), 1, "red cables");
			noCableLeft(h, PLAYER, TOP, SUB);
			h.succeed();
		});
	}

	@GameTest
	public void missingBlockLeavesOnChunkLoad(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, OTHER);
		Device gone = new Device(Optional.of(SpeakerKind.RUBBER_SUB), Facing4.NORTH, false);
		Device top = h.getBlockEntity(TOP, LinkedSpeakerBlockEntity.class).device().orElseThrow();
		CableGraph graph = network(h).graph();
		graph.connect(new CableEnd(new SocketRef(core(h, TOP), 0), top),
				new CableEnd(new SocketRef(core(h, SUB), 0), gone), RED, CableLimits.DEFAULT);
		// The graph was changed behind the network's back: a real cable makes it index its devices again.
		link(h, PLAYER, 0, OTHER, 0, Segment.NO_COLOR);
		network(h).chunkLoaded(ChunkPos.containing(h.absolutePos(SUB)));
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(dropped(h, RED), 1, "red cables");
			noCableLeft(h, TOP, SUB);
			h.succeed();
		});
	}

	@GameTest
	public void cablesAreSavedWhenTheirChunkUnloads(GameTestHelper h) {
		chain(h);
		h.assertTrue(network(h).isDirty(), "a new cable is to be saved");
		network(h).chunkUnloaded(ChunkPos.containing(h.absolutePos(TOP)));
		h.assertFalse(network(h).isDirty(), "the cables were saved with their chunk");
		h.succeed();
	}

	@GameTest
	public void chainSurvivesASave(GameTestHelper h) {
		chain(h);
		Tag saved = CableCodecs.GRAPH.encodeStart(NbtOps.INSTANCE, network(h).graph()).getOrThrow();
		CableGraph read = CableCodecs.GRAPH.parse(NbtOps.INSTANCE, saved).getOrThrow();
		h.assertValueEqual(read.speakers(core(h, PLAYER)), List.of(core(h, TOP), core(h, SUB)), "speakers read");
		h.assertTrue(network(h).isDirty(), "to be saved");
		h.assertValueEqual(network(h).loadedSpeakers(h.absolutePos(PLAYER)),
				List.of(h.absolutePos(TOP), h.absolutePos(SUB)), "loaded speakers");
		h.succeed();
	}

	@GameTest
	public void clientsGetTheCablesOfADevice(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		link(h, PLAYER, 0, TOP, 0, RED);
		CableView fromPlayer = sent(h, h.getBlockEntity(PLAYER, SpeakerBlockEntity.class),
				new SpeakerBlockEntity(h.absolutePos(PLAYER), h.getBlockState(PLAYER)));
		CableView fromTop = sent(h, h.getBlockEntity(TOP, LinkedSpeakerBlockEntity.class),
				new LinkedSpeakerBlockEntity(h.absolutePos(TOP), h.getBlockState(TOP)));
		h.assertValueEqual(fromPlayer.color(), RED, "colour");
		h.assertValueEqual(fromTop.color(), RED, "colour");
		h.assertValueEqual(fromPlayer.otherEnd(), core(h, TOP), "other end");
		h.assertValueEqual(fromPlayer.from(), fromTop.to(), "end of the cable");
		boolean playerFirst = core(h, PLAYER).compareTo(core(h, TOP)) < 0;
		h.assertValueEqual(fromPlayer.draws(), playerFirst, "drawn by the player");
		h.assertValueEqual(fromTop.draws(), !playerFirst, "drawn by the top");
		h.succeed();
	}

	/** The only cable of a device, as a client reads it from {@code server}. */
	private static <T extends BlockEntity & CableDevice> CableView sent(GameTestHelper h, T server, T client) {
		CompoundTag tag = server.getUpdateTag(h.getLevel().registryAccess());
		client.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
		h.assertValueEqual(client.cables().size(), 1, "cables read");
		return client.cables().getFirst();
	}

	@GameTest
	public void cablesAreNotSavedInTheBlock(GameTestHelper h) {
		chain(h);
		CompoundTag saved = h.getBlockEntity(TOP, LinkedSpeakerBlockEntity.class)
				.saveWithoutMetadata(h.getLevel().registryAccess());
		h.assertFalse(saved.contains("cables"), "cables saved twice");
		h.succeed();
	}

	@GameTest
	public void theListenerHearsOfTheSystemOfAPlayer(GameTestHelper h) {
		chain(h);
		UUID id = h.getBlockEntity(PLAYER, SpeakerBlockEntity.class).data().id();
		List<UUID> heard = new CopyOnWriteArrayList<>();
		CableNetwork.onSystemChanged((level, speaker) -> heard.add(speaker));
		h.runAfterDelay(2, () -> {
			h.assertTrue(heard.contains(id), "told of the new chain");
			heard.clear();
			network(h).unplug(h.absolutePos(SUB), 0);
		});
		h.runAfterDelay(4, () -> {
			h.assertValueEqual(heard.stream().filter(id::equals).count(), 1L, "told once of the shorter chain");
			h.succeed();
		});
	}

	@GameTest
	public void aCableKeepsItsColourAsAnItem(GameTestHelper h) {
		h.assertValueEqual(AudioCableItem.color(CableDrops.stack(RED)), RED, "red cable");
		h.assertValueEqual(AudioCableItem.color(CableDrops.stack(Segment.NO_COLOR)), Segment.NO_COLOR, "undyed cable");
		h.succeed();
	}

	/** A cable hung from {@code top} down to a speaker on a column, held by a clip on a stone at {@code hostY}. */
	private static BlockPos hangClipped(GameTestHelper h, int topY, int hostY) {
		BlockPos low = new BlockPos(1, 2, 1);
		BlockPos high = new BlockPos(1, topY, 1);
		BlockPos host = new BlockPos(1, hostY, 1);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, low);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, high);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		BlockPos at = h.absolutePos(host);
		Clip clip = new Clip(CableDevice.pos(at), ClipFace.UP, new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE,
				at.getZ() + 0.5));
		ConnectResult result = network(h).connect(h.absolutePos(low), 0, h.absolutePos(high), 0, RED, List.of(clip));
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable held by a clip");
		return host;
	}

	/** How many cables lie around {@code pos}. */
	private static int cablesAround(GameTestHelper h, BlockPos pos) {
		return h.getLevel().getEntities(EntityTypes.ITEM, new AABB(h.absolutePos(pos)).inflate(2), Entity::isAlive)
				.stream().map(ItemEntity::getItem).filter(stack -> stack.is(ModItems.AUDIO_CABLE))
				.mapToInt(ItemStack::getCount).sum();
	}

	private static void tightened(GameTestHelper h, BlockPos host, BlockPos low) {
		Optional<Segment> segment = network(h).graph().at(new SocketRef(core(h, low), 0));
		h.assertValueEqual(segment.map(s -> s.clips().size()), Optional.of(0), "clips left on the cable");
		h.assertValueEqual(cablesAround(h, host), 1, "cables dropped at the block");
	}

	private static void unplugged(GameTestHelper h, BlockPos host, BlockPos low, BlockPos high) {
		h.assertTrue(network(h).graph().at(new SocketRef(core(h, low), 0)).isEmpty(), "cable unplugged");
		noCableLeft(h, low, high);
		h.assertValueEqual(cablesAround(h, host), 2, "cables dropped at the block");
	}

	@GameTest(maxTicks = 40)
	public void breakingAClipBlockTightensAShortCable(GameTestHelper h) {
		BlockPos host = hangClipped(h, 12, 7);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		h.runAfterDelay(2, () -> {
			tightened(h, host, new BlockPos(1, 2, 1));
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void breakingAClipBlockUnplugsALongCable(GameTestHelper h) {
		BlockPos host = hangClipped(h, 22, 12);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		h.runAfterDelay(2, () -> {
			unplugged(h, host, new BlockPos(1, 2, 1), new BlockPos(1, 22, 1));
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void clipSurvivesWhenItsBlockIsReplacedBySolid(GameTestHelper h) {
		BlockPos host = hangClipped(h, 22, 12);
		h.getLevel().setBlock(h.absolutePos(host), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
		h.runAfterDelay(2, () -> {
			Optional<Segment> segment = network(h).graph().at(new SocketRef(core(h, new BlockPos(1, 2, 1)), 0));
			h.assertValueEqual(segment.map(s -> s.clips().size()), Optional.of(1), "clips on the cable");
			h.assertValueEqual(cablesAround(h, host), 0, "cables dropped");
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void anExplodedClipBlockCounts(GameTestHelper h) {
		BlockPos host = hangClipped(h, 12, 7);
		BlockPos at = h.absolutePos(host);
		h.getLevel().explode(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3.0F,
				Level.ExplosionInteraction.BLOCK);
		h.runAfterDelay(2, () -> {
			tightened(h, host, new BlockPos(1, 2, 1));
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void aBlockChangeOffTheServerThreadIsIgnored(GameTestHelper h) throws InterruptedException {
		BlockPos host = hangClipped(h, 12, 7);
		BlockPos at = h.absolutePos(host);
		Thread worker = new Thread(() -> CableNetwork.blockChanged(h.getLevel(), at));
		worker.start();
		worker.join();
		// The block goes without the hook, so only the worker's call could have marked it.
		h.getLevel().getChunkAt(at).setBlockState(at, Blocks.AIR.defaultBlockState(), 0);
		h.runAfterDelay(2, () -> {
			Optional<Segment> segment = network(h).graph().at(new SocketRef(core(h, new BlockPos(1, 2, 1)), 0));
			h.assertValueEqual(segment.map(s -> s.clips().size()), Optional.of(1), "clips on the cable");
			h.succeed();
		});
	}

	/** A clip on the top face of a stone placed at {@code host}. */
	private static Clip stoneClip(GameTestHelper h, BlockPos host) {
		h.getLevel().setBlock(h.absolutePos(host), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		BlockPos at = h.absolutePos(host);
		return new Clip(CableDevice.pos(at), ClipFace.UP, new Vec(at.getX() + 0.5, at.getY() + 1 + Pixels.ONE,
				at.getZ() + 0.5));
	}

	@GameTest
	public void clientsSeeALooseCable(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		Clip clip = stoneClip(h, new BlockPos(1, 4, 1));
		ConnectResult result = network(h).leave(h.absolutePos(PLAYER), 0, RED, List.of(clip));
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable left hanging");
		CableView view = sent(h, h.getBlockEntity(PLAYER, SpeakerBlockEntity.class),
				new SpeakerBlockEntity(h.absolutePos(PLAYER), h.getBlockState(PLAYER)));
		h.assertTrue(view.loose(), "the view is loose");
		h.assertTrue(view.draws(), "the device draws its loose cable");
		h.assertValueEqual(view.otherEnd(), core(h, PLAYER), "other end");
		h.assertValueEqual(view.to(), clip.spot(), "the free end");
		h.assertValueEqual(view.clips(), List.of(clip), "clips");
		h.succeed();
	}

	@GameTest
	public void theNetworkResumesAndRejoinsALooseEnd(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, TOP);
		Clip clip = stoneClip(h, new BlockPos(2, 4, 1));
		network(h).leave(h.absolutePos(PLAYER), 0, RED, List.of(clip));
		SocketRef player = new SocketRef(core(h, PLAYER), 0);
		h.assertTrue(network(h).clipAt(h.absolutePos(new BlockPos(2, 4, 1)), Direction.UP, new Vec3(
				clip.spot().x() + 0.05, clip.spot().y(), clip.spot().z())).isPresent(), "the clip is aimed at");
		h.assertTrue(network(h).clipAt(h.absolutePos(new BlockPos(2, 4, 1)), Direction.UP, new Vec3(
				clip.spot().x() + 0.5, clip.spot().y(), clip.spot().z())).isEmpty(), "too far from the clip");
		Lay lay = new Lay(new SocketRef(core(h, TOP), 0), RED, List.of());
		ConnectResult result = network(h).join(h.absolutePos(TOP), 0, lay, player);
		h.assertValueEqual(result, ConnectResult.CONNECTED, "rejoined");
		h.assertTrue(network(h).graph().loose(player).isEmpty(), "no loose end left");
		h.assertTrue(network(h).graph().at(player).isPresent(), "a complete cable");
		h.succeed();
	}

	@GameTest
	public void theNetworkResumesALooseEnd(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		Clip clip = stoneClip(h, new BlockPos(2, 4, 1));
		network(h).leave(h.absolutePos(PLAYER), 0, RED, List.of(clip));
		SocketRef player = new SocketRef(core(h, PLAYER), 0);
		h.assertValueEqual(network(h).resume(player).map(cable -> cable.clips()), Optional.of(List.of(clip)),
				"cable resumed");
		h.assertTrue(network(h).graph().loose(player).isEmpty(), "no loose end left");
		h.assertTrue(network(h).resume(player).isEmpty(), "nothing to resume twice");
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void breakingAClipBlockOfALongCableLeavesTwoLooseEnds(GameTestHelper h) {
		BlockPos low = new BlockPos(1, 2, 1);
		BlockPos high = new BlockPos(1, 22, 1);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, low);
		LinkedSpeakerGameTest.place(h, ModBlocks.RUBBER_TOP, high);
		Clip first = stoneClip(h, new BlockPos(1, 5, 1));
		Clip middle = stoneClip(h, new BlockPos(1, 11, 1));
		Clip last = stoneClip(h, new BlockPos(1, 20, 1));
		ConnectResult result = network(h).connect(h.absolutePos(low), 0, h.absolutePos(high), 0, RED,
				List.of(first, middle, last));
		h.assertValueEqual(result, ConnectResult.CONNECTED, "cable held by three clips");
		h.getLevel().setBlock(h.absolutePos(new BlockPos(1, 11, 1)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		h.runAfterDelay(2, () -> {
			h.assertValueEqual(network(h).graph().loose(new SocketRef(core(h, low), 0)).map(c -> c.clips()),
					Optional.of(List.of(first)), "loose end at the low device");
			h.assertValueEqual(network(h).graph().loose(new SocketRef(core(h, high), 0)).map(c -> c.clips()),
					Optional.of(List.of(last)), "loose end at the high device");
			h.assertValueEqual(cablesAround(h, new BlockPos(1, 11, 1)), 0, "cables dropped at the block");
			h.succeed();
		});
	}
}
