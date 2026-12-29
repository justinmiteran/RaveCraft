package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CableNetworkGameTest.link;
import static com.ravecraft.mod.gametest.HoistLiftGameTest.cable;
import static com.ravecraft.mod.gametest.HoistLiftGameTest.shape;

import com.mojang.authlib.GameProfile;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.speaker.HoistLinks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The hoist remote: what it links, what it moves, and what makes it refuse. */
public class HoistRemoteGameTest {
	private static final BlockPos FIRST = new BlockPos(3, 6, 4);
	private static final BlockPos SECOND = FIRST.west(2);
	private static final BlockPos STONE = new BlockPos(6, 2, 4);
	private static final BlockPos STAND = new BlockPos(6, 2, 1);
	private static final int SPEAKERS = 2;
	private static final int WAIT = 10;
	/** Ticks between two clicks of a held button. */
	private static final int HELD = 4;
	private static final int UNLOADED = 5000;

	/** An online player in survival who remembers the last message shown to them. */
	private static final class Reader extends ServerPlayer {
		private Component read = Component.empty();

		private Reader(GameTestHelper h, CommonListenerCookie cookie) {
			super(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		}

		@Override
		public void sendOverlayMessage(Component message) {
			read = message;
			super.sendOverlayMessage(message);
		}
	}

