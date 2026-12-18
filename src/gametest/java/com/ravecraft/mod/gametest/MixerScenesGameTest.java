package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.MixerSettingsGameTest.digital;
import static com.ravecraft.mod.gametest.MixerSettingsGameTest.entity;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.EffectSettings;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.Scene;
import com.ravecraft.mod.core.mixer.Scenes;
import com.ravecraft.mod.core.mixer.VoieSettings;
import com.ravecraft.mod.network.MixerNetwork;
import com.ravecraft.mod.network.payload.MixerScenePayload;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.cable.MixerScenes;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;

/** The scenes of a digital table: saved, called back, and following the block that is the Master. */
public class MixerScenesGameTest {
	private static final BlockPos FIRST = new BlockPos(4, 2, 1);
	private static final BlockPos SECOND = new BlockPos(3, 2, 1);
	private static final BlockPos THIRD = new BlockPos(2, 2, 1);
	private static final BlockPos FOURTH = new BlockPos(1, 2, 1);
	private static final int MEMORY = 2;
	private static final int FAR = 20;

	private static MixerSettings faded(int db) {
		return MixerSettings.defaults(MixerModel.DIGITAL).withVoie(0, VoieSettings.DEFAULT.withFader(db));
	}

	private static int fader(GameTestHelper h, BlockPos pos) {
		return entity(h, pos).settings().voies().getFirst().faderDb();
	}

	private static List<Integer> faders(GameTestHelper h, BlockPos... blocks) {
		return Arrays.stream(blocks).map(pos -> fader(h, pos)).toList();
	}

	/** A table of three blocks, told apart by their first fader, whose third memory holds it. */
	private static void savedTable(GameTestHelper h) {
		digital(h, FIRST);
		digital(h, SECOND);
		digital(h, THIRD);
		entity(h, FIRST).apply(faded(-1).withEffect(1, EffectSettings.fresh(1).withReturn(-8)));
		entity(h, SECOND).apply(faded(-2));
		entity(h, THIRD).apply(faded(-3).withMaster(MasterSettings.DEFAULT.withLevel(-7).withDca(1, -9)));
		h.assertTrue(MixerScenes.save(h.getLevel(), h.absolutePos(FIRST), MEMORY), "saved from any block");
		h.assertTrue(MixerScenes.rename(h.getLevel(), h.absolutePos(THIRD), MEMORY, "Live"), "renamed");
	}

	private static void flatten(GameTestHelper h, BlockPos... blocks) {
		for (BlockPos pos : blocks) {
			entity(h, pos).apply(MixerSettings.defaults(MixerModel.DIGITAL));
		}
	}

	private static boolean recall(GameTestHelper h, BlockPos pos) {
		return MixerScenes.recall(h.getLevel(), h.absolutePos(pos), MEMORY);
	}

