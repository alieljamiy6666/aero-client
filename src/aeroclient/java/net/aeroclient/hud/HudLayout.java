package net.aeroclient.hud;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.module.Module;

/**
 * Auto Arrange: keeps HUD elements from landing on top of each other.
 *
 * Elements the player has moved stay exactly where they were put. Elements
 * still at their starting spot are placed one by one (in menu order): if the
 * starting spot is taken, the element moves to the nearest free spot just
 * below or above whatever is in the way. If its column is full, it starts a
 * new column next to it. So turning on lots of HUD elements
 * at once gives a tidy stack instead of a pile. Minecraft's own scoreboard
 * counts as taken too.
 *
 * The layout is worked out once per frame and is only a few rectangle checks.
 */
public final class HudLayout {

	private static final float GAP = 2.0F;
	/** Half the width of the hotbar (and boss bar), plus a little room. */
	private static final float MIDDLE_HALF = 93.0F;

	private static final IdentityHashMap<HudModule, float[]> spots = new IdentityHashMap<>();
	private static final List<HudModule> enabled = new ArrayList<>();
	private static final List<float[]> taken = new ArrayList<>(); // {x, y, w, h}

	private static float screenW = -1.0F, screenH = -1.0F;
	private static boolean stale = true;
	private static boolean building = false;

	private HudLayout() {
	}

	/**
	 * Called once a frame before HUD elements are drawn (by the in-game HUD and
	 * the HUD editor), so sizes that changed since the last frame are used.
	 */
	public static void nextFrame(float width, float height) {
		screenW = width;
		screenH = height;
		stale = true;
	}

	/** The arranged top-left corner for this element, or null to use its own spot. */
	static float[] spot(HudModule m, float width, float height) {
		if (building) {
			return null;
		}
		if (width > 0.0F) {
			if (width != screenW) {
				screenW = width;
				stale = true;
			}
		}
		if (height > 0.0F) {
			if (height != screenH) {
				screenH = height;
				stale = true;
			}
		}
		if (screenW <= 0.0F || screenH <= 0.0F) {
			return null;
		}
		if (stale) {
			build();
		}
		return spots.get(m);
	}

	private static void build() {
		stale = false;
		building = true;
		try {
			spots.clear();
			enabled.clear();
			taken.clear();
			if (AeroClient.MODULES == null) {
				return;
			}
			// on phones and tablets room is tight: panels showing nothing right now (no potion effects, not on a server) take none
			boolean tight = net.aeroclient.input.TouchInput.touchMode();
			for (Module m : AeroClient.MODULES.getModules()) {
				if (m instanceof HudModule && m.isEnabled() && (!tight || ((HudModule) m).hasContent())) {
					enabled.add((HudModule) m);
				}
			}
			// Minecraft's own scoreboard, when a server shows one and the Scoreboard Editor is off
			float[] board = net.aeroclient.module.hud.ScoreboardModule.vanillaArea(screenW, screenH);
			if (board != null) {
				taken.add(board);
			}
			// the touch buttons on phones and tablets: info panels slide out from under them
			net.aeroclient.input.TouchControls.coveredAreas(screenW, screenH, taken);
			// elements the player placed (or that place themselves) go first and never move
			for (HudModule m : enabled) {
				if (!m.isAutoArranged()) {
					taken.add(new float[] { m.getX(screenW), m.getY(screenH), m.getWidth(), m.getHeight() });
				}
			}
			for (HudModule m : enabled) {
				if (m.isAutoArranged()) {
					float[] s = place(m);
					spots.put(m, s);
					taken.add(new float[] { s[0], s[1], m.getWidth(), m.getHeight() });
				}
			}
		} catch (Throwable t) {
			// never let a layout problem break the HUD: everything falls back to its own spot
			spots.clear();
		} finally {
			building = false;
		}
	}

	/**
	 * Finds a free spot for an element: the nearest free height in its own
	 * column (just below or above whatever is in the way), else the same in a
	 * new column beside it, else its normal spot.
	 */
	private static float[] place(HudModule m) {
		float w = m.getWidth(), h = m.getHeight();
		float startX = m.naturalX(screenW), startY = m.naturalY(screenH);
		Anchor anchor = m.getAnchor();
		float x = startX;
		for (int column = 0; column < 4; column++) {
			float y = nearestFreeY(x, startY, w, h, anchor.row == 2);
			if (!Float.isNaN(y)) {
				return new float[] { x, y };
			}
			if (anchor.column == 1) {
				break; // centered elements don't wander sideways
			}
			// step sideways past whatever is in the way at this height (or the whole column)
			float edge = anchor.column == 0 ? columnRight(x, startY, w, h) + GAP : columnLeft(x, startY, w, h) - GAP - w;
			// side elements never wander into the middle strip (hotbar, boss bar and compass width)
			float middleLeft = screenW / 2.0F - MIDDLE_HALF, middleRight = screenW / 2.0F + MIDDLE_HALF;
			if (edge < 0.0F || edge + w > screenW || (anchor.column == 0 ? edge + w > middleLeft : edge < middleRight)) {
				break;
			}
			x = edge;
		}
		// no free room anywhere (a small screen with lots on): the spot in its own column that covers the least
		return new float[] { startX, leastCoveredY(startX, startY, w, h) };
	}

