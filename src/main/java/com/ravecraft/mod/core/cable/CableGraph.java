package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.acoustics.Vec;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * The cables of one world and the devices they link. Every socket holds one cable at most, so a system is a single
 * line of devices with at most one media player somewhere along it. A device is known only while a cable holds it.
 */
public final class CableGraph {
	private static final CableLimits NO_LIMITS = new CableLimits(Double.POSITIVE_INFINITY, Integer.MAX_VALUE, Segment.MAX_CLIPS);

	private final Map<DevicePos, Device> devices = new TreeMap<>();
	private final Map<SocketRef, Segment> sockets = new TreeMap<>();
	private final Map<SocketRef, LooseCable> loose = new TreeMap<>();
	/** How many clips each block holds, for the blocks that hold some. */
	private final Map<DevicePos, Integer> clipCounts = new TreeMap<>();

	/**
	 * Rebuilds a saved graph. A segment the rules refuse, or whose device is missing, is left out.
	 *
	 * @param devices the saved devices
	 * @param segments the saved cables
	 * @return the graph of the valid ones
	 */
	public static CableGraph restore(Map<DevicePos, Device> devices, List<Segment> segments) {
		return restore(devices, segments, List.of());
	}

	/**
	 * Rebuilds a saved graph with its loose cables. Anything the rules refuse, or whose device is missing, is left out.
	 *
	 * @param devices the saved devices
	 * @param segments the saved cables
	 * @param loose the saved loose cables
	 * @return the graph of the valid ones
	 */
	public static CableGraph restore(Map<DevicePos, Device> devices, List<Segment> segments, List<LooseCable> loose) {
		CableGraph graph = new CableGraph();
		for (Segment segment : segments) {
			Device a = devices.get(segment.a().pos());
			Device b = devices.get(segment.b().pos());
			if (a != null && b != null) {
				graph.connect(new CableEnd(segment.a(), a), new CableEnd(segment.b(), b), segment.color(), segment.clips(),
						NO_LIMITS);
			}
		}
		for (LooseCable cable : loose) {
			Device device = devices.get(cable.socket().pos());
			if (device != null) {
				graph.leave(new CableEnd(cable.socket(), device), cable.color(), cable.clips(), NO_LIMITS);
			}
		}
		return graph;
	}

	/**
	 * Lays a cable between two sockets, when the rules allow it.
	 *
	 * @param a one end
	 * @param b the other end
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed
	 */
	public ConnectResult connect(CableEnd a, CableEnd b, int color, CableLimits limits) {
		return connect(a, b, color, List.of(), limits);
	}

	/**
	 * Lays a cable held by clips between two sockets, when the rules allow it.
	 *
	 * @param a one end
	 * @param b the other end
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @param clips the clips, ordered from {@code a} to {@code b}
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed; {@link ConnectResult#TOO_FAR} when some span
	 *         is longer than the limit
	 */
	public ConnectResult connect(CableEnd a, CableEnd b, int color, List<Clip> clips, CableLimits limits) {
		ConnectResult result = check(a, b, clips, limits);
		if (result == ConnectResult.CONNECTED) {
			devices.put(a.socket().pos(), a.device());
			devices.put(b.socket().pos(), b.device());
			plugSegment(new Segment(a.socket(), b.socket(), color, clips));
		}
		return result;
	}

	private ConnectResult check(CableEnd a, CableEnd b, List<Clip> clips, CableLimits limits) {
		Vec from = SocketSpots.of(a.device(), a.socket().pos(), a.socket().socket());
		Vec to = SocketSpots.of(b.device(), b.socket().pos(), b.socket().socket());
		if (!CableSpans.fits(CableSpans.points(from, clips, to), limits.maxLength())) {
			return ConnectResult.TOO_FAR;
		}
		if (taken(a.socket()) || taken(b.socket())) {
			return ConnectResult.NO_FREE_SOCKET;
		}
		return checkSystems(a, b, limits.maxSpeakers());
	}

