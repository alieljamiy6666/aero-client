package net.aeroclient.hud;

import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.event.Render2DEvent;
import net.aeroclient.gui.HudEditorScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.ColorSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/**
 * A module that draws something on the HUD (FPS, coordinates, keystrokes...)
 * and can be moved and resized in the HUD editor.
 *
 * Every HUD module gets, for free:
 * <ul>
 * <li>a position: an {@link Anchor} plus a distance from it, stored as a
 * fraction of the screen size so the layout survives window resizes,</li>
 * <li>a Scale setting (also changed with the scroll wheel or corner handle in the editor),</li>
 * <li>a Background on/off setting and a Background Color.</li>
 * </ul>
 *
 * To make one, extend this class and fill in three methods:
 * {@link #getContentWidth()}, {@link #getContentHeight()} and
 * {@link #renderContent(boolean)}. Draw your content starting at (0, 0);
 * moving, scaling and the background are handled here.
 */
public abstract class HudModule extends Module {

	/** Space between the background's edge and the content. */
	public static final float PADDING = 4.0F;

	protected final NumberSetting scale;
	protected final BooleanSetting background;
	protected final ColorSetting backgroundColor;

	// the Designer tab (HUD Design Studio): where it is, and when it shows
	protected final BooleanSetting lockPosition;
	protected final BooleanSetting showInF3;
	protected final BooleanSetting showWithTab;
	protected final BooleanSetting showInMenus;
	protected final BooleanSetting showWhileChatting;
	protected final NumberSetting cornerRounding;
	protected final BooleanSetting border;
	protected final ColorSetting borderColor;

	private final Anchor defaultAnchor;
	private final float defaultX, defaultY;
	private Anchor anchor;
	private float offsetX, offsetY; // distance from the anchor, as a fraction of the screen size
	private boolean moved = false; // the player put it somewhere; Auto Arrange leaves it alone
	private boolean reportedProblem = false;

	/**
	 * @param anchor   where it starts (for example {@link Anchor#TOP_LEFT})
	 * @param offsetX  starting distance from that anchor, as a fraction of the screen width (0.01 = 1%)
	 * @param offsetY  starting distance from that anchor, as a fraction of the screen height
	 */
	protected HudModule(String name, String description, int keybind, Anchor anchor, float offsetX, float offsetY) {
		this(name, description, keybind, anchor, offsetX, offsetY, true);
	}

	/**
	 * @param backgroundOn whether the dark box behind it starts turned on
	 *                     (Keystrokes draws its own keys, so it starts with it off)
	 */
	protected HudModule(String name, String description, int keybind, Anchor anchor, float offsetX, float offsetY,
			boolean backgroundOn) {
		this(name, description, Category.HUD, keybind, anchor, offsetX, offsetY, backgroundOn);
	}

