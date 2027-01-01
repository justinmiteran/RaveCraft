package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.Clicks.click;

import com.ravecraft.mod.block.MixerBlock;
import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.mixer.AuxSettings;
import com.ravecraft.mod.core.mixer.DbStep;
import com.ravecraft.mod.core.mixer.EqBand;
import com.ravecraft.mod.core.mixer.Gate;
import com.ravecraft.mod.core.mixer.MasterSettings;
import com.ravecraft.mod.core.mixer.MatrixSettings;
import com.ravecraft.mod.core.mixer.MixerSettings;
import com.ravecraft.mod.core.mixer.VoieProcessing;
import com.ravecraft.mod.core.mixer.VoieSettings;
import com.ravecraft.mod.network.MixerNetwork;
import com.ravecraft.mod.network.payload.MixerSettingsPayload;
import com.ravecraft.mod.registry.MixerBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;

/** The settings of the mixer blocks: saved in the block and the item, and the Master's following its role. */
public class MixerSettingsGameTest {
	private static final BlockPos LEFT = new BlockPos(3, 2, 1);
	private static final BlockPos MIDDLE = new BlockPos(2, 2, 1);
	private static final BlockPos RIGHT = new BlockPos(1, 2, 1);
	private static final int FAR = 20;
	private static final int FORGED_GAIN = 99;
	private static final int GAIN_BYTE = 9;
	private static final MixerSettings FADED = MixerSettings.DEFAULT.withVoie(0, VoieSettings.DEFAULT.withFader(-5));

	static void mixer(GameTestHelper h, BlockPos pos) {
		h.setBlock(pos.below(), Blocks.STONE);
		h.setBlock(pos, MixerBlocks.ANALOG.defaultBlockState().setValue(MixerBlock.FACING, Direction.NORTH));
	}

	static void digital(GameTestHelper h, BlockPos pos) {
		h.setBlock(pos.below(), Blocks.STONE);
		h.setBlock(pos, MixerBlocks.DIGITAL.defaultBlockState().setValue(MixerBlock.FACING, Direction.NORTH));
	}

	static MixerBlockEntity entity(GameTestHelper h, BlockPos pos) {
		return h.getBlockEntity(pos, MixerBlockEntity.class);
	}

	private static int masterLevel(GameTestHelper h, BlockPos pos) {
		return entity(h, pos).settings().master().levelDb();
	}

	@GameTest
	public void settingsSurviveSaveAndLoad(GameTestHelper h) {
		mixer(h, MIDDLE);
		MixerBlockEntity mixer = entity(h, MIDDLE);
		mixer.apply(FADED);
		CompoundTag tag = mixer.saveWithFullMetadata(h.getLevel().registryAccess());
		MixerBlockEntity copy = new MixerBlockEntity(h.absolutePos(MIDDLE), mixer.getBlockState());
		copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
		h.assertValueEqual(copy.settings(), FADED, "settings saved");
		h.succeed();
	}

	@GameTest
	public void aFreshEntityHasItsModelsSettings(GameTestHelper h) {
		MixerBlockEntity fresh = new MixerBlockEntity(h.absolutePos(MIDDLE), MixerBlocks.DIGITAL.defaultBlockState());
		h.assertValueEqual(fresh.settings(), MixerSettings.defaults(MixerModel.DIGITAL), "settings before any data");
		h.succeed();
	}

	@GameTest
	public void digitalProcessingSurvivesSaveAndLoad(GameTestHelper h) {
		digital(h, MIDDLE);
		VoieProcessing processing = VoieProcessing.DEFAULT.withGate(Gate.DEFAULT.withOn(true))
				.withBand(1, EqBand.fresh(1).withGain(6));
		MixerSettings set = MixerSettings.defaults(MixerModel.DIGITAL)
				.withVoie(0, VoieSettings.DEFAULT.withProcessing(processing));
		MixerBlockEntity mixer = entity(h, MIDDLE);
		mixer.apply(set);
		CompoundTag tag = mixer.saveWithFullMetadata(h.getLevel().registryAccess());
		MixerBlockEntity copy = new MixerBlockEntity(h.absolutePos(MIDDLE), mixer.getBlockState());
		copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
		h.assertValueEqual(copy.settings(), set, "processing saved");
		h.succeed();
	}