	/** Whether the systems of {@code a} and {@code b} may become one. */
	private ConnectResult checkSystems(CableEnd a, CableEnd b, int maxSpeakers) {
		Map<DevicePos, Device> first = devicesWith(a);
		Map<DevicePos, Device> second = devicesWith(b);
		if (first.containsKey(b.socket().pos())) {
			return ConnectResult.ALREADY_LINKED;
		}
		long players = first.values().stream().filter(Device::isPlayer).count()
				+ second.values().stream().filter(Device::isPlayer).count();
		if (players > 1) {
			return ConnectResult.TWO_PLAYERS;
		}
		boolean tooMany = players == 1 && first.size() + second.size() - 1 > maxSpeakers;
		return tooMany ? ConnectResult.TOO_MANY : ConnectResult.CONNECTED;
	}

	/** The devices of the system {@code end} belongs to, with the device of {@code end} itself. */
	private Map<DevicePos, Device> devicesWith(CableEnd end) {
		Map<DevicePos, Device> found = new TreeMap<>();
		for (DevicePos pos : system(end.socket().pos())) {
			Device known = devices.get(pos);
			found.put(pos, known == null ? end.device() : known);
		}
		return found;
	}

	/**
	 * Leaves a cable plugged at one socket, hanging from its last clip.
	 *
	 * @param start the socket and its device
	 * @param color the colour of the cable, or {@link Segment#NO_COLOR}
	 * @param clips the clips, ordered from the socket, the last one being the free end
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, {@link ConnectResult#NO_FREE_SOCKET} when the socket is taken, or
	 *         {@link ConnectResult#TOO_FAR} when some span is longer than the limit
	 */
	public ConnectResult leave(CableEnd start, int color, List<Clip> clips, CableLimits limits) {
		LooseCable cable = new LooseCable(start.socket(), color, clips);
		if (taken(start.socket())) {
			return ConnectResult.NO_FREE_SOCKET;
		}
		Vec from = SocketSpots.of(start.device(), start.socket().pos(), start.socket().socket());
		List<Vec> points = CableSpans.points(from, clips.subList(0, clips.size() - 1), cable.end().spot());
		if (!CableSpans.fits(points, limits.maxLength())) {
			return ConnectResult.TOO_FAR;
		}
		devices.put(start.socket().pos(), start.device());
		plugLoose(cable);
		return ConnectResult.CONNECTED;
	}

	private boolean taken(SocketRef socket) {
		return sockets.containsKey(socket) || loose.containsKey(socket);
	}

	/**
	 * The loose cable plugged at a socket.
	 *
	 * @param socket the socket
	 * @return its loose cable, or nothing
	 */
	public Optional<LooseCable> loose(SocketRef socket) {
		return Optional.ofNullable(loose.get(socket));
	}

	/**
	 * Every loose cable.
	 *
	 * @return a view of them, in socket order
	 */
	public Collection<LooseCable> allLoose() {
		return Collections.unmodifiableCollection(loose.values());
	}

	/**
	 * Takes a loose cable back, to lay it on.
	 *
	 * @param socket the socket it is plugged into
	 * @return the cable that was there
	 */
	public Optional<LooseCable> resume(SocketRef socket) {
		LooseCable cable = loose.get(socket);
		if (cable == null) {
			return Optional.empty();
		}
		unplugLoose(cable);
		forgetAlone(socket.pos());
		return Optional.of(cable);
	}

	void plugLoose(LooseCable cable) {
		loose.put(cable.socket(), cable);
		cable.clips().forEach(clip -> clipCounts.merge(clip.host(), 1, Integer::sum));
	}

	void unplugLoose(LooseCable cable) {
		loose.remove(cable.socket());
		cable.clips().forEach(clip -> clipCounts.computeIfPresent(clip.host(), (host, n) -> n > 1 ? n - 1 : null));
	}

	void plugSegment(Segment segment) {
		sockets.put(segment.a(), segment);
		sockets.put(segment.b(), segment);
		segment.clips().forEach(clip -> clipCounts.merge(clip.host(), 1, Integer::sum));
	}

	void unplugSegment(Segment segment) {
		sockets.remove(segment.a());
		sockets.remove(segment.b());
		segment.clips().forEach(clip -> clipCounts.computeIfPresent(clip.host(), (host, n) -> n > 1 ? n - 1 : null));
	}

	/**
	 * The blocks that hold at least one clip.
	 *
	 * @return a live view, kept up to date as cables are laid and unplugged
	 */
	public Set<DevicePos> clipHosts() {
		return Collections.unmodifiableSet(clipCounts.keySet());
	}

