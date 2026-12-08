package com.ravecraft.mod.gametest;

import static com.ravecraft.mod.gametest.CarriedSpeakerGameTest.carriedPlaying;
import static com.ravecraft.mod.gametest.CarriedSpeakerGameTest.cleanUp;
import static com.ravecraft.mod.gametest.CarriedSpeakerGameTest.droppedPlaying;
import static com.ravecraft.mod.gametest.CarriedSpeakerGameTest.idOf;
import static com.ravecraft.mod.gametest.CarriedSpeakerGameTest.server;
import static com.ravecraft.mod.gametest.CarriedSpeakerGameTest.speakerStack;
import static com.ravecraft.mod.gametest.SharedQueueGameTest.online;

import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.queue.QueueEntry;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.core.speaker.CarryPlace;
import com.ravecraft.mod.core.speaker.SpeakerSettings;
import com.ravecraft.mod.world.audio.CarriedSpeakers;
import com.ravecraft.mod.world.audio.SpeakerCommands.Command;
import com.ravecraft.mod.registry.ModBlocks;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.world.audio.SpeakerHost;
import com.ravecraft.mod.world.audio.SpeakerCommands;
import com.ravecraft.mod.world.audio.SpeakerHosts;
import com.ravecraft.mod.world.audio.SpeakerPlayback;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A carried speaker keeps its id in the inventory, and only its carrier commands it from afar. */
public class CarriedSpeakerIdentityGameTest {
	/** A main inventory slot outside the hotbar. */
	private static final int INVENTORY_SLOT = 20;

	/**
	 * Moving the speaker between hand and pocket on successive ticks is a move of the same speaker, not a copy.
	 *
	 * @param h the test helper
	 */
	@GameTest(maxTicks = 40)
	public void hotbarScrollKeepsId(GameTestHelper h) {
		ServerPlayer owner = online(h, 2);
		ItemStack stack = carriedPlaying(h, owner);
		UUID id = idOf(stack);
		h.startSequence()
				.thenIdle(1) // a second report in the setup tick would be a copy
				.thenExecute(() -> CarriedSpeakers.of(h.getLevel().getServer()).carried(owner, stack, CarryPlace.HAND))
				.thenExecuteAfter(1, () -> CarriedSpeakers.of(h.getLevel().getServer()).carried(owner, stack, CarryPlace.INVENTORY))
				.thenExecuteAfter(1, () -> CarriedSpeakers.of(h.getLevel().getServer()).carried(owner, stack, CarryPlace.HAND))
				.thenExecute(() -> {
					h.assertValueEqual(idOf(stack), id, "same id");
					h.assertTrue(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(id), "still playing");
					SpeakerHost host = SpeakerHosts.of(server(h)).handle(id).orElseThrow().host();
					h.assertTrue(host instanceof SpeakerHost.Carrier carrier && carrier.place() == CarryPlace.HAND, "back in hand");
					cleanUp(h, List.of(id), owner);
				})
				.thenSucceed();
	}

	/**
	 * A speaker in a plain inventory slot, ticked by the inventory itself, is carried in the inventory.
	 *
	 * @param h the test helper
	 */
	@GameTest
	public void inventoryIsInventoryPlace(GameTestHelper h) {
		ServerPlayer owner = online(h, 2);
		ItemStack stack = speakerStack();
		owner.getInventory().setItem(INVENTORY_SLOT, stack);
		owner.getInventory().tick();
		UUID id = idOf(stack);
		SpeakerHost host = SpeakerHosts.of(server(h)).handle(id).orElseThrow().host();
		h.assertTrue(host instanceof SpeakerHost.Carrier carrier && carrier.place() == CarryPlace.INVENTORY,
				"carried in the inventory");
		cleanUp(h, List.of(id), owner);
		h.succeed();
	}

	@GameTest
	public void duplicateInInventoryGetsNewId(GameTestHelper h) {
		ServerPlayer owner = online(h, 2);
		QueueEntry entry = new QueueEntry(UUID.randomUUID(), owner.getUUID(), "Owner", "track");
		SpeakerData data = new SpeakerData(UUID.randomUUID(), new SpeakerSettings(true, 40), SpeakerQueue.EMPTY.add(List.of(entry)));
		ItemStack first = new ItemStack(ModBlocks.PORTABLE_SPEAKER);
		ItemStack second = new ItemStack(ModBlocks.PORTABLE_SPEAKER);
		first.set(ModDataComponents.SPEAKER, data);
		second.set(ModDataComponents.SPEAKER, data);
		owner.getInventory().setItem(0, first);
		owner.getInventory().setItem(1, second);
		CarriedSpeakers.of(h.getLevel().getServer()).carried(owner, first, CarryPlace.HAND);
		CarriedSpeakers.of(h.getLevel().getServer()).carried(owner, second, CarryPlace.INVENTORY);
		UUID a = idOf(first);
		UUID b = idOf(second);
		h.assertTrue(a.equals(data.id()) != b.equals(data.id()), "exactly one keeps the id");
		ItemStack copy = a.equals(data.id()) ? second : first;
		h.assertValueEqual(copy.get(ModDataComponents.SPEAKER).queue(), data.queue(), "queue kept");
		cleanUp(h, List.of(a, b), owner);
		h.succeed();
	}

	@GameTest
	public void farPlayerCannotCommand(GameTestHelper h) {
		ServerPlayer owner = online(h, 2);
		ServerPlayer far = online(h, 20);
		UUID id = idOf(droppedPlaying(h, owner).getItem());
		SpeakerCommands.command(far, id, Command.PAUSE);
		h.assertTrue(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(id), "out of reach: ignored");
		cleanUp(h, List.of(id), owner, far);
		h.succeed();
	}

	@GameTest
	public void carrierCanCommandFromAnywhere(GameTestHelper h) {
		ServerPlayer owner = online(h, 50);
		UUID id = idOf(carriedPlaying(h, owner));
		SpeakerCommands.command(owner, id, Command.PAUSE);
		h.assertFalse(SpeakerPlayback.of(h.getLevel().getServer()).isPlaying(id), "paused by its carrier");
		cleanUp(h, List.of(id), owner);
		h.succeed();
	}
}
