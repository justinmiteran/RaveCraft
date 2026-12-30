package com.ravecraft.mod.gametest;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import static com.ravecraft.mod.gametest.PortableSpeakerGameTest.powerOn;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.audio.SpeakerHandle;
import com.ravecraft.mod.world.audio.SpeakerHost;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** Where a portable speaker can stand, water, and the host of a placed speaker. */
public class PortableSpeakerPlacementGameTest {
	/** Far enough from every test for nothing else to keep the chunk loaded. */
	private static final int FAR = 1600;
	@GameTest
	public void speakerNeedsSupportBelow(GameTestHelper h) {
		BlockPos floating = new BlockPos(1, 4, 1);
		h.assertTrue(!ModBlocks.PORTABLE_SPEAKER.defaultBlockState().canSurvive(h.getLevel(), h.absolutePos(floating)),
				"cannot stand in mid-air");
		BlockPos support = new BlockPos(1, 1, 1);
		BlockPos pos = support.above();
		h.setBlock(support, Blocks.STONE);
		h.setBlock(pos, ModBlocks.PORTABLE_SPEAKER);
		powerOn(h, pos);
		SpeakerData before = h.getBlockEntity(pos, SpeakerBlockEntity.class).data();
		h.getLevel().destroyBlock(h.absolutePos(support), false);
		h.assertBlockNotPresent(ModBlocks.PORTABLE_SPEAKER, pos);
		var drops = h.getEntities(EntityTypes.ITEM, pos, 2);
		h.assertTrue(!drops.isEmpty(), "speaker dropped when its support broke");
		h.assertValueEqual(drops.getFirst().getItem().get(ModDataComponents.SPEAKER), before, "dropped data");
		h.succeed();
	}

	@GameTest
	public void speakerDoesNotStack(GameTestHelper h) {
		h.assertValueEqual(new ItemStack(ModBlocks.PORTABLE_SPEAKER).getMaxStackSize(), 1, "max stack size");
		h.succeed();
	}

	/** Places a fresh speaker item on the stone floor below {@code pos}, as a survival player would. */
	private static void placeSpeaker(GameTestHelper h, BlockPos pos) {
		ItemStack stack = new ItemStack(ModBlocks.PORTABLE_SPEAKER);
		Player player = h.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		h.setBlock(pos.below(), Blocks.STONE);
		h.placeAt(player, stack, pos.below(), Direction.UP);
	}

	@GameTest
	public void placingInWaterWaterlogsSpeaker(GameTestHelper h) {
		BlockPos pos = new BlockPos(1, 2, 1);
		h.setBlock(pos, Blocks.WATER);
		placeSpeaker(h, pos);
		h.assertBlockProperty(pos, BlockStateProperties.WATERLOGGED, true);
		h.assertTrue(h.getBlockState(pos).getFluidState().is(Fluids.WATER), "speaker holds water");
		h.succeed();
	}

	@GameTest
	public void placingInAirLeavesSpeakerDry(GameTestHelper h) {
		BlockPos pos = new BlockPos(1, 2, 1);
		placeSpeaker(h, pos);
		h.assertBlockProperty(pos, BlockStateProperties.WATERLOGGED, false);
		h.assertTrue(h.getBlockState(pos).getFluidState().isEmpty(), "dry speaker has no fluid");
		h.succeed();
	}

	@GameTest
	public void breakingWaterloggedSpeakerLeavesWater(GameTestHelper h) {
		BlockPos pos = new BlockPos(1, 2, 1);
		h.setBlock(pos, Blocks.WATER);
		placeSpeaker(h, pos);
		h.getLevel().destroyBlock(h.absolutePos(pos), true);
		h.assertBlockPresent(Blocks.WATER, pos);
		h.succeed();
	}

	@GameTest
	public void placedSpeakerHasBlockHost(GameTestHelper h) {
		BlockPos pos = new BlockPos(1, 1, 1);
		h.setBlock(pos, ModBlocks.PORTABLE_SPEAKER);
		SpeakerBlockEntity be = h.getBlockEntity(pos, SpeakerBlockEntity.class);
		SpeakerHosts.of(h.getLevel().getServer()).placed(be);
		SpeakerHandle handle = SpeakerHosts.of(h.getLevel().getServer()).handle(be.data().id()).orElse(null);
		h.assertTrue(handle != null, "handle present");
		h.assertValueEqual(handle.host(), new SpeakerHost.Block(h.getLevel().dimension(), h.absolutePos(pos)), "block host");
		h.assertValueEqual(handle.position(), Vec3.atCenterOf(h.absolutePos(pos)), "block centre");
		h.succeed();
	}