	/**
	 * @param category which menu group it's in; HUD elements that belong to
	 *                 another group (like the PvP Combo Counter) pass it here
	 */
	protected HudModule(String name, String description, Category category, int keybind, Anchor anchor,
			float offsetX, float offsetY, boolean backgroundOn) {
		super(name, description, category, keybind);
		// the HUD Design Studio's "Settings" tab, in its order: position, scale, background, (appearance), visibility
		ButtonSetting resetPos = add(new ButtonSetting("Reset Position", "Put it back where it started.", () -> {
			resetPosition();
			net.aeroclient.config.ConfigManager.markDirty();
		}));
		this.lockPosition = add(new BooleanSetting("Lock Position",
				"Stop it from being moved or resized by accident in the HUD editor.", false));
		this.scale = add(new NumberSetting("Scale",
				"How big it is on screen. You can also scroll over it in the HUD editor.", 1.0D, 0.5D, 3.0D, 0.05D));
		this.background = add(new BooleanSetting("Background", "Draw a dark box behind it.", backgroundOn));
		this.backgroundColor = add(
				new ColorSetting("Background Color", "The color of the box behind it.", 0x99101419, true));
		this.defaultAnchor = anchor;
		this.defaultX = offsetX;
		this.defaultY = offsetY;
		resetPosition();
		this.backgroundColor.visibleWhen(this.background::isOn);
		this.showInF3 = add(new BooleanSetting("Show on F3 Screen",
				"Keep showing it while the F3 debug screen is open.", false));
		this.showWithTab = add(new BooleanSetting("Show With Player List",
				"Keep showing it while you hold Tab to see the players.", true));
		this.showInMenus = add(new BooleanSetting("Show in Menus",
				"Keep showing it behind your inventory, chests and the pause menu.", true));
		this.showWhileChatting = add(new BooleanSetting("Show While Chatting",
				"Keep showing it while the chat box is open.", true));
		section("POSITION", resetPos, this.lockPosition);
		section("SCALE", this.scale);
		section("BACKGROUND", this.background);
		section("VISIBILITY", this.showInF3, this.showWithTab, this.showInMenus, this.showWhileChatting);
		// the "Designer" tab: colors and shape
		this.cornerRounding = add(new NumberSetting("Corner Rounding", "How round the background's corners are.",
				3.0D, 0.0D, 8.0D, 0.5D));
		this.border = add(new BooleanSetting("Border", "A thin line around the background.", false));
		this.borderColor = add(new ColorSetting("Border Color", "The color of the line around it.", 0xCC38BDF8, true));
		this.borderColor.visibleWhen(this.border::isOn);
		section("COLORS", this.backgroundColor);
		section("SHAPE", this.cornerRounding, this.border, this.borderColor);
		tab("Designer", this.backgroundColor, this.cornerRounding, this.border, this.borderColor);
		listen(Render2DEvent.class, e -> {
			// The HUD editor draws HUD elements itself
			if (!(this.mc.currentScreen instanceof HudEditorScreen) && isShownNow() && !HudWatch.takes(this)) {
				render(e.getWidth(), e.getHeight(), false);
			}
		});
	}

	/** The Designer tab's "when it shows" choices, for right now. */
	boolean isShownNow() {
		if (this.mc.gameSettings.showDebugInfo && !this.showInF3.isOn()) {
			return false; // steps aside for the F3 screen
		}
		if (!this.showWithTab.isOn() && this.mc.gameSettings.keyBindPlayerList.isKeyDown()
				&& this.mc.player != null && this.mc.player.connection != null // the player list is showing
				&& (!this.mc.isIntegratedServerRunning() || this.mc.player.connection.getPlayerInfoMap().size() > 1)) {
			return false;
		}
		if (this.mc.currentScreen != null) {
			boolean chat = this.mc.currentScreen instanceof net.minecraft.client.gui.GuiChat;
			if (chat ? !this.showWhileChatting.isOn() : !this.showInMenus.isOn()) {
				return false;
			}
		}
		return true;
	}

	/**
	 * VR: true puts it on the watch on your pointing hand's wrist (FPS, CPS, TPS and the like); false keeps it on the
	 * screen in front of you with the chat (the boss bar and the scoreboard).
	 */
	public boolean onVrWatch() {
		return true;
	}

	/** True when the HUD editor shouldn't move or resize it. */
	public boolean isLocked() {
		return this.lockPosition.isOn();
	}

	// ---------------- what each HUD module fills in ----------------

	/** Width of the content, before scaling, in GUI units. */
	protected abstract float getContentWidth();

	/** Height of the content, before scaling, in GUI units. */
	protected abstract float getContentHeight();

	/**
	 * Draws the content with its top-left corner at (0, 0).
	 *
	 * @param editing true in the HUD editor, where there may be no world or
	 *                player yet: show example values instead of crashing
	 */
	protected abstract void renderContent(boolean editing);

	/**
	 * False when there's nothing to show right now (for example Armor Status
	 * with no armor on). Then nothing is drawn in game, not even the
	 * background. The HUD editor always draws the element so it can be moved.
	 */
	protected boolean hasContent() {
		return true;
	}

	/** True while the HUD editor is open. */
	/** True when it has something to draw right now. */
	public final boolean showsAnything() {
		return hasContent();
	}

	protected final boolean isEditing() {
		return this.mc.currentScreen instanceof HudEditorScreen;
	}

	/** True when there's no world or player yet (the title screen), so example values should be shown. */
	protected final boolean isPreview() {
		return this.mc.world == null || this.mc.player == null;
	}

