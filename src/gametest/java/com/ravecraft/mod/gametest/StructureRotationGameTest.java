package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.registry.LineArrayBlocks;
import com.ravecraft.mod.registry.RaveBlocks;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** The mod's blocks copied by a structure block and placed turned. */
public class StructureRotationGameTest {
	private static final BlockPos FROM = new BlockPos(2, 2, 0);
	private static final BlockPos TO = new BlockPos(4, 2, 4);

	/**
	 * Copies {@code size} blocks from {@link #FROM} to {@link #TO} as a structure block does, turned by {@code rotation}
	 * round the first one, checks that each is there and turned, and clears them.
	 */
	private static void assertCopied(GameTestHelper h, Vec3i size, Rotation rotation) {
		StructureTemplate template = new StructureTemplate();
		template.fillFromWorld(h.getLevel(), h.absolutePos(FROM), size, false, List.of());
		BlockPos to = h.absolutePos(TO);
		template.placeInWorld(h.getLevel(), to, to, new StructurePlaceSettings().setRotation(rotation),
				h.getLevel().getRandom(), Block.UPDATE_CLIENTS);
		List<BlockPos> cells = BlockPos.betweenClosedStream(BlockPos.ZERO, BlockPos.ZERO.offset(size).offset(-1, -1, -1))
				.map(BlockPos::immutable).toList();
		for (BlockPos cell : cells) {
			h.assertValueEqual(h.getBlockState(turned(cell, rotation)), h.getBlockState(FROM.offset(cell)).rotate(rotation),
					"block " + cell + " turned by " + rotation);
		}
		cells.forEach(cell -> h.setBlock(turned(cell, rotation), Blocks.AIR));
	}

	private static BlockPos turned(BlockPos cell, Rotation rotation) {
		return TO.offset(StructureTemplate.transform(cell, Mirror.NONE, rotation, BlockPos.ZERO));
	}

	@GameTest
	public void aTurnedWallKeepsEveryHalf(GameTestHelper h) {
		RaveWallGameTest.floor(h);
		// Two subs, a third one across them like a brick, two mids and a high.
		RaveWallGameTest.place(h, RaveBlocks.SUB, FROM.east(), Direction.NORTH);
		RaveWallGameTest.place(h, RaveBlocks.SUB, FROM.east(3), Direction.NORTH);
		RaveWallGameTest.place(h, RaveBlocks.SUB, FROM.offset(2, 1, 0), Direction.NORTH);
		h.setBlock(FROM.offset(1, 2, 0), RaveBlocks.MID);
		h.setBlock(FROM.offset(2, 2, 0), RaveBlocks.MID);
		RaveWallGameTest.place(h, RaveBlocks.HIGH, FROM.offset(2, 3, 0), Direction.NORTH);
		h.assertBlockPresent(RaveBlocks.HIGH, FROM.offset(1, 3, 0));
		for (Rotation rotation : Rotation.values()) {
			assertCopied(h, new Vec3i(4, 4, 1), rotation);
		}
		h.succeed();
	}

	@GameTest
	public void aTurnedColumnTurnsWithWhatHoldsIt(GameTestHelper h) {
		h.setBlock(FROM.above(3), Blocks.STONE);
		h.setBlock(FROM.above(2), LineArrayBlocks.HOIST);
		h.setBlock(FROM.above(), LineArrayBlocks.BUMPER);
		h.setBlock(FROM, LineArrayBlocks.SPEAKER.defaultBlockState().setValue(LineArrayBlock.PLACE, 1));
		for (int up = 0; up <= 2; up++) {
			h.assertValueEqual(h.getBlockState(FROM.above(up)).rotate(Rotation.CLOCKWISE_90)
					.getValue(BlockStateProperties.HORIZONTAL_FACING), Direction.EAST, "facing of block " + up);
		}
		assertCopied(h, new Vec3i(1, 4, 1), Rotation.CLOCKWISE_90);
		h.succeed();
	}
}
