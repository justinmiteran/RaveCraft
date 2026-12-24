package com.ravecraft.mod.gametest;

import com.ravecraft.mod.block.BumperBlock;
import com.ravecraft.mod.block.LineArrayBlock;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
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
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** The mod's blocks copied by a structure block and placed turned. */
public class StructureRotationGameTest {
	private static final BlockPos FROM = new BlockPos(2, 2, 1);
	private static final BlockPos TO = new BlockPos(4, 2, 5);

	/** Copies {@code size} blocks from {@link #FROM} to {@link #TO}, turned by {@code rotation} round the first one. */
	private static void copy(GameTestHelper h, Vec3i size, Rotation rotation) {
		StructureTemplate template = new StructureTemplate();
		template.fillFromWorld(h.getLevel(), h.absolutePos(FROM), size, false, List.of());
		BlockPos to = h.absolutePos(TO);
		template.placeInWorld(h.getLevel(), to, to, new StructurePlaceSettings().setRotation(rotation),
				h.getLevel().getRandom(), Block.UPDATE_ALL);
	}

	@GameTest
	public void aTurnedSubKeepsBothHalves(GameTestHelper h) {
		SharedQueueGameTest.leave(h, RaveWallGameTest.ready(h));
		RaveWallGameTest.place(h, RaveBlocks.SUB, FROM.east(), Direction.NORTH);
		for (Rotation rotation : Rotation.values()) {
			copy(h, new Vec3i(2, 1, 1), rotation);
			BlockPos main = TO.offset(StructureTemplate.transform(new BlockPos(1, 0, 0), Mirror.NONE, rotation, BlockPos.ZERO));
			RaveWallGameTest.assertHalves(h, RaveBlocks.SUB, main, TO);
			h.assertBlockProperty(main, LinkedSpeakerBlock.FACING, rotation.rotate(Direction.NORTH));
			h.setBlock(main, Blocks.AIR);
		}
		h.succeed();
	}

	@GameTest
	public void aTurnedColumnFacesTheWayOfItsBumper(GameTestHelper h) {
		h.setBlock(FROM.above(2), Blocks.STONE);
		h.setBlock(FROM.above(), LineArrayBlocks.BUMPER);
		h.setBlock(FROM, LineArrayBlocks.SPEAKER.defaultBlockState().setValue(LineArrayBlock.PLACE, 1));
		copy(h, new Vec3i(1, 3, 1), Rotation.CLOCKWISE_90);
		h.assertBlockProperty(TO, LinkedSpeakerBlock.FACING, Direction.EAST);
		h.assertBlockProperty(TO.above(), BumperBlock.FACING, Direction.EAST);
		h.succeed();
	}
}
