package com.ravecraft.mod.client.render;

import com.ravecraft.mod.block.AmpLed;
import com.ravecraft.mod.block.AmplifierBlock;
import com.ravecraft.mod.block.TowerSpeakerBlock;
import com.ravecraft.mod.block.WideSpeakerBlock;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.geometry.Vec;
import com.ravecraft.mod.core.cable.network.ChainPlace;
import com.ravecraft.mod.core.cable.network.NetworkFocus;
import com.ravecraft.mod.core.cable.network.NetworkPalette;
import com.ravecraft.mod.core.cable.network.NetworkSummaryText;
import com.ravecraft.mod.core.cable.shape.AimPick;
import com.ravecraft.mod.core.cable.shape.LineBudget;
import com.ravecraft.mod.core.cable.signal.Mute;
import com.ravecraft.mod.world.cable.NetworkNames;
import com.ravecraft.mod.world.cable.NetworkView;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * The devices of the network tester's view: a tinted box round each, with its tag above it while it stays lit. The
 * device the player aims at, through the blocks, is the focus: the way to it stays lit and it shows its full name.
 */
final class NetworkDeviceGizmos {
	private static final float OUTLINE_PADDING = 0.02f;
	private static final double LABEL_HEIGHT = 1.3;
	private static final double TOWER_TOP = 0.5;

	private NetworkDeviceGizmos() {
	}

	/**
	 * Draws the box and the label of each device within the draw distance.
	 *
	 * @param view the view
	 * @param camera where the camera is
	 * @param forward where it looks
	 * @param budget the lines left to draw this frame
	 * @return the place whose way from the media player stays lit, or null when nothing, or the media player, is aimed
	 */
	static @Nullable ChainPlace draw(NetworkView view, Vec3 camera, Vector3fc forward, LineBudget budget) {
		OptionalInt aimed = aimed(view, camera, forward);
		ChainPlace focus = focus(view, aimed);
		List<NetworkView.Entry> entries = view.devices();
		for (int i = 0; i < entries.size(); i++) {
			NetworkView.Entry entry = entries.get(i);
			if (Vec3.atCenterOf(entry.pos()).distanceToSqr(camera) <= NetworkViewRenderer.DRAW_DISTANCE_SQR
					&& budget.take(LineBudget.CUBOID)) {
				device(entry, aimed.isPresent() && aimed.getAsInt() == i, focus);
			}
		}
		return focus;
	}

	/** The device the player looks at, through the blocks. */
	private static OptionalInt aimed(NetworkView view, Vec3 camera, Vector3fc forward) {
		List<Vec> centres = view.devices().stream().map(entry -> vec(Vec3.atCenterOf(entry.pos()))).toList();
		return AimPick.nearest(vec(camera), new Vec(forward.x(), forward.y(), forward.z()), centres,
				NetworkViewRenderer.DRAW_DISTANCE);
	}

	/** The place whose way from the media player stays lit: null when nothing, or the media player, is aimed at. */
	private static @Nullable ChainPlace focus(NetworkView view, OptionalInt aimed) {
		if (aimed.isEmpty() || view.devices().get(aimed.getAsInt()).player()) {
			return null;
		}
		return view.devices().get(aimed.getAsInt()).place();
	}

	/** One device's box, and its label when it stays lit. */
	private static void device(NetworkView.Entry entry, boolean aimed, @Nullable ChainPlace focus) {
		boolean lit = aimed || alwaysLit(entry) || NetworkFocus.lit(focus, entry.place());
		int colour = colour(entry);
		NetworkPalette.Box box = NetworkPalette.box(colour, lit, aimed);
		Gizmos.cuboid(outline(entry.pos()), GizmoStyle.strokeAndFill(box.stroke(), box.width(), box.fill()))
				.setAlwaysOnTop();
		String label = label(entry, aimed);
		if (lit && !label.isEmpty()) {
			Gizmos.billboardText(label, Vec3.atCenterOf(entry.pos()).add(0, LABEL_HEIGHT, 0),
					TextGizmo.Style.forColorAndCentered(entry.player() ? NetworkPalette.WHITE : colour))
					.setAlwaysOnTop();
		}
	}

