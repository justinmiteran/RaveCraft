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
		CableGraph graph = new CableGraph();
		for (Segment segment : segments) {
			Device a = devices.get(segment.a().pos());
			Device b = devices.get(segment.b().pos());
			if (a != null && b != null) {
				graph.connect(new CableEnd(segment.a(), a), new CableEnd(segment.b(), b), segment.color(), segment.clips(),
						NO_LIMITS);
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
			plug(new Segment(a.socket(), b.socket(), color, clips));
		}
		return result;
	}

	private ConnectResult check(CableEnd a, CableEnd b, List<Clip> clips, CableLimits limits) {
		Vec from = SocketSpots.of(a.device(), a.socket().pos(), a.socket().socket());
		Vec to = SocketSpots.of(b.device(), b.socket().pos(), b.socket().socket());
		if (!CableSpans.fits(CableSpans.points(from, clips, to), limits.maxLength())) {
			return ConnectResult.TOO_FAR;
		}
		if (sockets.containsKey(a.socket()) || sockets.containsKey(b.socket())) {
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

	private void plug(Segment segment) {
		sockets.put(segment.a(), segment);
		sockets.put(segment.b(), segment);
		segment.clips().forEach(clip -> clipCounts.merge(clip.host(), 1, Integer::sum));
	}

	private void unplug(Segment segment) {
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
	 * stays, with the clips that remain; any other unplugs.
	 *
	 * @param host the block that lost faces
	 * @param lost whether a face of that block can no longer hold a clip
	 * @param limits the server's limits
	 * @return what became of each cable that lost clips
	 */
	public List<ClipLoss> loseClipsAt(DevicePos host, Predicate<ClipFace> lost, CableLimits limits) {
		List<ClipLoss> losses = new ArrayList<>();
		if (!clipCounts.containsKey(host)) {
			return losses;
		}
		for (Segment segment : all()) {
			List<Clip> kept = segment.clips().stream().filter(clip -> !isLost(clip, host, lost)).toList();
			if (kept.size() < segment.clips().size()) {
				losses.add(new ClipLoss(segment, retighten(segment, kept, limits), segment.clips().size() - kept.size()));
			}
		}
		return losses;
	}

	private static boolean isLost(Clip clip, DevicePos host, Predicate<ClipFace> lost) {
		return clip.host().equals(host) && lost.test(clip.face());
	}

	/** Replaces {@code segment} by one with {@code kept} clips when its spans fit, else unplugs it. */
	private Optional<Segment> retighten(Segment segment, List<Clip> kept, CableLimits limits) {
		Segment after = new Segment(segment.a(), segment.b(), segment.color(), kept);
		Vec from = spot(segment.a(), segment.a().pos(), segment.a().pos());
		Vec to = spot(segment.b(), segment.b().pos(), segment.b().pos());
		if (!CableSpans.fits(CableSpans.points(from, kept, to), limits.maxLength())) {
			disconnect(segment.a());
			return Optional.empty();
		}
		unplug(segment);
		plug(after);
		return Optional.of(after);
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
		unplug(segment);
		forgetAlone(segment.a().pos());
		forgetAlone(segment.b().pos());
		return Optional.of(segment);
	}

	private void forgetAlone(DevicePos pos) {
		if (segments(pos).isEmpty()) {
			devices.remove(pos);
		}
	}

	/**
	 * Takes a device out of the graph with its cables.
	 *
	 * @param pos the device
	 * @return the cables it held
	 */
	public List<Segment> remove(DevicePos pos) {
		List<Segment> dropped = segments(pos);
		dropped.forEach(segment -> disconnect(segment.a()));
		return dropped;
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
		return !devices.containsKey(to)
				&& segments(from).stream().noneMatch(segment -> stretched(segment, from, to, limits.maxLength()));
	}

	private boolean stretched(Segment segment, DevicePos from, DevicePos to, double maxLength) {
		double before = touching(segment, from, from, from);
		double after = touching(moved(segment, from, to), from, to, to);
		return after > maxLength && after > before;
	}

	/**
	 * The longest span of {@code segment} that ends at the device standing at {@code device}, where the device of
	 * {@code from} stands at {@code to}.
	 */
	private double touching(Segment segment, DevicePos from, DevicePos to, DevicePos device) {
		List<Vec> points = CableSpans.points(spot(segment.a(), from, to), segment.clips(), spot(segment.b(), from, to));
		int last = points.size() - 1;
		double longest = 0;
		if (segment.a().pos().equals(device)) {
			longest = SocketSpots.distance(points.get(0), points.get(1));
		}
		if (segment.b().pos().equals(device)) {
			longest = Math.max(longest, SocketSpots.distance(points.get(last - 1), points.get(last)));
		}
		return longest;
	}

	private Vec spot(SocketRef socket, DevicePos from, DevicePos to) {
		Device device = devices.get(socket.pos().equals(to) ? from : socket.pos());
		return SocketSpots.of(device, socket.pos(), socket.socket());
	}

	private static Segment moved(Segment segment, DevicePos from, DevicePos to) {
		return new Segment(moved(segment.a(), from, to), moved(segment.b(), from, to), segment.color(), segment.clips());
	}

	private static SocketRef moved(SocketRef socket, DevicePos from, DevicePos to) {
		return socket.pos().equals(from) ? new SocketRef(to, socket.socket()) : socket;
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
		held.forEach(this::unplug);
		held.forEach(segment -> plug(moved(segment, from, to)));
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
		if (!sockets.containsKey(new SocketRef(pos, 0))) {
			return OptionalInt.of(0);
		}
		return sockets.containsKey(new SocketRef(pos, 1)) ? OptionalInt.empty() : OptionalInt.of(1);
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