	/** Draws the box behind the content. HUD modules can change this (e.g. to add a border). */
	protected void drawBackground(float width, float height) {
		float r = this.cornerRounding.get().floatValue();
		RenderUtil.roundedRect(0, 0, width, height, r, this.backgroundColor.getColor());
		if (this.border.isOn()) {
			int c = this.borderColor.getColor();
			if (r < 1.5F) { // square corners: four thin lines
				RenderUtil.rect(0, 0, width, 1, c);
				RenderUtil.rect(0, height - 1, width, height, c);
				RenderUtil.rect(0, 1, 1, height - 1, c);
				RenderUtil.rect(width - 1, 1, width, height - 1, c);
			} else {
				RenderUtil.roundedOutline(0, 0, width, height, r, 1.0F, c);
			}
		}
	}

	/** Space between the background's edge and the content. HUD modules can change it. */
	protected float getPadding() {
		return PADDING;
	}

	// ---------------- size and position ----------------

	public float getScale() {
		return this.scale.getFloat();
	}

	public void setScale(double value) {
		this.scale.set(value);
	}

	/** Size on screen (after scaling), in GUI units. */
	public float getWidth() {
		return (getContentWidth() + getPadding() * 2.0F) * getScale();
	}

	public float getHeight() {
		return (getContentHeight() + getPadding() * 2.0F) * getScale();
	}

	public Anchor getAnchor() {
		return this.anchor;
	}

	/**
	 * Whether Auto Arrange may slide this element to a free spot: true until
	 * the player moves it. Elements that place themselves (like Armor Status
	 * next to the hotbar) say no.
	 */
	protected boolean canAutoArrange() {
		return true;
	}

	/** True when this element is still at its starting spot and Auto Arrange places it. */
	public final boolean isAutoArranged() {
		return !this.moved && canAutoArrange();
	}

	/** Left edge on a screen this wide, kept fully on screen (after Auto Arrange). */
	public float getX(float screenW) {
		if (isAutoArranged()) {
			float[] spot = HudLayout.spot(this, screenW, -1.0F);
			if (spot != null) {
				return spot[0];
			}
		}
		return naturalX(screenW);
	}

	/** Left edge from the anchor alone, ignoring Auto Arrange. */
	final float naturalX(float screenW) {
		float w = getWidth();
		float x;
		if (this.anchor.column == 0) {
			x = this.offsetX * screenW;
		} else if (this.anchor.column == 1) {
			x = screenW / 2.0F + this.offsetX * screenW - w / 2.0F;
		} else {
			x = screenW - this.offsetX * screenW - w;
		}
		return Math.max(0.0F, Math.min(x, screenW - w));
	}

	/** Top edge on a screen this tall, kept fully on screen (after Auto Arrange). */
	public float getY(float screenH) {
		if (isAutoArranged()) {
			float[] spot = HudLayout.spot(this, -1.0F, screenH);
			if (spot != null) {
				return spot[1];
			}
		}
		return naturalY(screenH);
	}

	/** Top edge from the anchor alone, ignoring Auto Arrange. */
	final float naturalY(float screenH) {
		float h = getHeight();
		float y;
		if (this.anchor.row == 0) {
			y = this.offsetY * screenH;
		} else if (this.anchor.row == 1) {
			y = screenH / 2.0F + this.offsetY * screenH - h / 2.0F;
		} else {
			y = screenH - this.offsetY * screenH - h;
		}
		return Math.max(0.0F, Math.min(y, screenH - h));
	}

	/**
	 * Moves the element so its top-left corner is at (x, y). Picks the nearest
	 * anchor and remembers the distance from it as a fraction of the screen.
	 */
	public void setPosition(float x, float y, float screenW, float screenH) {
		if (screenW <= 0.0F || screenH <= 0.0F) {
			return;
		}
		float w = getWidth(), h = getHeight();
		x = Math.max(0.0F, Math.min(x, screenW - w));
		y = Math.max(0.0F, Math.min(y, screenH - h));
		this.anchor = Anchor.pick(x + w / 2.0F, y + h / 2.0F, screenW, screenH);
		if (this.anchor.column == 0) {
			this.offsetX = x / screenW;
		} else if (this.anchor.column == 1) {
			this.offsetX = (x + w / 2.0F - screenW / 2.0F) / screenW;
		} else {
			this.offsetX = (screenW - x - w) / screenW;
		}
		if (this.anchor.row == 0) {
			this.offsetY = y / screenH;
		} else if (this.anchor.row == 1) {
			this.offsetY = (y + h / 2.0F - screenH / 2.0F) / screenH;
		} else {
			this.offsetY = (screenH - y - h) / screenH;
		}
		this.moved = true;
		ConfigManager.markDirty();
	}