	/** The media player, the amplifiers, the processors, the splitters and the silent speakers stay lit whatever is aimed at. */
	private static boolean alwaysLit(NetworkView.Entry entry) {
		boolean lineDevice = entry.processor() || entry.splitter();
		return entry.player() || entry.amp() || lineDevice || entry.mute() != Mute.NONE;
	}

	/**
	 * Ivory for the media player, violet for an amplifier (red in protection), yellow for a processor, white for a splitter, red
	 * for a silent speaker, else its output's colour.
	 */
	private static int colour(NetworkView.Entry entry) {
		if (entry.player()) {
			return NetworkPalette.IVORY;
		}
		if (entry.amp()) {
			return isProtected(entry.pos()) ? NetworkPalette.RED : NetworkPalette.VIOLET;
		}
		if (entry.processor() || entry.splitter()) {
			return entry.processor() ? NetworkPalette.YELLOW : NetworkPalette.COPY_WHITE;
		}
		return entry.mute() != Mute.NONE ? NetworkPalette.RED : NetworkPalette.outputColour(entry.place());
	}

	/** Whether the amplifier at {@code pos} shows a tripped protection on any LED. */
	private static boolean isProtected(BlockPos pos) {
		ClientLevel level = Minecraft.getInstance().level;
		BlockState state = level == null ? null : level.getBlockState(pos);
		return state != null && IntStream.range(0, AmpSettings.MAX_CHANNELS)
				.anyMatch(channel -> AmplifierBlock.led(state, channel) == AmpLed.PROTECT);
	}

	/** The box round a device: its block, with the half block above for a tower, or both blocks of a wide speaker. */
	private static AABB outline(BlockPos pos) {
		ClientLevel level = Minecraft.getInstance().level;
		BlockState state = level == null ? Blocks.AIR.defaultBlockState() : level.getBlockState(pos);
		AABB box = switch (state.getBlock()) {
			case TowerSpeakerBlock _ -> new AABB(pos).expandTowards(0, TOWER_TOP, 0);
			case WideSpeakerBlock _ -> AABB.encapsulatingFullBlocks(pos, WideSpeakerBlock.otherHalf(state, pos));
			default -> new AABB(pos);
		};
		return box.inflate(OUTLINE_PADDING);
	}

	/**
	 * The label of a device: the media player's name; a speaker's tag, followed by its name and its angle when
	 * aimed at; the name alone of a device behind no media player, when aimed at. A silent speaker shows why instead of
	 * a tag.
	 */
	private static String label(NetworkView.Entry entry, boolean aimed) {
		if (entry.player()) {
			return I18n.get(entry.nameKey());
		}
		String tag = entry.mute() == Mute.NONE
				? NetworkFocus.tag(entry.place()).map(NetworkDeviceGizmos::tagText).orElse("")
				: I18n.get("hud.ravecraft.network.mute." + entry.mute().id());
		if (!aimed) {
			return tag;
		}
		String name = I18n.get(entry.nameKey()) + aim(entry.pos());
		return tag.isEmpty() ? name : tag + " " + name;
	}

	/** What follows the name of a speaker that aims down: its angle. Empty for any other device. */
	private static String aim(BlockPos pos) {
		ClientLevel level = Minecraft.getInstance().level;
		return level == null ? ""
				: NetworkNames.aim(level, pos).map(angle -> NetworkSummaryText.SEPARATOR + angle.getString()).orElse("");
	}

	/** A tag as text: the translated socket letter, then the step, such as "L·2". */
	private static String tagText(NetworkFocus.Tag tag) {
		return I18n.get("hud.ravecraft.network.socket." + tag.output()) + NetworkFocus.TAG_SEPARATOR + tag.step();
	}

	private static Vec vec(Vec3 v) {
		return new Vec(v.x, v.y, v.z);
	}
}