	@GameTest
	public void secondBlockWithSameIdGetsNewId(GameTestHelper h) {
		BlockPos a = new BlockPos(1, 1, 1);
		BlockPos b = new BlockPos(3, 1, 1);
		h.setBlock(a, ModBlocks.PORTABLE_SPEAKER);
		h.setBlock(b, ModBlocks.PORTABLE_SPEAKER);
		SpeakerBlockEntity first = h.getBlockEntity(a, SpeakerBlockEntity.class);
		SpeakerBlockEntity second = h.getBlockEntity(b, SpeakerBlockEntity.class);
		QueueEntry entry = new QueueEntry(UUID.randomUUID(), UUID.randomUUID(), "Track", "track");
		first.setData(first.data().withQueue(SpeakerQueue.EMPTY.add(List.of(entry))));
		SpeakerHosts.of(h.getLevel().getServer()).placed(first);
		second.setData(first.data());
		SpeakerHosts.of(h.getLevel().getServer()).placed(second);
		h.assertTrue(!second.data().id().equals(first.data().id()), "duplicate got a new id");
		h.assertValueEqual(second.data().queue(), first.data().queue(), "queue kept");
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(Speakers.idAt(h, h.absolutePos(b))), "duplicate not playing");
		h.assertTrue(SpeakerHosts.of(h.getLevel().getServer()).handle(second.data().id()).isPresent(), "new id hosted");
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void brokenBlockHostExpires(GameTestHelper h) {
		BlockPos pos = new BlockPos(1, 1, 1);
		h.setBlock(pos, ModBlocks.PORTABLE_SPEAKER);
		SpeakerBlockEntity be = h.getBlockEntity(pos, SpeakerBlockEntity.class);
		SpeakerHosts.of(h.getLevel().getServer()).placed(be);
		UUID id = be.data().id();
		SpeakerHosts.of(h.getLevel().getServer()).removed(be);
		h.runAfterDelay(21, () -> {
			h.assertTrue(SpeakerHosts.of(h.getLevel().getServer()).handle(id).isEmpty(), "host expired");
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void replacedConstructionIdIsForgotten(GameTestHelper h) {
		BlockPos pos = new BlockPos(1, 1, 1);
		h.setBlock(pos, ModBlocks.PORTABLE_SPEAKER); // BLOCK_ENTITY_LOAD registers the construction id
		SpeakerBlockEntity be = h.getBlockEntity(pos, SpeakerBlockEntity.class);
		UUID constructionId = be.data().id();
		h.assertTrue(SpeakerHosts.of(h.getLevel().getServer()).isTracked(constructionId), "construction id registered on load");
		UUID newId = UUID.randomUUID();
		be.setData(be.data().withId(newId));
		SpeakerHosts.of(h.getLevel().getServer()).placed(be);
		// Dropped at once, with no grace that would later expire with this block as its last host.
		h.assertFalse(SpeakerHosts.of(h.getLevel().getServer()).isTracked(constructionId), "construction id forgotten");
		h.runAfterDelay(21, () -> {
			h.assertFalse(SpeakerHosts.of(h.getLevel().getServer()).isTracked(constructionId), "construction id still forgotten");
			h.assertTrue(SpeakerHosts.of(h.getLevel().getServer()).handle(newId).isPresent(), "new id hosted");
			h.succeed();
		});
	}

	/**
	 * A player walks away from a playing speaker and comes straight back: its chunk unloads and loads again before the
	 * speaker counts as lost.
	 *
	 * @param h the test
	 */
	@GameTest(maxTicks = 200)
	public void aPlayingSpeakerSurvivesAQuickReloadOfItsChunk(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos far = h.absolutePos(BlockPos.ZERO).offset(FAR, 0, 0);
		int x = SectionPos.blockToSectionCoord(far.getX());
		int z = SectionPos.blockToSectionCoord(far.getZ());
		level.setChunkForced(x, z, true);
		level.setBlock(far, ModBlocks.PORTABLE_SPEAKER.defaultBlockState(), Block.UPDATE_ALL);
		SpeakerBlockEntity speaker = (SpeakerBlockEntity) level.getBlockEntity(far);
		speaker.togglePower();
		UUID id = speaker.data().id();
		ServerPlayer owner = h.makeMockServerPlayerInLevel();
		Vec3 away = owner.position();
		owner.setPos(Vec3.atCenterOf(far));
		CarriedSpeakerGameTest.play(h, owner, id);
		owner.setPos(away);
		level.setChunkForced(x, z, false);
		h.onEachTick(() -> {
			if (speaker.isRemoved()) {
				level.setChunkForced(x, z, true);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(speaker.isRemoved(), "the chunk unloaded");
			h.assertTrue(SpeakerHosts.of(level.getServer()).handle(id).isPresent(), "the speaker is found again");
			h.assertTrue(SpeakerPlayback.of(level.getServer()).isPlaying(id), "still playing");
			level.setChunkForced(x, z, false);
		});
	}
}
