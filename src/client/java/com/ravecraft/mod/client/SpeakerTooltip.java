package com.ravecraft.mod.client;

import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.client.audio.render.Acoustics;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.acoustics.DeviceProfile;
import com.ravecraft.mod.core.acoustics.radiation.Propagation;
import com.ravecraft.mod.core.acoustics.settings.AcousticSettings;
import com.ravecraft.mod.core.amp.AmpPowers;
import com.ravecraft.mod.core.queue.SpeakerQueue;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.SpeakerSettings;
import com.ravecraft.mod.item.LinkedSpeakerItem;
import com.ravecraft.mod.item.MediaPlayerItem;
import com.ravecraft.mod.item.SpeakerItem;
import com.ravecraft.mod.registry.ModDataComponents;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/**
 * Shows a speaker's data sheet and the range it reaches, at its stored volume when it plays by itself, under the
 * server's acoustic model.
 */
public final class SpeakerTooltip {
	private SpeakerTooltip() {
	}

	/** Adds the speaker lines to the tooltips of speaker items. */
	public static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (stack.getItem() instanceof SpeakerItem item) {
				addLines(stack, item.kind(), lines);
			} else if (stack.getItem() instanceof LinkedSpeakerItem item) {
				addLinkedLines(item.kind(), lines);
			} else if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof AmplifierBlock amp) {
				addAmplifierLine(amp, lines);
			} else if (stack.getItem() instanceof MediaPlayerItem) {
				lines.add(Minecraft.getInstance().hasShiftDown() ? gray("tooltip.ravecraft.media_player.sockets")
						: shiftHint());
			}
		});
	}

	/** Adds the watts of an amplifier, as the server sets them. */
	private static void addAmplifierLine(AmplifierBlock amp, List<Component> lines) {
		AmpPowers powers = acoustics().renderer().settings().amps();
		lines.add(gray("tooltip.ravecraft.amplifier.watts", number(powers.watts(amp.model())),
				number(powers.bridgedWatts(amp.model()))));
	}

	/** Adds the lines of the speaker item {@code stack}: its specs, with {@code Shift} its volume and track too. */
	private static void addLines(ItemStack stack, SpeakerKind kind, List<Component> lines) {
		AcousticSettings settings = acoustics().renderer().settings();
		DeviceProfile profile = settings.profile(kind);
		SpeakerData data = stack.get(ModDataComponents.SPEAKER);
		int volume = data != null ? data.settings().volume() : SpeakerSettings.DEFAULT_VOLUME;
		long range = Math.round(Propagation.range(settings, profile, volume / (double) SpeakerSettings.MAX_VOLUME));
		SpeakerQueue queue = data != null ? data.queue() : SpeakerQueue.EMPTY;
		Component directivity = directivityText(kind);
		boolean shift = Minecraft.getInstance().hasShiftDown();
		if (shift) {
			lines.add(gray("tooltip.ravecraft.speaker.base_short", number(profile.powerWatts()), directivity));
			lines.add(gray("tooltip.ravecraft.speaker.sensitivity", number(profile.sensitivityDb())));
			lines.add(gray("tooltip.ravecraft.speaker.bass_cut", number(profile.bassCutDb()),
					number(profile.bassCutHz())));
			lines.add(gray("tooltip.ravecraft.speaker.volume_range", volume, range));
			queue.current().flatMap(queue::entry).ifPresent(entry ->
					lines.add(gray("tooltip.ravecraft.speaker.now_playing", entry.title())));
		} else {
			lines.add(gray("tooltip.ravecraft.speaker.base", number(profile.powerWatts()), range, directivity));
		}
		band(profile).ifPresent(lines::add);
		addKeyLine(lines);
		addQueueLine(lines, queue);
		if (!shift) {
			lines.add(shiftHint());
		}
	}

	/** Adds the lines of a top or a sub: its specs at full volume, as its player sets its volume. */
	private static void addLinkedLines(SpeakerKind kind, List<Component> lines) {
		AcousticSettings settings = acoustics().renderer().settings();
		DeviceProfile profile = settings.profile(kind);
		lines.add(gray("tooltip.ravecraft.speaker.base", number(profile.powerWatts()),
				Math.round(Propagation.range(settings, profile, 1)), directivityText(kind)));
		band(profile).ifPresent(lines::add);
		lines.add(gray(kind.passive() ? "tooltip.ravecraft.speaker.passive" : "tooltip.ravecraft.speaker.active"));
		if (Minecraft.getInstance().hasShiftDown()) {
			lines.add(gray("tooltip.ravecraft.speaker.sensitivity", number(profile.sensitivityDb())));
		} else {
			lines.add(shiftHint());
		}
	}

	/** The band a speaker plays, unless it plays the whole spectrum. */
	private static Optional<Component> band(DeviceProfile profile) {
		String low = number(profile.lowCutHz());
		String high = number(profile.highCutHz());
		if (profile.highCutHz() == 0) {
			return profile.lowCutHz() == 0 ? Optional.empty()
					: Optional.of(gray("tooltip.ravecraft.speaker.band_above", low));
		}
		return Optional.of(profile.lowCutHz() == 0 ? gray("tooltip.ravecraft.speaker.band_below", high)
				: gray("tooltip.ravecraft.speaker.band_between", low, high));
	}

	private static Acoustics acoustics() {
		return ClientParts.of(Minecraft.getInstance()).acoustics();
	}

	private static Component shiftHint() {
		return Component.translatable("tooltip.ravecraft.speaker.shift_hint").withStyle(ChatFormatting.DARK_GRAY);
	}

	/** The directivity of a speaker: omnidirectional, or toward its front. */
	private static Component directivityText(SpeakerKind kind) {
		return Component.translatable(acoustics().radiation().pattern(kind).omni()
				? "tooltip.ravecraft.speaker.directivity.omni" : "tooltip.ravecraft.speaker.directivity.front");
	}

	/** Adds the key that opens the speaker from the inventory, unless it is unbound. */
	private static void addKeyLine(List<Component> lines) {
		if (!OpenSpeakerKey.key().isUnbound()) {
			lines.add(gray("tooltip.ravecraft.speaker.open_key", OpenSpeakerKey.key().getTranslatedKeyMessage()));
		}
	}

	/** Adds how many tracks {@code queue} holds, unless it is empty. */
	private static void addQueueLine(List<Component> lines, SpeakerQueue queue) {
		if (!queue.entries().isEmpty()) {
			int count = queue.entries().size();
			lines.add(gray(count == 1 ? "tooltip.ravecraft.speaker.queue.one" : "tooltip.ravecraft.speaker.queue",
					count));
		}
	}

	private static Component gray(String key, Object... args) {
		return Component.translatable(key, args).withStyle(ChatFormatting.GRAY);
	}

	private static String number(double value) {
		return value == Math.rint(value) ? Long.toString((long) value) : String.format("%.1f", value);
	}
}