	/**
	 * Removes the clips a block lost, and judges again each cable that held some there. A cable whose spans still fit
	 * stays, tightened. Any other breaks into loose cables hanging from the clips that remain; a side with no clip
	 * left unplugs. See {@link CableCuts}.
	 *
	 * @param host the block that lost faces
	 * @param lost whether a face of that block can no longer hold a clip
	 * @param limits the server's limits
	 * @return what became of each cable that lost clips, with the items that fall at the block
	 */
	public List<ClipLoss> loseClipsAt(DevicePos host, Predicate<ClipFace> lost, CableLimits limits) {
		return clipCounts.containsKey(host) ? CableEdits.lose(this, host, lost, limits) : new ArrayList<>();
	}

	/**
	 * The clip a player aims at.
	 *
	 * @param host the block aimed at
	 * @param face the face aimed at
	 * @param hit the aimed point, in the world
	 * @param reach the farthest a clip may be from the point, in blocks
	 * @return the nearest clip of that block and face within reach, on a cable between two sockets or a loose one
	 */
	public Optional<ClipHit> clipAt(DevicePos host, ClipFace face, Vec hit, double reach) {
		return ClipSearch.nearest(all(), loose.values(), host, face, hit, reach);
	}

	/**
	 * Takes a cable at a clip. On a cable between two sockets, the side with the fewer clips goes to the hand and the
	 * other stays loose; on a loose cable, the clip and those after it are given back. What goes to the hand leaves
	 * the graph. The clip is pickable only if its cable is still there.
	 *
	 * @param hit the clip, from {@link #clipAt}
	 * @return the hand, the loose cable left behind and the items given back
	 * @throws IllegalArgumentException when no such cable holds that clip
	 */
	public Cut pick(ClipHit hit) {
		return CableEdits.pick(this, hit);
	}

	Vec spot(SocketRef socket) {
		return SocketSpots.of(devices.get(socket.pos()), socket.pos(), socket.socket());
	}

	/**
	 * Unplugs the cable of a socket.
	 *
	 * @param socket either end of the cable
	 * @return the cable that was there
	 */
	public Optional<Segment> disconnect(SocketRef socket) {
		Segment segment = sockets.get(socket);
		if (segment == null) {
			return Optional.empty();
		}
		unplugSegment(segment);
		forgetAlone(segment.a().pos());
		forgetAlone(segment.b().pos());
		return Optional.of(segment);
	}

	void forgetAlone(DevicePos pos) {
		if (segments(pos).isEmpty() && !loose.containsKey(new SocketRef(pos, 0)) && !loose.containsKey(new SocketRef(pos, 1))) {
			devices.remove(pos);
		}
	}

	/**
	 * Takes a device out of the graph. Each of its cables with clips stays as a loose cable hanging from the clip
	 * nearest to it, and the others fall. See {@link CableRemovals}.
	 *
	 * @param pos the device
	 * @return the loose cables left and the items that fall
	 */
	public Removal remove(DevicePos pos) {
		return CableRemovals.remove(this, pos);
	}

	/**
	 * Welds a cable in hand onto a loose end. The cable laid is the lay, then the loose cable's clips in reverse, then
	 * the loose cable's socket; it is checked like {@link #connect}, with the stored device of the loose cable.
	 *
	 * @param start the socket the lay is plugged into, and its device
	 * @param lay the cable in hand
	 * @param looseSocket the socket of the loose cable
	 * @param limits the server's limits
	 * @return {@link ConnectResult#CONNECTED}, or why nothing changed; {@link ConnectResult#NO_FREE_SOCKET} when no
	 *         loose cable is there
	 * @throws IllegalArgumentException when {@code start} is not the socket the lay is plugged into
	 */
	public ConnectResult join(CableEnd start, Lay lay, SocketRef looseSocket, CableLimits limits) {
		return CableJoins.join(this, start, lay, looseSocket, limits);
	}

	/**
	 * Whether a device may move with its cables. A cable already over the limit may still get shorter.
	 *
	 * @param from where the device is
	 * @param to where it would go
	 * @param limits the server's limits
	 * @return true when no cable would be too long and the place is free
	 */
	public boolean canMove(DevicePos from, DevicePos to, CableLimits limits) {
		return !devices.containsKey(to) && CableMoves.fits(this, from, to, limits.maxLength());
	}

