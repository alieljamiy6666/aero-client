package net.aeroclient.replay.editor;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The edits made to one replay in the Replay Editor: keyframe tracks (camera, FOV, time of day, speed, camera shake,
 * camera cuts, titles), the In and Out marks that say which part to export, and the music for the video. Saved with the replay as JSON. Keyframes sit on the
 * replay's own clock (ticks, 20 a second); between two keyframes the value moves smoothly, in a straight line, or
 * holds until the next one.
 */
public final class EditProject {

	public static final int CAMERA = 0, FOV = 1, TIME = 2, SPEED = 3, SHAKE = 4, CUTS = 5, TITLES = 6, KINDS = 7;
	public static final String[] NAMES = { "Camera", "FOV", "Time of Day", "Speed", "Camera Shake", "Camera Cuts", "Title" };
	/** The names on the timeline, where there's little room. */
	public static final String[] SHORT_NAMES = { "Camera", "FOV", "Time", "Speed", "Shake", "Cuts", "Titles" };
	/**
	 * How many numbers each kind of keyframe holds (the camera: x, y, z, yaw, pitch, roll; a camera cut: which camera,
	 * distance, height, turn, orbit speed; a title: seconds shown, size, place, color - and its words in {@link Key#text}).
	 */
	public static final int[] SIZES = { 6, 1, 1, 1, 1, 5, 4 };
	/** Each track's color on the timeline. */
	public static final int[] COLORS = { 0xFF38BDF8, 0xFFA78BFA, 0xFFFBBF24, 0xFF4ADE80, 0xFFF87171, 0xFFF472B6, 0xFFE2E8F0 };
	/** A title's sizes, places and colors. */
	public static final String[] TITLE_SIZES = { "Small", "Medium", "Big" }, TITLE_PLACES = { "Top", "Middle", "Bottom" },
			TITLE_COLOR_NAMES = { "White", "Yellow", "Blue", "Red", "Green" };
	public static final int[] TITLE_COLORS = { 0xFFFFFFFF, 0xFFFDE047, 0xFF38BDF8, 0xFFF87171, 0xFF4ADE80 };
	public static final int SMOOTH = 0, LINEAR = 1, HOLD = 2;
	public static final String[] EASE_NAMES = { "Smooth", "Linear", "Hold" };

	/** One keyframe: when (in ticks), the values, and how it moves on to the next one. */
	public static final class Key {
		public int tick;
		public final double[] v;
		public int ease;
		/** A title's words (other keyframes: empty). */
		public String text = "";

		Key(int tick, double[] v, int ease) {
			this.tick = tick;
			this.v = v;
			this.ease = ease;
		}

		Key copy() {
			Key k = new Key(this.tick, this.v.clone(), this.ease);
			k.text = this.text;
			return k;
		}
	}

	private final List<List<Key>> tracks = new ArrayList<>();
	/** Each track can be turned off without deleting its keyframes. */
	public final boolean[] on = new boolean[KINDS];
	/** The part to export, in ticks (-1 = not set). */
	public int in = -1, out = -1;
	/** Music under the exported video: a song from the music library (empty = none), how loud, and where in the song to start. */
	public String musicId = "", musicName = "";
	public double musicVolume = 0.8D, musicStart;

	public EditProject() {
		for (int i = 0; i < KINDS; i++) {
			this.tracks.add(new ArrayList<>());
			this.on[i] = true;
		}
	}

	public List<Key> keys(int kind) {
		return this.tracks.get(kind);
	}

	/** True if this track is on and has at least one keyframe. */
	public boolean has(int kind) {
		return this.on[kind] && !this.tracks.get(kind).isEmpty();
	}

