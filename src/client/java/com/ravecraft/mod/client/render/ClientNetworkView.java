package com.ravecraft.mod.client.render;

import com.ravecraft.mod.network.payload.NetworkViewPayload;
import com.ravecraft.mod.world.cable.NetworkView;
import com.ravecraft.mod.registry.ModItems;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * The cable system the network tester shows this client: kept from the server, dropped as soon as the tester leaves
 * the main hand or the client leaves the world. Client thread only.
 */
public final class ClientNetworkView {
	private static @Nullable NetworkView view;

	private ClientNetworkView() {
	}

	/** Receives the view from the server and forgets it when the tester is put away or on disconnect. */
	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(NetworkViewPayload.TYPE, (payload, context) -> view = payload.view().orElse(null));
		ClientTickEvents.END_CLIENT_TICK.register(ClientNetworkView::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> view = null);
	}

	private static void tick(Minecraft client) {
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
	public static Optional<NetworkView> current() {
		return Optional.ofNullable(view);
	}
}