	/** A player near two columns of two speakers, each under one block of chain, with room to come down. */
	private static Reader ready(GameTestHelper h) {
		h.setBlock(STONE, Blocks.STONE);
		for (BlockPos hoist : List.of(FIRST, SECOND)) {
			ChainHoistGameTest.hoisted(h, hoist, 1, SPEAKERS);
			h.setBlock(hoist.below(SPEAKERS + 3), Blocks.AIR);
		}
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "remote-player"), false);
		Reader player = new Reader(h, cookie);
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.setPos(Vec3.atBottomCenterOf(h.absolutePos(STAND)));
		return player;
	}

	private static GlobalPos at(GameTestHelper h, BlockPos hoist) {
		return GlobalPos.of(h.getLevel().dimension(), h.absolutePos(hoist));
	}

	private static ItemStack remote(GlobalPos... hoists) {
		ItemStack remote = new ItemStack(ModItems.HOIST_REMOTE);
		remote.set(ModDataComponents.HOISTS, List.of(hoists));
		return remote;
	}

	private static List<GlobalPos> links(ItemStack remote) {
		return remote.getOrDefault(ModDataComponents.HOISTS, List.of());
	}

	/** Lets the wait of the last click go by. */
	private static void rest(Reader player) {
		IntStream.range(0, WAIT).forEach(tick -> player.getCooldowns().tick());
	}

	/** Clicks a motor with the remote once the last click is over. */
	private static void clickHoist(GameTestHelper h, Reader player, BlockPos hoist, ItemStack remote, boolean sneaking) {
		rest(player);
		Clicks.click(h, player, hoist, remote, sneaking);
	}

	/** Clicks the stone once the last step is over: the block ignores the remote, so the game then uses it. */
	private static void use(GameTestHelper h, Reader player, ItemStack remote, boolean down) {
		rest(player);
		player.read = Component.empty();
		InteractionResult onBlock = Clicks.click(h, player, STONE, remote, down);
		h.assertValueEqual(onBlock, InteractionResult.PASS, "click on the stone");
		player.setShiftKeyDown(down);
		player.gameMode.useItem(player, h.getLevel(), remote, InteractionHand.MAIN_HAND);
		player.setShiftKeyDown(false);
	}

	private static void said(GameTestHelper h, Reader player, String key, Object... args) {
		h.assertValueEqual(player.read, Component.translatable("message.ravecraft." + key, args), "message");
	}

	private static void chains(GameTestHelper h, int first, int second) {
		shape(h, FIRST, first, SPEAKERS);
		shape(h, SECOND, second, SPEAKERS);
	}

	/** A click moves nothing, says why and keeps the links. */
	private static void refused(GameTestHelper h, Reader player, ItemStack remote, String key) {
		List<GlobalPos> before = links(remote);
		use(h, player, remote, false);
		said(h, player, key);
		chains(h, 1, 1);
		h.assertValueEqual(links(remote), before, "links after " + key);
	}

	@GameTest
	public void linksAndUnlinks(GameTestHelper h) {
		Reader player = ready(h);
		ItemStack remote = new ItemStack(ModItems.HOIST_REMOTE);
		use(h, player, remote, false);
		said(h, player, "hoist_remote.none");
		h.assertFalse(player.getCooldowns().isOnCooldown(remote), "no wait without a link");

		clickHoist(h, player, FIRST, remote, false);
		said(h, player, "hoist_remote.linked", 1, HoistLinks.MAX);
		clickHoist(h, player, SECOND, remote, true);
		said(h, player, "hoist_remote.linked", 2, HoistLinks.MAX);
		h.assertValueEqual(links(remote), List.of(at(h, FIRST), at(h, SECOND)), "both linked");
		clickHoist(h, player, FIRST, remote, false);
		said(h, player, "hoist_remote.linked", 1, HoistLinks.MAX);
		h.assertValueEqual(links(remote), List.of(at(h, SECOND)), "the second left");
		chains(h, 1, 1);

		ItemStack full = remote(IntStream.range(0, HoistLinks.MAX).mapToObj(i -> at(h, STONE.above(i))).toArray(GlobalPos[]::new));
		clickHoist(h, player, FIRST, full, false);
		said(h, player, "hoist_remote.full", HoistLinks.MAX);
		h.assertValueEqual(links(full).size(), HoistLinks.MAX, "links of a full remote");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void aHeldClickLinksOnce(GameTestHelper h) {
		Reader player = ready(h);
		ItemStack remote = new ItemStack(ModItems.HOIST_REMOTE);
		// The first click links, the second unlinks; the game repeats a held click every 4 ticks.
		for (int linked : new int[] {1, 0}) {
			clickHoist(h, player, FIRST, remote, false);
			h.assertValueEqual(links(remote).size(), linked, "links after a click");
			IntStream.range(0, HELD).forEach(tick -> player.getCooldowns().tick());
			Clicks.click(h, player, FIRST, remote, false);
			player.gameMode.useItem(player, h.getLevel(), remote, InteractionHand.MAIN_HAND);
			h.assertValueEqual(links(remote).size(), linked, "links while the click is held");
		}
		chains(h, 1, 1);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void linksFromTheOffHand(GameTestHelper h) {
		Reader player = ready(h);
		ItemStack remote = new ItemStack(ModItems.HOIST_REMOTE);
		player.setItemInHand(InteractionHand.OFF_HAND, remote);
		h.assertValueEqual(Clicks.click(h, player, FIRST, ItemStack.EMPTY, false), InteractionResult.PASS, "empty main hand");
		Clicks.clickWith(h, player, FIRST, InteractionHand.OFF_HAND);
		h.assertValueEqual(links(remote), List.of(at(h, FIRST)), "linked from the off hand");
		chains(h, 1, 1);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void remoteMovesTwoCabledColumns(GameTestHelper h) {
		Reader player = ready(h);
		BlockPos first = FIRST.below(3);
		BlockPos second = SECOND.below(3);
		link(h, first, 1, second, 0, Segment.NO_COLOR);
		ItemStack remote = remote(at(h, FIRST), at(h, SECOND));
		use(h, player, remote, false);
		chains(h, 0, 0);
		h.assertValueEqual(cable(h, first.above(), 1), cable(h, second.above(), 0), "cable of the raised columns");
		use(h, player, remote, true);
		chains(h, 1, 1);
		h.assertValueEqual(cable(h, first, 1), cable(h, second, 0), "cable of the lowered columns");
		h.assertValueEqual(player.read, Component.empty(), "no message for a step");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void remoteMovesAllOrNone(GameTestHelper h) {
		Reader player = ready(h);
		h.setBlock(SECOND.below(SPEAKERS + 3), Blocks.STONE);
		ItemStack remote = remote(at(h, FIRST), at(h, SECOND));
		use(h, player, remote, true);
		said(h, player, "hoist.blocked");
		chains(h, 1, 1);
		h.assertValueEqual(links(remote).size(), 2, "links");
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void brokenHoistIsUnlinked(GameTestHelper h) {
		Reader player = ready(h);
		ItemStack remote = remote(at(h, SECOND), at(h, FIRST), at(h, STONE));
		h.setBlock(SECOND, Blocks.AIR);
		use(h, player, remote, false);
		said(h, player, "hoist_remote.gone");
		shape(h, FIRST, 1, SPEAKERS);
		h.assertValueEqual(links(remote), List.of(at(h, FIRST)), "the one still there");
		use(h, player, remote, false);
		shape(h, FIRST, 0, SPEAKERS);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/**
	 * A link out of reach does not keep a broken hoist nearby linked, or two of them far apart would lock the remote.
	 *
	 * @param h the test
	 */
	@GameTest
	public void brokenHoistIsUnlinkedDespiteAFarOne(GameTestHelper h) {
		Reader player = ready(h);
		GlobalPos far = at(h, STAND.south(UNLOADED));
		ItemStack remote = remote(far, at(h, SECOND), at(h, FIRST));
		h.setBlock(SECOND, Blocks.AIR);
		use(h, player, remote, false);
		said(h, player, "hoist_remote.gone");
		h.assertValueEqual(links(remote), List.of(far, at(h, FIRST)), "only the broken one is unlinked");
		use(h, player, remote, false);
		said(h, player, "hoist_remote.out_of_reach");
		h.assertValueEqual(links(remote), List.of(far, at(h, FIRST)), "the far one stays linked");
		shape(h, FIRST, 1, SPEAKERS);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void refusesFarAndForbidden(GameTestHelper h) {
		Reader player = ready(h);
		ItemStack remote = remote(at(h, FIRST), at(h, SECOND));
		Vec3 near = player.position();
		Vec3 centre = Vec3.atCenterOf(h.absolutePos(FIRST));
		player.setPos(centre.add(HoistLinks.RANGE + 1, 0, 0));
		refused(h, player, remote, "hoist_remote.out_of_reach");
		player.setPos(near);

		GlobalPos elsewhere = GlobalPos.of(Level.NETHER, h.absolutePos(SECOND));
		refused(h, player, remote(at(h, FIRST), elsewhere), "hoist_remote.out_of_reach");

		player.setGameMode(GameType.ADVENTURE);
		refused(h, player, remote, "hoist_remote.forbidden");
		player.setGameMode(GameType.SURVIVAL);

		player.setPos(centre.add(HoistLinks.RANGE, 0, 0));
		use(h, player, remote(at(h, FIRST)), false);
		chains(h, 0, 1);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	/**
	 * A hoist in a chunk that is not loaded is out of reach, not gone, and looking for it does not load the chunk.
	 *
	 * @param h the test
	 */
	@GameTest
	public void neverLoadsAChunk(GameTestHelper h) {
		Reader player = ready(h);
		Vec3 near = player.position();
		BlockPos away = STAND.south(UNLOADED);
		player.setPos(Vec3.atBottomCenterOf(h.absolutePos(away)));
		refused(h, player, remote(at(h, away)), "hoist_remote.out_of_reach");
		h.assertFalse(h.getLevel().isLoaded(h.absolutePos(away)), "chunk loaded");
		player.setPos(near);
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}

	@GameTest
	public void waitsBetweenSteps(GameTestHelper h) {
		Reader player = ready(h);
		ItemStack remote = remote(at(h, FIRST), at(h, SECOND));
		// The first click raises them to the top, the second is refused: both wait.
		for (Component message : List.of(Component.empty(), Component.translatable("message.ravecraft.hoist.at_top"))) {
			use(h, player, remote, false);
			h.assertValueEqual(player.read, message, "message");
			chains(h, 0, 0);
			player.setShiftKeyDown(true);
			player.gameMode.useItem(player, h.getLevel(), remote, InteractionHand.MAIN_HAND);
			player.setShiftKeyDown(false);
			chains(h, 0, 0);
			IntStream.range(1, WAIT).forEach(tick -> player.getCooldowns().tick());
			h.assertTrue(player.getCooldowns().isOnCooldown(remote), "still waiting after 9 ticks");
			player.getCooldowns().tick();
			h.assertFalse(player.getCooldowns().isOnCooldown(remote), "ready after 10 ticks");
		}
		SharedQueueGameTest.leave(h, player);
		h.succeed();
	}
}