	public boolean empty() {
		for (List<Key> t : this.tracks) {
			if (!t.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Adds a keyframe (or changes the one already at that tick) and returns it. */
	public Key add(int kind, int tick, double[] values) {
		List<Key> t = this.tracks.get(kind);
		for (Key k : t) {
			if (k.tick == tick) {
				System.arraycopy(values, 0, k.v, 0, Math.min(values.length, k.v.length));
				return k;
			}
		}
		double[] v = new double[SIZES[kind]];
		System.arraycopy(values, 0, v, 0, Math.min(values.length, v.length));
		Key k = new Key(tick, v, kind == CUTS || kind == TITLES ? HOLD : SMOOTH); // (a cut is a jump to another camera)
		t.add(k);
		sort(kind);
		return k;
	}

	public void remove(int kind, Key k) {
		this.tracks.get(kind).remove(k);
	}

	public void sort(int kind) {
		this.tracks.get(kind).sort((a, b) -> Integer.compare(a.tick, b.tick));
	}

	/** Moves a keyframe in time (while it's dragged, it can pass over others; see {@link #dropped}). */
	public void move(int kind, Key k, int tick) {
		k.tick = tick;
		sort(kind);
	}

	/** A dragged keyframe was let go: if another one is at the same moment, it replaces that one. */
	public void dropped(int kind, Key k) {
		this.tracks.get(kind).removeIf(o -> o != k && o.tick == k.tick);
	}

	/** Which track a keyframe is on, or -1. */
	public int kindOf(Key k) {
		for (int i = 0; i < KINDS; i++) {
			if (this.tracks.get(i).contains(k)) {
				return i;
			}
		}
		return -1;
	}

	/** The first and last keyframe of every track together, or null if there are none. */
	public int[] keyRange() {
		int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
		for (List<Key> t : this.tracks) {
			for (Key k : t) {
				lo = Math.min(lo, k.tick);
				hi = Math.max(hi, k.tick);
			}
		}
		return lo > hi ? null : new int[] { lo, hi };
	}

	// ---------------- working out the value at any moment ----------------

	// ---------------- titles ----------------

	/** How long a title shows, in ticks. */
	public static int titleTicks(Key k) {
		return (int) Math.round(Math.max(0.5D, k.v[0]) * 20.0D);
	}

	/** The title showing at time t, or null. (The latest one that has started and not ended yet.) */
	public Key titleAt(double t) {
		if (!has(TITLES)) {
			return null;
		}
		Key showing = null;
		for (Key k : this.tracks.get(TITLES)) {
			if (k.tick <= t && t < k.tick + titleTicks(k) && !k.text.trim().isEmpty()) {
				showing = k;
			}
		}
		return showing;
	}

	/** How see-through a title is at time t: it fades in and out over 8 ticks (0.4 seconds). */
	public static float titleAlpha(Key k, double t) {
		double into = t - k.tick, left = k.tick + titleTicks(k) - t;
		double fade = Math.min(8.0D, titleTicks(k) / 3.0D);
		return (float) Math.max(0.0D, Math.min(1.0D, Math.min(into / fade, left / fade)));
	}

	/** The values of a track at time t (ticks, with fractions), or null if it has no keyframes or is off. */
	public double[] eval(int kind, double t) {
		if (!has(kind)) {
			return null;
		}
		List<Key> keys = this.tracks.get(kind);
		int n = keys.size();
		if (n == 1 || t <= keys.get(0).tick) {
			return keys.get(0).v.clone();
		}
		if (t >= keys.get(n - 1).tick) {
			return keys.get(n - 1).v.clone();
		}
		int i = 0;
		while (i < n - 2 && keys.get(i + 1).tick <= t) {
			i++;
		}
		Key a = keys.get(i), b = keys.get(i + 1);
		if (a.ease == HOLD || kind == CUTS) {
			return a.v.clone();
		}
		double span = Math.max(1, b.tick - a.tick);
		double s = (t - a.tick) / span;
		int size = SIZES[kind];
		double[] out = new double[size];
		for (int c = 0; c < size; c++) {
			boolean angle = kind == CAMERA && c == 3;
			double pa = a.v[c], pb = unwrap(angle, pa, b.v[c]);
			if (a.ease == LINEAR) {
				out[c] = pa + (pb - pa) * s;
			} else {
				// smooth: a curve through the keyframes (each keyframe's slope comes from its neighbours)
				double ma = slope(kind, keys, i, c), mb = slope(kind, keys, i + 1, c);
				double s2 = s * s, s3 = s2 * s;
				out[c] = (2 * s3 - 3 * s2 + 1) * pa + (s3 - 2 * s2 + s) * span * ma + (-2 * s3 + 3 * s2) * pb + (s3 - s2) * span * mb;
				if (kind != CAMERA) {
					// speed, FOV, time and shake never swing past their keyframes (a slow-motion stretch stays slow,
					// it doesn't dip to almost stopped in the middle)
					out[c] = Math.max(Math.min(pa, pb), Math.min(Math.max(pa, pb), out[c]));
				}
			}
		}
		return out;
	}

	/** For yaw: picks the way round that turns the least (350 degrees to 10 degrees turns 20, not 340). */
	private static double unwrap(boolean angle, double from, double to) {
		if (!angle) {
			return to;
		}
		double d = ((to - from) % 360.0D + 540.0D) % 360.0D - 180.0D;
		return from + d;
	}

	/** The slope (change per tick) at keyframe i: flat at the ends, so the camera eases in and out. */
	private static double slope(int kind, List<Key> keys, int i, int c) {
		if (i <= 0 || i >= keys.size() - 1) {
			return 0.0D;
		}
		Key prev = keys.get(i - 1), next = keys.get(i + 1), me = keys.get(i);
		boolean angle = kind == CAMERA && c == 3;
		double p0 = unwrap(angle, me.v[c], prev.v[c]), p2 = unwrap(angle, me.v[c], next.v[c]);
		return (p2 - p0) / Math.max(1, next.tick - prev.tick);
	}

	// ---------------- copies (for undo) and saving ----------------

	public EditProject copy() {
		EditProject p = new EditProject();
		for (int i = 0; i < KINDS; i++) {
			for (Key k : this.tracks.get(i)) {
				p.tracks.get(i).add(k.copy());
			}
			p.on[i] = this.on[i];
		}
		p.in = this.in;
		p.out = this.out;
		p.musicId = this.musicId;
		p.musicName = this.musicName;
		p.musicVolume = this.musicVolume;
		p.musicStart = this.musicStart;
		return p;
	}

	public String toJson() {
		JSONObject j = new JSONObject();
		j.put("v", 1);
		j.put("in", this.in);
		j.put("out", this.out);
		JSONArray tr = new JSONArray();
		for (int i = 0; i < KINDS; i++) {
			JSONObject t = new JSONObject();
			t.put("on", this.on[i]);
			JSONArray ks = new JSONArray();
			for (Key k : this.tracks.get(i)) {
				JSONArray a = new JSONArray();
				a.put(k.tick);
				a.put(k.ease);
				for (double d : k.v) {
					a.put(Math.round(d * 1000.0D) / 1000.0D);
				}
				if (i == TITLES) {
					a.put(k.text);
				}
				ks.put(a);
			}
			t.put("keys", ks);
			tr.put(t);
		}
		j.put("tracks", tr);
		if (!this.musicId.isEmpty()) {
			JSONObject m = new JSONObject();
			m.put("id", this.musicId);
			m.put("name", this.musicName);
			m.put("volume", Math.round(this.musicVolume * 100.0D) / 100.0D);
			m.put("start", Math.round(this.musicStart * 10.0D) / 10.0D);
			j.put("music", m);
		}
		return j.toString();
	}

	public static EditProject fromJson(String s) {
		EditProject p = new EditProject();
		if (s == null || s.isEmpty()) {
			return p;
		}
		try {
			JSONObject j = new JSONObject(s);
			p.in = j.optInt("in", -1);
			p.out = j.optInt("out", -1);
			JSONArray tr = j.optJSONArray("tracks");
			for (int i = 0; tr != null && i < Math.min(KINDS, tr.length()); i++) {
				JSONObject t = tr.getJSONObject(i);
				p.on[i] = t.optBoolean("on", true);
				JSONArray ks = t.optJSONArray("keys");
				for (int n = 0; ks != null && n < ks.length(); n++) {
					JSONArray a = ks.getJSONArray(n);
					double[] v = new double[SIZES[i]];
					for (int c = 0; c < v.length && c + 2 < a.length(); c++) {
						v[c] = a.getDouble(c + 2);
					}
					Key k = new Key(a.getInt(0), v, Math.max(0, Math.min(2, a.getInt(1))));
					if (i == TITLES) {
						k.text = a.optString(2 + SIZES[i], "");
					}
					p.tracks.get(i).add(k);
				}
				p.sort(i);
			}
			JSONObject m = j.optJSONObject("music");
			if (m != null) {
				p.musicId = m.optString("id", "");
				p.musicName = m.optString("name", "");
				p.musicVolume = Math.max(0.0D, Math.min(1.0D, m.optDouble("volume", 0.8D)));
				p.musicStart = Math.max(0.0D, m.optDouble("start", 0.0D));
			}
		} catch (Throwable t) {
			net.aeroclient.AeroClient.LOGGER.warn("Replay edits couldn't be read: " + t);
		}
		return p;
	}
}