	@GameTest
	public void blockWithoutSettingsLoadsDefaults(GameTestHelper h) {
		mixer(h, MIDDLE);
		MixerBlockEntity copy = new MixerBlockEntity(h.absolutePos(MIDDLE), h.getBlockState(MIDDLE));
		copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(),
				new CompoundTag()));
		h.assertValueEqual(copy.settings(), MixerSettings.DEFAULT, "an old block reads the defaults");
		h.succeed();
	}

	@GameTest
	public void brokenBlockKeepsSettingsInItem(GameTestHelper h) {
		mixer(h, MIDDLE);
		entity(h, MIDDLE).apply(FADED);
		h.getLevel().destroyBlock(h.absolutePos(MIDDLE), true);
		List<ItemEntity> drops = h.getEntities(EntityTypes.ITEM, MIDDLE, 2);
		h.assertValueEqual(drops.size(), 1, "one drop");
		ItemStack dropped = drops.getFirst().getItem().copy();
		drops.getFirst().discard();
		h.assertValueEqual(dropped.get(ModDataComponents.MIXER_SETTINGS), FADED, "the drop keeps the settings");
		ServerPlayer player = Clicks.player(h);
		click(h, player, MIDDLE.below(), dropped, false);
		h.assertValueEqual(entity(h, MIDDLE).settings(), FADED, "placed back with its settings");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void masterSettingsFollowTheRole(GameTestHelper h) {
		mixer(h, MIDDLE);
		entity(h, MIDDLE).apply(MixerSettings.DEFAULT.withMaster(MasterSettings.DEFAULT.withLevel(-7)));
		mixer(h, RIGHT);
		h.assertValueEqual(masterLevel(h, RIGHT), -7, "the new Master takes the Master settings");
		h.succeed();
	}

	@GameTest
	public void placedItemDoesNotTakeBackTheMaster(GameTestHelper h) {
		mixer(h, MIDDLE);
		entity(h, MIDDLE).apply(MixerSettings.DEFAULT.withMaster(MasterSettings.DEFAULT.withLevel(-7)));
		h.setBlock(RIGHT.below(), Blocks.STONE);
		ServerPlayer player = Clicks.player(h);
		click(h, player, RIGHT.below(), new ItemStack(MixerBlocks.ANALOG), false);
		h.assertTrue(h.getBlockState(RIGHT).getValue(MixerBlock.MASTER), "the placed block is the Master");
		h.assertValueEqual(masterLevel(h, RIGHT), -7, "its item's settings do not replace the handed Master");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void breakingTheMasterBlockKeepsTheMasterSettings(GameTestHelper h) {
		mixer(h, LEFT);
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		entity(h, RIGHT).apply(MixerSettings.DEFAULT.withMaster(MasterSettings.DEFAULT.withLevel(-7)));
		h.setBlock(RIGHT, Blocks.AIR);
		h.assertTrue(h.getBlockState(MIDDLE).getValue(MixerBlock.MASTER), "the block left on the right is the Master");
		h.assertValueEqual(masterLevel(h, MIDDLE), -7, "it takes the Master settings of the broken block");
		h.succeed();
	}

	@GameTest
	public void splitPieceStartsFromDefaults(GameTestHelper h) {
		mixer(h, LEFT);
		entity(h, LEFT).apply(MixerSettings.DEFAULT.withMaster(MasterSettings.DEFAULT.withLevel(-3)));
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		entity(h, RIGHT).apply(MixerSettings.DEFAULT.withMaster(MasterSettings.DEFAULT.withLevel(-7)));
		h.setBlock(MIDDLE, Blocks.AIR);
		h.assertValueEqual(masterLevel(h, LEFT), 0, "the cut-off piece starts from the defaults");
		h.assertValueEqual(masterLevel(h, RIGHT), -7, "the old Master keeps its settings");
		h.succeed();
	}

	@GameTest
	public void farPlayerCannotSetTheMixer(GameTestHelper h) {
		mixer(h, MIDDLE);
		ServerPlayer player = Clicks.player(h);
		BlockPos at = h.absolutePos(MIDDLE);
		player.setPos(at.getX() + FAR, at.getY(), at.getZ());
		MixerNetwork.receive(player, at, MixerSettings.DEFAULT.withVoie(0, VoieSettings.DEFAULT.withFader(-20)));
		h.assertValueEqual(entity(h, MIDDLE).settings(), MixerSettings.DEFAULT, "too far: unchanged");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void playerReachingTheTableSetsItsFarEnd(GameTestHelper h) {
		mixer(h, LEFT);
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		ServerPlayer player = Clicks.player(h);
		BlockPos right = h.absolutePos(RIGHT);
		player.setPos(right.getX() - 3.5, right.getY(), right.getZ() + 0.5);
		BlockPos left = h.absolutePos(LEFT);
		h.assertFalse(player.isWithinBlockInteractionRange(left, 1.0), "the far end is out of reach");
		MixerNetwork.receive(player, left, MixerSettings.DEFAULT.withVoie(0, VoieSettings.DEFAULT.withFader(-20)));
		h.assertValueEqual(entity(h, LEFT).settings().voies().getFirst().faderDb(), -20,
				"a player at the table sets any of its blocks");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void settingsPacketIsClamped(GameTestHelper h) {
		mixer(h, MIDDLE);
		ServerPlayer player = Clicks.player(h);
		BlockPos at = h.absolutePos(MIDDLE);
		player.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
		MixerSettingsPayload forged = forgedGain(at);
		MixerNetwork.receive(player, forged.pos(), forged.settings());
		h.assertValueEqual(entity(h, MIDDLE).settings().voies().getFirst().gainDb(), VoieSettings.MAX_GAIN,
				"a forged gain is clamped");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/**
	 * A packet whose first voie claims a gain of 99 dB, decoded as the server reads it: the position takes 8 bytes, the
	 * voie count 1, then comes the first voie's gain, one byte for any value below 128.
	 */
	private static MixerSettingsPayload forgedGain(BlockPos at) {
		ByteBuf buf = Unpooled.buffer();
		MixerSettingsPayload.CODEC.encode(buf, new MixerSettingsPayload(at, MixerSettings.DEFAULT));
		buf.setByte(GAIN_BYTE, FORGED_GAIN);
		return MixerSettingsPayload.CODEC.decode(buf);
	}

	@GameTest
	public void addingABlockOnTheLeftKeepsTheSendOnItsAux(GameTestHelper h) {
		mixer(h, MIDDLE);
		mixer(h, RIGHT);
		entity(h, RIGHT).apply(MixerSettings.DEFAULT.withVoie(0, VoieSettings.DEFAULT.withSend(1, -6)));
		mixer(h, LEFT);
		List<Integer> sends = entity(h, RIGHT).settings().voies().get(0).sends();
		h.assertValueEqual(sends.get(2), -6, "the send follows the right block's Aux");
		h.assertValueEqual(sends.get(1), DbStep.OFF, "the middle block's Aux gets nothing");
		h.succeed();
	}

	@GameTest
	public void effectSendsFollowTheirBlock(GameTestHelper h) {
		digital(h, MIDDLE);
		digital(h, RIGHT);
		entity(h, RIGHT).apply(MixerSettings.defaults(MixerModel.DIGITAL)
				.withVoie(0, VoieSettings.DEFAULT.withEffect(2, -6))
				.withAux(0, AuxSettings.DEFAULT.withEffect(3, -9)));
		digital(h, LEFT);
		MixerSettings moved = entity(h, RIGHT).settings();
		h.assertValueEqual(moved.voies().getFirst().effectDb(),
				VoieSettings.DEFAULT.withEffect(4, -6).effectDb(), "the send follows the right block's first effect");
		h.assertValueEqual(moved.auxes().getFirst().effectDb(),
				AuxSettings.DEFAULT.withEffect(5, -9).effectDb(), "the return follows its second effect");
		h.succeed();
	}

	@GameTest
	public void matrixLevelsFollowTheirAux(GameTestHelper h) {
		digital(h, MIDDLE);
		digital(h, RIGHT);
		entity(h, RIGHT).apply(MixerSettings.defaults(MixerModel.DIGITAL)
				.withMatrix(0, MatrixSettings.DEFAULT.withAux(0, -4).withAux(1, -8)));
		digital(h, LEFT);
		h.assertValueEqual(entity(h, RIGHT).settings().matrices().getFirst().auxDb().subList(0, 3),
				List.of(DbStep.OFF, -4, -8), "each level follows its Aux");
		h.succeed();
	}
}