	/** Of the heights next to other elements in this column, the one where this covers the least of them. */
	private static float leastCoveredY(float x, float startY, float w, float h) {
		float best = startY, bestArea = coveredArea(x, startY, w, h);
		for (int i = 0, n = taken.size(); i < n && bestArea > 0.0F; i++) {
			float[] r = taken.get(i);
			for (int side = 0; side < 2; side++) {
				float y = side == 1 ? r[1] - GAP - h : r[1] + r[3] + GAP;
				if (y < 0.0F || y + h > screenH) {
					continue;
				}
				float area = coveredArea(x, y, w, h);
				if (area < bestArea - 0.5F) {
					bestArea = area;
					best = y;
				}
			}
		}
		return best;
	}

	private static float coveredArea(float x, float y, float w, float h) {
		float sum = 0.0F;
		for (int i = 0, n = taken.size(); i < n; i++) {
			float[] r = taken.get(i);
			float ow = Math.min(x + w, r[0] + r[2]) - Math.max(x, r[0]);
			float oh = Math.min(y + h, r[1] + r[3]) - Math.max(y, r[1]);
			if (ow > 0.0F && oh > 0.0F) {
				sum += ow * oh;
			}
		}
		return sum;
	}

	/**
	 * The free height closest to startY at this x, or NaN if the column is
	 * full. Looks the usual way first (down for elements at the top or middle,
	 * up for ones at the bottom), so a column fills in order like a list.
	 */
	private static float nearestFreeY(float x, float startY, float w, float h, boolean preferUp) {
		if (overlapping(x, startY, w, h) == null) {
			return startY;
		}
		float y = nearestFreeY(x, startY, w, h, preferUp, true);
		return Float.isNaN(y) ? nearestFreeY(x, startY, w, h, preferUp, false) : y;
	}

	private static float nearestFreeY(float x, float startY, float w, float h, boolean preferUp, boolean onlyUsualWay) {
		float best = Float.NaN, bestDistance = Float.MAX_VALUE;
		for (int i = 0, n = taken.size(); i < n; i++) {
			float[] r = taken.get(i);
			if (!(r[0] < x + w + GAP && r[0] + r[2] + GAP > x)) {
				continue; // not in this column
			}
			for (int side = 0; side < 2; side++) {
				float y = side == 1 ? r[1] - GAP - h : r[1] + r[3] + GAP; // just above or just below it
				if (onlyUsualWay && (preferUp ? y > startY : y < startY)) {
					continue;
				}
				if (y < 0.0F || y + h > screenH || overlapping(x, y, w, h) != null) {
					continue;
				}
				float distance = Math.abs(y - startY);
				if (distance < bestDistance) {
					bestDistance = distance;
					best = y;
				}
			}
		}
		return best;
	}

	private static float[] overlapping(float x, float y, float w, float h) {
		for (int i = 0, n = taken.size(); i < n; i++) {
			float[] r = taken.get(i);
			if (x < r[0] + r[2] + GAP && x + w + GAP > r[0] && y < r[1] + r[3] + GAP && y + h + GAP > r[1]) {
				return r;
			}
		}
		return null;
	}

	/** True if this rectangle sits beside (x, w) horizontally and (y, h) vertically, with the gap. */
	private static boolean inBand(float[] r, float x, float y, float w, float h) {
		return r[0] < x + w && r[0] + r[2] > x && r[1] < y + h + GAP && r[1] + r[3] + GAP > y;
	}

	/** Right edge of whatever shares this column at this height (or anywhere in the column, if nothing does). */
	private static float columnRight(float x, float y, float w, float h) {
		float right = Float.NaN, any = x + w;
		for (int i = 0, n = taken.size(); i < n; i++) {
			float[] r = taken.get(i);
			if (r[0] < x + w && r[0] + r[2] > x) {
				any = Math.max(any, r[0] + r[2]);
				if (inBand(r, x, y, w, h)) {
					right = Float.isNaN(right) ? r[0] + r[2] : Math.max(right, r[0] + r[2]);
				}
			}
		}
		return Float.isNaN(right) ? any : right;
	}

	/** Left edge of whatever shares this column at this height (or anywhere in the column, if nothing does). */
	private static float columnLeft(float x, float y, float w, float h) {
		float left = Float.NaN, any = x;
		for (int i = 0, n = taken.size(); i < n; i++) {
			float[] r = taken.get(i);
			if (r[0] < x + w && r[0] + r[2] > x) {
				any = Math.min(any, r[0]);
				if (inBand(r, x, y, w, h)) {
					left = Float.isNaN(left) ? r[0] : Math.min(left, r[0]);
				}
			}
		}
		return Float.isNaN(left) ? any : left;
	}
}