	private static ItemStack broken(GameTestHelper h, BlockPos pos) {
		h.getLevel().destroyBlock(h.absolutePos(pos), true);
		List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, pos, 2);
		h.assertValueEqual(drops.size(), 1, "one drop");
		ItemStack dropped = drops.getFirst().getItem().copy();
		drops.getFirst().discard();
		return dropped;
	}

	private static void place(GameTestHelper h, BlockPos pos, ItemStack stack) {
		h.setBlock(pos.below(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		Clicks.click(h, player, pos.below(), stack, false);
		SharedQueueGameTest.leave(h, player);
	}

	private static MixerBlockEntity read(GameTestHelper h, BlockPos pos, CompoundTag tag) {
		MixerBlockEntity copy = new MixerBlockEntity(h.absolutePos(pos), h.getBlockState(pos));
		copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
		return copy;
	}

	@GameTest
	public void aSceneComesBackOnTheWholeTable(GameTestHelper h) {
		savedTable(h);
		List<MixerSettings> saved = List.of(entity(h, FIRST).settings(), entity(h, SECOND).settings(),
				entity(h, THIRD).settings());
		flatten(h, FIRST, SECOND, THIRD);
		h.assertTrue(recall(h, SECOND), "called back from any block");
		h.assertValueEqual(List.of(entity(h, FIRST).settings(), entity(h, SECOND).settings(), entity(h, THIRD).settings()),
				saved, "the whole table as saved");
		h.succeed();
	}

	@GameTest
	public void aSaveHoldsTheLastSettingsReceived(GameTestHelper h) {
		digital(h, SECOND);
		ServerPlayer player = Clicks.player(h);
		BlockPos at = h.absolutePos(SECOND);
		player.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
		MixerNetwork.receive(player, at, faded(-11));
		MixerNetwork.receiveScene(player, new MixerScenePayload(at, MixerScenePayload.Action.SAVE, 0, ""));
		MixerNetwork.receive(player, at, faded(-22));
		MixerNetwork.receiveScene(player, new MixerScenePayload(at, MixerScenePayload.Action.RENAME, 0, "Solo"));
		h.assertValueEqual(entity(h, SECOND).scenes().get(0).name(), "Solo", "renamed");
		MixerNetwork.receiveScene(player, new MixerScenePayload(at, MixerScenePayload.Action.RECALL, 0, ""));
		h.assertValueEqual(fader(h, SECOND), -11, "the fader sent just before the save");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void scenesSurviveSaveAndLoad(GameTestHelper h) {
		savedTable(h);
		MixerBlockEntity copy = read(h, THIRD, entity(h, THIRD).saveWithFullMetadata(h.getLevel().registryAccess()));
		h.assertValueEqual(copy.scenes(), entity(h, THIRD).scenes(), "scenes saved");
		h.assertFalse(copy.scenes().none(), "one scene at least");
		h.succeed();
	}

	@GameTest
	public void aBrokenMasterKeepsItsScenes(GameTestHelper h) {
		savedTable(h);
		Scenes scenes = entity(h, THIRD).scenes();
		ItemStack dropped = broken(h, THIRD);
		h.assertValueEqual(dropped.get(ModDataComponents.MIXER_SCENES), scenes, "the drop keeps the scenes");
		h.assertTrue(entity(h, SECOND).scenes().none(), "the new Master starts without scenes");
		place(h, THIRD, dropped);
		h.assertValueEqual(entity(h, THIRD).scenes(), scenes, "placed back with its scenes");
		flatten(h, FIRST, SECOND, THIRD);
		recall(h, FIRST);
		h.assertValueEqual(faders(h, FIRST, SECOND, THIRD), List.of(-1, -2, -3), "each block its settings");
		h.succeed();
	}

	@GameTest
	public void aBlockWithoutScenesHasNoneOnItsItem(GameTestHelper h) {
		savedTable(h);
		h.assertFalse(broken(h, FIRST).has(ModDataComponents.MIXER_SCENES), "nothing to keep: it still stacks");
		h.succeed();
	}

	@GameTest
	public void scenesFollowTheRole(GameTestHelper h) {
		savedTable(h);
		digital(h, FOURTH);
		h.assertTrue(entity(h, THIRD).scenes().none(), "the old Master has none left");
		Scene handed = entity(h, FOURTH).scenes().get(MEMORY);
		h.assertValueEqual(handed.name(), "Live", "the new Master has them");
		flatten(h, FIRST, SECOND, THIRD, FOURTH);
		entity(h, FOURTH).apply(faded(-20));
		h.assertTrue(recall(h, FOURTH), "called back");
		h.assertValueEqual(faders(h, FIRST, SECOND, THIRD, FOURTH), List.of(-1, -2, -3, -20), "each block its settings");
		h.assertValueEqual(entity(h, FOURTH).settings().master().levelDb(), -7, "the Master settings of the scene");
		h.succeed();
	}

	@GameTest
	public void theItemsScenesDoNotReplaceTheTables(GameTestHelper h) {
		savedTable(h);
		ItemStack other = new ItemStack(MixerBlocks.DIGITAL);
		other.set(ModDataComponents.MIXER_SCENES, Scenes.EMPTY.with(0, Scene.of("Other", List.of(faded(-30)))));
		place(h, FOURTH, other);
		h.assertValueEqual(entity(h, FOURTH).scenes().get(MEMORY).name(), "Live", "the table's scenes");
		h.assertFalse(entity(h, FOURTH).scenes().get(0).filled(), "not the item's");
		h.succeed();
	}

	@GameTest
	public void aSplitKeepsTheScenesWithTheOldMaster(GameTestHelper h) {
		savedTable(h);
		h.setBlock(SECOND, Blocks.AIR);
		h.assertTrue(entity(h, FIRST).scenes().none(), "the piece cut off has none");
		h.assertTrue(entity(h, THIRD).scenes().get(MEMORY).filled(), "the old Master keeps them");
		flatten(h, THIRD);
		recall(h, THIRD);
		h.assertValueEqual(fader(h, THIRD), -3, "its own settings come back");
		h.succeed();
	}

	@GameTest
	public void scenesReachAMasterThatWasAlreadyOne(GameTestHelper h) {
		digital(h, FIRST);
		digital(h, SECOND);
		entity(h, FIRST).apply(faded(-1));
		entity(h, SECOND).apply(faded(-2));
		MixerScenes.save(h.getLevel(), h.absolutePos(FIRST), MEMORY);
		digital(h, FOURTH);
		digital(h, THIRD);
		h.assertTrue(entity(h, SECOND).scenes().none(), "the old Master no longer holds them");
		flatten(h, FIRST, SECOND, THIRD, FOURTH);
		h.assertTrue(recall(h, FOURTH), "the joined table has the scenes");
		h.assertValueEqual(faders(h, FIRST, SECOND), List.of(-1, -2), "each block its own");
		h.succeed();
	}

	@GameTest
	public void breakingInCreativeDropsTheScenes(GameTestHelper h) {
		savedTable(h);
		ServerPlayer player = Clicks.player(h);
		player.setGameMode(GameType.CREATIVE);
		player.gameMode.destroyBlock(h.absolutePos(FIRST));
		h.assertValueEqual(h.getEntities(EntityTypes.ITEM, FIRST, 2).size(), 0, "nothing for a block without scenes");
		Scenes scenes = entity(h, THIRD).scenes();
		player.gameMode.destroyBlock(h.absolutePos(THIRD));
		List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, THIRD, 2);
		h.assertValueEqual(drops.size(), 1, "one drop");
		h.assertValueEqual(drops.getFirst().getItem().get(ModDataComponents.MIXER_SCENES), scenes, "with the scenes");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void replacingKeepsTheName(GameTestHelper h) {
		savedTable(h);
		flatten(h, FIRST);
		MixerScenes.save(h.getLevel(), h.absolutePos(FIRST), MEMORY);
		Scene scene = entity(h, THIRD).scenes().get(MEMORY);
		h.assertValueEqual(scene.name(), "Live", "the name stays");
		h.assertValueEqual(scene.blocks().getFirst(), entity(h, FIRST).settings(), "the settings are the new ones");
		h.succeed();
	}

	@GameTest
	public void aBadRequestChangesNothing(GameTestHelper h) {
		savedTable(h);
		Scenes scenes = entity(h, THIRD).scenes();
		BlockPos at = h.absolutePos(THIRD);
		for (int memory : new int[]{-1, Scenes.COUNT, 99}) {
			h.assertFalse(MixerScenes.save(h.getLevel(), at, memory), "no memory " + memory);
			h.assertFalse(MixerScenes.recall(h.getLevel(), at, memory), "no memory " + memory);
			h.assertFalse(MixerScenes.rename(h.getLevel(), at, memory, "x"), "no memory " + memory);
		}
		h.assertFalse(MixerScenes.recall(h.getLevel(), at, 0), "an empty memory is not called back");
		h.assertFalse(MixerScenes.rename(h.getLevel(), at, 0, "x"), "an empty memory has no name");
		ServerPlayer player = Clicks.player(h);
		player.setPos(at.getX() + FAR, at.getY(), at.getZ());
		MixerNetwork.receiveScene(player, new MixerScenePayload(at, MixerScenePayload.Action.SAVE, 0, ""));
		SharedQueueGameTest.leave(h, player);
		h.assertValueEqual(entity(h, THIRD).scenes(), scenes, "unchanged");
		h.succeed();
	}

	@GameTest
	public void anAnalogTableHasNoScenes(GameTestHelper h) {
		MixerSettingsGameTest.mixer(h, SECOND);
		h.assertFalse(MixerScenes.save(h.getLevel(), h.absolutePos(SECOND), 0), "refused");
		h.assertFalse(MixerScenes.save(h.getLevel(), h.absolutePos(FOURTH), 0), "no mixer there");
		h.assertTrue(entity(h, SECOND).scenes().none(), "nothing saved");
		h.succeed();
	}

	@GameTest
	public void clientsReceiveOnlyTheNames(GameTestHelper h) {
		savedTable(h);
		CompoundTag sent = entity(h, THIRD).getUpdateTag(h.getLevel().registryAccess());
		h.assertTrue(sent.contains("scene_labels"), "the names are sent");
		h.assertFalse(sent.contains("scenes"), "the settings are not");
		h.assertValueEqual(read(h, THIRD, sent).sceneLabels().get(MEMORY), new Scenes.Label(true, "Live"), "read by the client");
		h.assertValueEqual(read(h, FIRST, entity(h, FIRST).getUpdateTag(h.getLevel().registryAccess())).sceneLabels(),
				Scenes.EMPTY.labels(), "empty memories elsewhere");
		h.succeed();
	}
}
