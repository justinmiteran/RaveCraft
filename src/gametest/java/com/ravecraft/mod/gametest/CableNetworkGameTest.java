package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.Facing4;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.cable.graph.CableLimits;
import com.ravecraft.mod.core.cable.graph.ConnectResult;
import com.ravecraft.mod.core.cable.signal.Signals;
import com.ravecraft.mod.core.speaker.HomeSpeakerWood;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.item.AudioCableItem;
import com.ravecraft.mod.registry.HomeSpeakerBlocks;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.CableDrops;
import com.ravecraft.mod.world.cable.CableGraphCodec;
import com.ravecraft.mod.world.cable.CableNetwork;
import com.ravecraft.mod.world.cable.CableSystemChanged;
import com.ravecraft.mod.world.cable.SocketSpeaker;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

/** The cables of a level: what they light, drop, save and send. */
public class CableNetworkGameTest {
	static final BlockPos PLAYER = new BlockPos(1, 2, 1);
	static final BlockPos TOP = new BlockPos(3, 2, 1);
	private static final BlockPos SUB = new BlockPos(5, 2, 1);
	private static final BlockPos OTHER = new BlockPos(1, 2, 4);
	static final int RED = 0xB02E26;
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
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.HOME_SUB, HomeSpeakerWood.OAK), SUB);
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

	static DevicePos core(GameTestHelper h, BlockPos pos) {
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
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP);
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), OTHER);
		Device gone = Device.speaker(SpeakerKind.RUBBER_SUB, Facing4.NORTH);
		Device top = h.getBlockEntity(TOP, LinkedSpeakerBlockEntity.class).device().orElseThrow();
		CableGraph graph = network(h).graph();
		graph.connect(new CableEnd(new SocketRef(core(h, TOP), 0), top),
				new CableEnd(new SocketRef(core(h, SUB), 0), gone), RED, CableLimits.DEFAULT);
		// The graph was changed behind the network's back: a real cable makes it index its devices again.
		link(h, PLAYER, 0, OTHER, 0, Segment.NO_COLOR);
		network(h).chunks().chunkLoaded(ChunkPos.containing(h.absolutePos(SUB)));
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
		network(h).chunks().chunkUnloaded(ChunkPos.containing(h.absolutePos(TOP)));
		h.assertFalse(network(h).isDirty(), "the cables were saved with their chunk");
		h.succeed();
	}

	@GameTest
	public void chainSurvivesASave(GameTestHelper h) {
		chain(h);
		toggle(h);
		Tag saved = CableGraphCodec.GRAPH.encodeStart(NbtOps.INSTANCE, network(h).graph()).getOrThrow();
		CableGraph read = CableGraphCodec.GRAPH.parse(NbtOps.INSTANCE, saved).getOrThrow();
		h.assertValueEqual(new Signals(read).flow(core(h, PLAYER)).speakers(), List.of(core(h, TOP), core(h, SUB)), "speakers read");
		h.assertTrue(network(h).isDirty(), "to be saved");
		h.assertValueEqual(network(h).loadedSpeakers(h.absolutePos(PLAYER)).stream().map(SocketSpeaker::pos).toList(),
				List.of(h.absolutePos(TOP), h.absolutePos(SUB)), "loaded speakers");
		h.succeed();
	}

	@GameTest
	public void clientsGetTheCablesOfADevice(GameTestHelper h) {
		LinkedSpeakerGameTest.place(h, ModBlocks.MEDIA_PLAYER, PLAYER);
		LinkedSpeakerGameTest.place(h, HomeSpeakerBlocks.of(SpeakerKind.BOOKSHELF, HomeSpeakerWood.OAK), TOP);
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
	static <T extends BlockEntity & CableDevice> CableView sent(GameTestHelper h, T server, T client) {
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
		CableSystemChanged.EVENT.register((level, speaker) -> heard.add(speaker));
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

	/** How many cables lie around {@code pos}. */
	static int cablesAround(GameTestHelper h, BlockPos pos) {
		return h.getLevel().getEntities(EntityTypes.ITEM, new AABB(h.absolutePos(pos)).inflate(2), Entity::isAlive)
				.stream().map(ItemEntity::getItem).filter(stack -> stack.is(ModItems.AUDIO_CABLE))
				.mapToInt(ItemStack::getCount).sum();
	}

	static void unplugged(GameTestHelper h, BlockPos host, BlockPos low, BlockPos high) {
		h.assertTrue(network(h).graph().at(new SocketRef(core(h, low), 0)).isEmpty(), "cable unplugged");
		noCableLeft(h, low, high);
		h.assertValueEqual(cablesAround(h, host), 2, "cables dropped at the block");
	}
}
