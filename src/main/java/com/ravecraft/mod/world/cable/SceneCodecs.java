package com.ravecraft.mod.world.cable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ravecraft.mod.core.cable.device.MixerTables;
import com.ravecraft.mod.core.mixer.Scene;
import com.ravecraft.mod.core.mixer.Scenes;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How the scenes of a mixer table are saved and sent. A missing field reads as an empty memory's; the records clamp. */
public final class SceneCodecs {
	/** One memory, as saved. */
	static final Codec<Scene> SCENE = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.optionalFieldOf("name", Scene.EMPTY.name()).forGetter(Scene::name),
			MixerCodecs.MASTER.optionalFieldOf("master", Scene.EMPTY.master()).forGetter(Scene::master),
			MixerCodecs.SETTINGS.listOf().optionalFieldOf("blocks", Scene.EMPTY.blocks()).forGetter(Scene::blocks),
			Codec.INT.optionalFieldOf("behind", Scene.EMPTY.behind()).forGetter(Scene::behind))
			.apply(i, Scene::new));
	/** The memories of a table, as saved in its Master block and in that block's item. */
	public static final Codec<Scenes> SCENES = SCENE.listOf().xmap(Scenes::new, Scenes::all);

	private static final StreamCodec<ByteBuf, Scene> SCENE_STREAM = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(Scene.MAX_NAME), Scene::name,
			MixerCodecs.MASTER_STREAM, Scene::master,
			MixerCodecs.SETTINGS_STREAM.apply(ByteBufCodecs.list(MixerTables.MAX_BLOCKS)), Scene::blocks,
			ByteBufCodecs.VAR_INT, Scene::behind,
			Scene::new);
	/** The memories of a table, as sent with an item. */
	public static final StreamCodec<ByteBuf, Scenes> SCENES_STREAM = SCENE_STREAM
			.apply(ByteBufCodecs.list(Scenes.COUNT)).map(Scenes::new, Scenes::all);

	private static final Codec<Scenes.Label> LABEL = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.fieldOf("filled").forGetter(Scenes.Label::filled),
			Codec.STRING.fieldOf("name").forGetter(Scenes.Label::name)).apply(i, Scenes.Label::new));
	/** What the windows show of the memories. */
	public static final Codec<List<Scenes.Label>> LABELS = LABEL.listOf();

	private SceneCodecs() {
	}
}