	/**
	 * Moves a device with its cables, without checking them.
	 *
	 * @param from where the device is
	 * @param to where it goes
	 */
	public void move(DevicePos from, DevicePos to) {
		Device device = devices.get(from);
		if (device == null) {
			return;
		}
		List<Segment> held = segments(from);
		held.forEach(this::unplugSegment);
		held.forEach(segment -> plugSegment(CableMoves.moved(segment, from, to)));
		CableMoves.carryLoose(this, from, to);
		devices.remove(from);
		devices.put(to, device);
	}

	/**
	 * The cable of a socket.
	 *
	 * @param socket the socket
	 * @return its cable, or nothing when it is free
	 */
	public Optional<Segment> at(SocketRef socket) {
		return Optional.ofNullable(sockets.get(socket));
	}

	/**
	 * The cables of a device.
	 *
	 * @param pos the device
	 * @return its cables, socket 0 first
	 */
	public List<Segment> segments(DevicePos pos) {
		List<Segment> found = new ArrayList<>();
		at(new SocketRef(pos, 0)).ifPresent(found::add);
		at(new SocketRef(pos, 1)).ifPresent(found::add);
		return found;
	}

	/**
	 * The device at a place.
	 *
	 * @param pos the place
	 * @return the device, or nothing when no cable holds one there
	 */
	public Optional<Device> device(DevicePos pos) {
		return Optional.ofNullable(devices.get(pos));
	}

	/**
	 * Remembers whether a media player is on.
	 *
	 * @param pos the media player
	 * @param powered whether it is on
	 * @return true when that changed something
	 */
	public boolean setPowered(DevicePos pos, boolean powered) {
		Device device = devices.get(pos);
		if (device == null || device.powered() == powered) {
			return false;
		}
		devices.put(pos, device.withPowered(powered));
		return true;
	}

	/**
	 * The media player of a device's system.
	 *
	 * @param pos any device of the system
	 * @return its media player, if it has one
	 */
	public Optional<DevicePos> playerOf(DevicePos pos) {
		return system(pos).stream().filter(this::isPlayer).findFirst();
	}

	private boolean isPlayer(DevicePos pos) {
		return device(pos).filter(Device::isPlayer).isPresent();
	}

	/**
	 * The speakers of one output of a media player.
	 *
	 * @param player the media player
	 * @param socket the output
	 * @return its speakers, nearest first
	 */
	public List<DevicePos> output(DevicePos player, int socket) {
		List<DevicePos> found = new ArrayList<>();
		SocketRef end = new SocketRef(player, socket);
		Segment segment = sockets.get(end);
		while (segment != null) {
			SocketRef entry = segment.other(end);
			found.add(entry.pos());
			end = entry.opposite();
			segment = sockets.get(end);
		}
		return found;
	}

	/**
	 * Every speaker of a media player.
	 *
	 * @param player the media player
	 * @return the speakers of output 0, then those of output 1
	 */
	public List<DevicePos> speakers(DevicePos player) {
		List<DevicePos> found = new ArrayList<>(output(player, 0));
		found.addAll(output(player, 1));
		return found;
	}

	/**
	 * Every device linked to one, directly or not.
	 *
	 * @param pos the device
	 * @return the devices of its system, itself included
	 */
	public Set<DevicePos> system(DevicePos pos) {
		Set<DevicePos> found = new LinkedHashSet<>();
		found.add(pos);
		found.addAll(speakers(pos));
		return found;
	}

	/**
	 * The first free socket of a device.
	 *
	 * @param pos the device
	 * @return its first free socket, or nothing when both are taken
	 */
	public OptionalInt freeSocket(DevicePos pos) {
		if (!taken(new SocketRef(pos, 0))) {
			return OptionalInt.of(0);
		}
		return taken(new SocketRef(pos, 1)) ? OptionalInt.empty() : OptionalInt.of(1);
	}

	/**
	 * Every cable.
	 *
	 * @return each cable once
	 */
	public Collection<Segment> all() {
		return new LinkedHashSet<>(sockets.values());
	}

	/**
	 * Every device a cable holds.
	 *
	 * @return a view of the devices by place
	 */
	public Map<DevicePos, Device> devices() {
		return Collections.unmodifiableMap(devices);
	}
}
