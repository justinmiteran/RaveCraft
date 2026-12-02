package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.RaveCraft;
import java.util.Optional;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Where an optional accessory mod (Trinkets) keeps a speaker worn on the back. The compat layer registers a finder at
 * startup; without it, nothing is found and the vanilla chest slot alone holds a back speaker. Lets the lookup and the
 * open key search that slot without importing the accessory mod.
 */
public final class SpeakerBackSlots {
	/** Searches a player's accessory back slots for a stack. */
	@FunctionalInterface
	public interface Finder {
		/**
		 * The first stack in the player's back slots that matches {@code filter}.
		 *
		 * @param player the player
		 * @param filter true for the stack sought
		 * @return the stack, or empty
		 */
		Optional<ItemStack> find(Player player, Predicate<ItemStack> filter);
	}

	/** The finders of the loaded accessory mods; the first that finds a stack wins. */
	private static final Event<Finder> FINDERS = EventFactory.createArrayBacked(Finder.class, (player, filter) ->
			Optional.empty(), finders -> (player, filter) -> {
				for (Finder each : finders) {
					Optional<ItemStack> found = each.find(player, filter);
					if (found.isPresent()) {
						return found;
					}
				}
				return Optional.empty();
			});

	private SpeakerBackSlots() {
	}

	/** A finder dropped at its first {@link LinkageError}: its accessory mod's API no longer links. */
	private static final class Guarded implements Finder {
		private final Finder finder;
		private volatile boolean broken;

		Guarded(Finder finder) {
			this.finder = finder;
		}

		@Override
		public Optional<ItemStack> find(Player player, Predicate<ItemStack> filter) {
			if (broken) {
				return Optional.empty();
			}
			try {
				return finder.find(player, filter);
			} catch (LinkageError e) {
				broken = true;
				RaveCraft.LOGGER.warn("Accessory back slot disabled: incompatible accessory mod", e);
				return Optional.empty();
			}
		}
	}

	/**
	 * Adds the finder of a loaded accessory mod, at startup. An accessory mod whose API no longer links (an
	 * incompatible version) is dropped at its first failure, logged once.
	 *
	 * @param finder the accessory mod's finder
	 */
	public static void register(Finder finder) {
		FINDERS.register(new Guarded(finder));
	}

	/**
	 * The first stack worn in an accessory back slot that matches {@code filter}; empty without an accessory mod.
	 *
	 * @param player the player
	 * @param filter true for the stack sought
	 * @return the stack, or empty
	 */
	public static Optional<ItemStack> find(Player player, Predicate<ItemStack> filter) {
		return FINDERS.invoker().find(player, filter);
	}
}