	/** Puts the element back where it started (scale is a setting, so it's reset separately). */
	public void resetPosition() {
		this.anchor = this.defaultAnchor;
		this.offsetX = this.defaultX;
		this.offsetY = this.defaultY;
		this.moved = false;
	}

	/** "Reset Layout" in the HUD editor: back to the starting spot and size. */
	public void resetLayout() {
		resetPosition();
		setScale(1.0D);
	}

	@Override
	public void resetToDefaults() {
		super.resetToDefaults();
		resetPosition();
	}

	@Override
	public void resetSettings() {
		super.resetSettings();
		resetPosition();
		ConfigManager.markDirty();
	}

	// ---------------- drawing ----------------

	/**
	 * Draws the element where it belongs on a screen of this size: background
	 * first, then the content, scaled. Snapped to whole screen pixels so text
	 * stays sharp. Problems in a module's drawing are logged, not crashes.
	 */
	public final void render(float screenW, float screenH, boolean editing) {
		if (!editing && !hasContent()) {
			return;
		}
		float x = getX(screenW), y = getY(screenH);
		float pixels = this.mc.displayWidth / Math.max(1.0F, screenW); // screen pixels per GUI unit
		x = Math.round(x * pixels) / pixels;
		y = Math.round(y * pixels) / pixels;
		drawAt(x, y, editing);
	}

	/** VR: draws it with its top-left corner here (on the watch on your wrist), not at its place on the screen. */
	final void renderAt(float x, float y) {
		if (hasContent()) {
			drawAt(x, y, false);
		}
	}

	private void drawAt(float x, float y, boolean editing) {
		float s = getScale();
		GlStateManager.pushMatrix();
		try {
			GlStateManager.translate(x, y, 0.0F);
			GlStateManager.scale(s, s, 1.0F);
			if (this.background.isOn()) {
				float pad = getPadding();
				drawBackground(getContentWidth() + pad * 2.0F, getContentHeight() + pad * 2.0F);
			}
			GlStateManager.translate(getPadding(), getPadding(), 0.0F);
			renderContent(editing);
		} catch (Throwable t) {
			if (!this.reportedProblem) { // tell the player once, and keep the console readable
				this.reportedProblem = true;
				AeroClient.LOGGER.error("HUD module " + getName() + " failed to draw");
				AeroClient.LOGGER.error(t);
				net.aeroclient.toast.Toasts.error(getName() + " had a problem",
						"It couldn't draw, so it's skipped. The rest of the game keeps working.");
			}
		} finally {
			GlStateManager.popMatrix();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}

	// ---------------- saving ----------------

	@Override
	public void saveExtra(JSONObject json) {
		json.put("anchor", this.anchor.name());
		json.put("x", Math.round(this.offsetX * 100000.0D) / 100000.0D);
		json.put("y", Math.round(this.offsetY * 100000.0D) / 100000.0D);
		json.put("moved", this.moved);
	}

	@Override
	public void loadExtra(JSONObject json) {
		this.anchor = Anchor.fromName(json.optString("anchor", ""), this.defaultAnchor);
		this.offsetX = cleanOffset(json.optDouble("x", this.defaultX), this.defaultX);
		this.offsetY = cleanOffset(json.optDouble("y", this.defaultY), this.defaultY);
		if (json.has("moved")) {
			this.moved = json.optBoolean("moved", false);
		} else { // saved before Auto Arrange: moved if it isn't at the starting spot
			this.moved = this.anchor != this.defaultAnchor || Math.abs(this.offsetX - this.defaultX) > 0.0001F
					|| Math.abs(this.offsetY - this.defaultY) > 0.0001F;
		}
	}

	/** Keeps a saved offset sane: a number between -1 and 1 (broken values use the default). */
	private static float cleanOffset(double value, float fallback) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			return fallback;
		}
		return (float) Math.max(-1.0D, Math.min(1.0D, value));
	}
}
