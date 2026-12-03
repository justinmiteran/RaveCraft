package com.ravecraft.mod.client.render;

import com.ravecraft.mod.world.cable.NetworkView;
import com.ravecraft.mod.registry.ModItems;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * The cable system the network tester shows this client: kept from the server, dropped as soon as the tester leaves
 * the main hand. Lives as long as the connection. Client thread only.
 */
public final class ClientNetworkView {
	private @Nullable NetworkView view;

	/**
	 * Takes the view the server sent.
	 *
	 * @param received the system shown, or null when none is
	 */
	public void set(@Nullable NetworkView received) {
		view = received;
	}

	/**
	 * Forgets the view once the tester left the main hand.
	 *
	 * @param client the client
	 */
	public void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (view != null && (player == null || !player.getMainHandItem().is(ModItems.NETWORK_TESTER))) {
			view = null;
		}
	}

	/**
	 * The system shown.
	 *
	 * @return it, or nothing when none is
	 */
	public Optional<NetworkView> current() {
		return Optional.ofNullable(view);
	}
}
