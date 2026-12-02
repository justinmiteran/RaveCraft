package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.speaker.CarryPlace;
import com.ravecraft.mod.core.speaker.HostTracker;
import com.ravecraft.mod.item.SpeakerItem;
import com.ravecraft.mod.registry.ModDataComponents;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Speakers carried by players, reported every tick from {@code inventoryTick}: in a hand, in the inventory or on the
 * back. Tells a player moving its own speaker from a copy of it. Server thread only.
 */
public final class CarriedSpeakers {
	private final AudioParts parts;
	private final MinecraftServer server;
	/** Tick of the last accepted carrier report of each id: tells a player moving its own speaker from a copy. */
	private final Map<UUID, Long> carriedTicks = new HashMap<>();

	CarriedSpeakers(AudioParts parts) {
		this.parts = parts;
		this.server = parts.server();
	}

	/**
	 * The carried speakers of {@code server}.
	 *
	 * @param server the server
	 * @return its carried speakers
	 */
	public static CarriedSpeakers of(MinecraftServer server) {
		return AudioParts.of(server).carried();
	}

	/**
	 * {@code player} carries {@code stack} this tick, at {@code place}: in a hand, in its inventory or on its back.
	 * Called every tick for each carried speaker; a fresh stack gets its identity here, a copy a new one. Items that
	 * do not play while carried (a media player) are ignored.
	 *
	 * @param player the player
	 * @param stack the speaker item
	 * @param place where it is carried: in a hand, in the inventory or on the back
	 */
	public void carried(ServerPlayer player, ItemStack stack, CarryPlace place) {
		if (!(stack.getItem() instanceof SpeakerItem)) {
			return;
		}
		ServerLevel level = player.level();
		long tick = level.getServer().getTickCount();
		SpeakerData data = stack.get(ModDataComponents.SPEAKER);
		if (data == null) {
			data = SpeakerData.create();
			stack.set(ModDataComponents.SPEAKER, data);
		}
		HostTracker<SpeakerHost> tracker = parts.hosts().tracker();
		SpeakerHost.Carrier host = new SpeakerHost.Carrier(player.getUUID(), level.dimension(), place);
		UUID id = data.id();
		// The same player moving it between hand, pocket and back, or through a portal, is a move: unless the id already
		// reported this tick, which means two of its stacks share the id.
		if (tracker.host(id).orElse(null) instanceof SpeakerHost.Carrier current && current.player().equals(host.player())
				&& !current.equals(host) && !Long.valueOf(tick).equals(carriedTicks.get(id))) {
			tracker.lose(id, current, tick);
		}
		HostTracker.Verdict verdict = tracker.report(id, host, tick);
		if (verdict == HostTracker.Verdict.DUPLICATE) {
			data = data.withId(UUID.randomUUID());
			stack.set(ModDataComponents.SPEAKER, data);
			id = data.id();
			verdict = tracker.report(id, host, tick);
		}
		carriedTicks.put(id, tick);
		parts.hosts().arrived(new CarrierHandle(player, stack, place), verdict);
	}

	/**
	 * A carrier stopped reporting {@code id}: if it still holds it where nothing ticks it (cursor, crafting grid),
	 * report it from there and keep playing. Looked up once per grace, not every tick.
	 */
	boolean reportUnticked(SpeakerHost.Carrier carrier, UUID id) {
		ServerPlayer player = server.getPlayerList().getPlayer(carrier.player());
		Optional<ItemStack> stack = player == null ? Optional.empty() : SpeakerLookup.findUnticked(player, id);
		stack.ifPresent(found -> carried(player, found, CarryPlace.INVENTORY));
		return stack.isPresent();
	}

	/** Forgets when {@code id} was last carried. */
	void forget(UUID id) {
		carriedTicks.remove(id);
	}
}
