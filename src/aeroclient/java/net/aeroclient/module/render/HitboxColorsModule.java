package net.aeroclient.module.render;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ColorSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.EntityHanging;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;

/**
 * AeroHitbox (was "Hitbox Colors"): Minecraft's hitboxes (the F3+B boxes),
 * your way. Show them always, only while a key has them on, only for what
 * you're looking at, or never; pick which kinds of things get a box and the
 * color of each; a different color for what you're looking at and for mobs
 * that were just hit (so you can see when they can be hit again); and see-
 * through sides.
 *
 * Fair play: the boxes are the real, normal hitboxes (never bigger), they're
 * hidden behind walls like everything else, and servers that turn off debug
 * info (reducedDebugInfo) turn them off too, the same as F3+B.
 */
public class HitboxColorsModule extends Module {

	private static HitboxColorsModule instance;

	private final ModeSetting show = add(new ModeSetting("Show Condition", "When to draw hitboxes. \"Toggled\" uses the "
			+ "toggle key; F3+B still works too.", "Always", "Always", "Toggled", "Hovered", "Never"));
	private final KeybindSetting toggleKey = add(new KeybindSetting("Toggle Key",
			"Turns the hitboxes on and off when Show Condition is Toggled.", 0));

	private final BooleanSetting playersOn = add(new BooleanSetting("Show Players", "Boxes around other players.", true));
	private final ColorSetting players = add(new ColorSetting("Players", "Box color for players.", 0xFF4FA8FF, false));
	private final BooleanSetting selfOn = add(new BooleanSetting("Show Self", "A box around you (in third person).", false));
	private final ColorSetting self = add(new ColorSetting("Self", "Box color for you.", 0xFF9AE6B4, false));
	private final BooleanSetting mobsOn = add(new BooleanSetting("Show Mobs", "Boxes around animals and villagers.", true));
	private final ColorSetting mobs = add(new ColorSetting("Mobs", "Box color for animals and villagers.",
			0xFFFFFFFF, false));
	private final BooleanSetting monstersOn = add(new BooleanSetting("Show Monsters", "Boxes around monsters.", true));
	private final ColorSetting monsters = add(new ColorSetting("Monsters", "Box color for monsters.", 0xFFFF6B6B,
			false));
	private final BooleanSetting projectilesOn = add(new BooleanSetting("Show Projectiles",
			"Boxes around arrows, snowballs, fireballs and wither skulls.", true));
	private final ColorSetting projectiles = add(new ColorSetting("Projectiles", "Box color for projectiles.",
			0xFFFFA94D, false));
	private final BooleanSetting itemsOn = add(new BooleanSetting("Show Items", "Boxes around dropped items.", true));
	private final ColorSetting items = add(new ColorSetting("Items", "Box color for dropped items.", 0xFFFACC15,
			false));
	private final BooleanSetting xpOn = add(new BooleanSetting("Show XP", "Boxes around experience orbs.", false));
	private final ColorSetting xp = add(new ColorSetting("XP", "Box color for experience orbs.", 0xFFB6F35C, false));
	private final BooleanSetting standsOn = add(new BooleanSetting("Show Armor Stands & Frames",
			"Boxes around armor stands, item frames and paintings.", false));
	private final ColorSetting stands = add(new ColorSetting("Armor Stands & Frames", "Box color for armor stands and "
			+ "frames.", 0xFFC4B5FD, false));

	private final BooleanSetting hoverOn = add(new BooleanSetting("Different Color on Hover",
			"Another color for the thing you're looking at.", false));
	private final ColorSetting hover = add(new ColorSetting("Hover Color", "Box color for what you're looking at.",
			0xFFFFFFFF, false));
	private final BooleanSetting iframesOn = add(new BooleanSetting("Different Color in I-Frames", "Another color while "
			+ "a mob or player was just hit and can't be hurt yet, so you can see when to hit again.", false));
	private final ColorSetting iframes = add(new ColorSetting("I-Frames Color", "Box color right after a hit.",
			0xFFFF3B3B, false));
	private final BooleanSetting sides = add(new BooleanSetting("Sides", "Fill the box's sides with see-through color.",
			false));
	private final BooleanSetting eyes = add(new BooleanSetting("Eye Line", "Show the red line at eye height.", true));
	private final BooleanSetting look = add(new BooleanSetting("Look Line", "Show the blue line where it's looking.",
			true));

	private boolean toggled = false;

	public HitboxColorsModule() {
		super("AeroHitbox", "Hitboxes your way: when, for what, and in which colors.", Category.RENDER, 0);
		renamedFrom("Hitbox Colors");
		instance = this;
		this.toggleKey.visibleWhen(() -> this.show.is("Toggled"));
		this.players.visibleWhen(this.playersOn::isOn);
		this.self.visibleWhen(this.selfOn::isOn);
		this.mobs.visibleWhen(this.mobsOn::isOn);
		this.monsters.visibleWhen(this.monstersOn::isOn);
		this.projectiles.visibleWhen(this.projectilesOn::isOn);
		this.items.visibleWhen(this.itemsOn::isOn);
		this.xp.visibleWhen(this.xpOn::isOn);
		this.stands.visibleWhen(this.standsOn::isOn);
		this.hover.visibleWhen(this.hoverOn::isOn);
		this.iframes.visibleWhen(this.iframesOn::isOn);
		// tabs on the settings page, like OneClient's
		tab("Players", this.playersOn, this.players, this.selfOn, this.self);
		tab("Mobs", this.mobsOn, this.mobs, this.monstersOn, this.monsters);
		tab("Projectiles", this.projectilesOn, this.projectiles);
		tab("Items & Other", this.itemsOn, this.items, this.xpOn, this.xp, this.standsOn, this.stands);
		listen(KeyEvent.class, this::onKey);
		listen(net.aeroclient.event.TickEvent.class, e -> explainHidden());
	}

	/** Set when saved settings carry the marker below (saved by this version or newer). */
	private boolean savedByNewVersion = false;
	private Object explainedFor = null;

	@Override
	public void saveExtra(org.json.JSONObject json) {
		super.saveExtra(json);
		json.put("showFix", 1);
	}

	@Override
	public void loadExtra(org.json.JSONObject json) {
		super.loadExtra(json);
		this.savedByNewVersion = json.optInt("showFix", 0) >= 1;
	}

	@Override
	protected void onEnable() {
		this.explainedFor = null;
		// before 3.4.0, settings from "Hitbox Colors" were set to Toggled with no toggle key: nothing showed until F3+B
		if (!this.savedByNewVersion && this.show.is("Toggled") && this.toggleKey.get() <= 0) {
			this.show.set("Always");
			net.aeroclient.config.ConfigManager.markDirty();
		}
		this.savedByNewVersion = true;
		if (this.show.is("Toggled") && this.toggleKey.get() <= 0) {
			Toasts.info("AeroHitbox", "Show Condition is Toggled: press F3+B, set a Toggle Key, or pick Always.");
		} else if (this.show.is("Never")) {
			Toasts.info("AeroHitbox", "Show Condition is Never: pick Always to see hitboxes.");
		}
	}

	/** Once per world or server: says so when hitboxes can't show there (reduced debug info), so it isn't a mystery. */
	private void explainHidden() {
		if (this.mc.world == null || this.mc.player == null || this.explainedFor == this.mc.world) {
			return;
		}
		if (!this.mc.isReducedDebug() || this.show.is("Never")) {
			return;
		}
		this.explainedFor = this.mc.world;
		if (this.mc.gameSettings.reducedDebugInfo) {
			Toasts.warning("AeroHitbox: hitboxes hidden", "Reduced Debug Info is on in your Chat Settings. Turn it off to see hitboxes.");
		} else {
			Toasts.warning("AeroHitbox: hitboxes hidden here", "This server hides hitboxes (reduced debug info, like F3+B). "
					+ "A server owner can change it: /gamerule reducedDebugInfo false");
		}
	}

	private void onKey(KeyEvent e) {
		int key = this.toggleKey.get();
		if (key > 0 && e.isPressed() && !e.isRepeat() && e.getKey() == key && this.mc.currentScreen == null
				&& this.show.is("Toggled")) {
			this.toggled = !this.toggled;
			Toasts.info("AeroHitbox", this.toggled ? "Hitboxes on" : "Hitboxes off");
		}
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	@Override
	protected void loadOldSettings(org.json.JSONObject settings) {
		// (Hitbox Colors only colored the F3+B boxes; AeroHitbox shows them by itself: "Always", the default)
		if (settings.optBoolean("Hide Item Boxes", false)) {
			this.itemsOn.set(false);
		}
	}

	private enum Kind {
		PLAYER, SELF, MOB, MONSTER, PROJECTILE, ITEM, XP, STAND, OTHER
	}

	private static Kind kind(Entity e) {
		if (e == Minecraft.getMinecraft().player) {
			return Kind.SELF;
		}
		if (e instanceof EntityPlayer) {
			return Kind.PLAYER;
		}
		if (e instanceof EntityArmorStand || e instanceof EntityHanging) {
			return Kind.STAND;
		}
		if (e instanceof IMob) {
			return Kind.MONSTER;
		}
		if (e instanceof EntityLivingBase) {
			return Kind.MOB;
		}
		if (e instanceof IProjectile || e instanceof EntityThrowable || e instanceof EntityFireball) {
			return Kind.PROJECTILE;
		}
		if (e instanceof EntityItem) {
			return Kind.ITEM;
		}
		if (e instanceof EntityXPOrb) {
			return Kind.XP;
		}
		return Kind.OTHER;
	}

	private boolean kindOn(Kind k) {
		switch (k) {
			case PLAYER:
				return this.playersOn.isOn();
			case SELF:
				return this.selfOn.isOn();
			case MOB:
				return this.mobsOn.isOn();
			case MONSTER:
				return this.monstersOn.isOn();
			case PROJECTILE:
				return this.projectilesOn.isOn();
			case ITEM:
				return this.itemsOn.isOn();
			case XP:
				return this.xpOn.isOn();
			case STAND:
				return this.standsOn.isOn();
			default:
				return true;
		}
	}

	private int kindColor(Kind k) {
		switch (k) {
			case PLAYER:
				return this.players.getColor();
			case SELF:
				return this.self.getColor();
			case MONSTER:
				return this.monsters.getColor();
			case PROJECTILE:
				return this.projectiles.getColor();
			case ITEM:
				return this.items.getColor();
			case XP:
				return this.xp.getColor();
			case STAND:
				return this.stands.getColor();
			default:
				return this.mobs.getColor();
		}
	}

	private static boolean hovered(Entity e) {
		Minecraft mc = Minecraft.getMinecraft();
		return mc.objectMouseOver != null && mc.objectMouseOver.entityHit == e;
	}

	/**
	 * True if this entity's hitbox should be drawn. {@code vanilla} is whether
	 * F3+B is on. The game still skips invisible entities, and everything when
	 * the server turns off debug info.
	 */
	public static boolean shouldDraw(Entity e, boolean vanilla) {
		if (!isActive()) {
			return vanilla;
		}
		HitboxColorsModule m = instance;
		boolean on;
		switch (m.show.get()) {
			case "Always":
				on = true;
				break;
			case "Toggled":
				on = m.toggled || vanilla;
				break;
			case "Hovered":
				on = vanilla || hovered(e);
				break;
			default: // Never
				on = false;
				break;
		}
		return on && m.kindOn(kind(e));
	}

	/** True if this entity's box shouldn't be drawn at all (F3+B with its kind turned off). */
	public static boolean hide(Entity e) {
		return isActive() && !instance.kindOn(kind(e));
	}

	/** The box color (0xRRGGBB) for this entity. */
	public static int color(Entity e) {
		if (!isActive()) {
			return 0xFFFFFF;
		}
		HitboxColorsModule m = instance;
		if (m.iframesOn.isOn() && e instanceof EntityLivingBase && ((EntityLivingBase) e).hurtTime > 0) {
			return m.iframes.getColor() & 0xFFFFFF;
		}
		if (m.hoverOn.isOn() && hovered(e)) {
			return m.hover.getColor() & 0xFFFFFF;
		}
		return m.kindColor(kind(e)) & 0xFFFFFF;
	}

	/**
	 * Draws the 12 edges of a box as separate lines. (Minecraft's own box joins
	 * the edges with lines it hides by making them see-through at one end,
	 * which shows up as faint diagonal lines here, so the hitbox uses this.)
	 */
	public static void lineBox(double x0, double y0, double z0, double x1, double y1, double z1, float r, float g,
			float b, float a) {
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getBuffer();
		w.begin(1, DefaultVertexFormats.POSITION_COLOR);
		double[] xs = { x0, x1 }, ys = { y0, y1 }, zs = { z0, z1 };
		for (int i = 0; i < 2; i++) {
			for (int j = 0; j < 2; j++) {
				w.pos(x0, ys[i], zs[j]).color(r, g, b, a).endVertex(); // along x
				w.pos(x1, ys[i], zs[j]).color(r, g, b, a).endVertex();
				w.pos(xs[i], y0, zs[j]).color(r, g, b, a).endVertex(); // along y
				w.pos(xs[i], y1, zs[j]).color(r, g, b, a).endVertex();
				w.pos(xs[i], ys[j], z0).color(r, g, b, a).endVertex(); // along z
				w.pos(xs[i], ys[j], z1).color(r, g, b, a).endVertex();
			}
		}
		t.draw();
	}

	/** Fills the six sides of a box with one see-through color (each side drawn once). */
	public static void fillBox(double x0, double y0, double z0, double x1, double y1, double z1, float r, float g,
			float b, float a) {
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getBuffer();
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		double[][] faces = { //
				{ x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1 }, // bottom
				{ x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0 }, // top
				{ x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0 }, // north
				{ x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1 }, // south
				{ x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0 }, // west
				{ x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1 } }; // east
		for (double[] f : faces) {
			for (int i = 0; i < 12; i += 3) {
				w.pos(f[i], f[i + 1], f[i + 2]).color(r, g, b, a).endVertex();
			}
		}
		t.draw();
	}

	/** True if the box's sides should be filled with see-through color. */
	public static boolean fillSides() {
		return isActive() && instance.sides.isOn();
	}

	public static boolean showEyes() {
		return !isActive() || instance.eyes.isOn();
	}

	public static boolean showLook() {
		return !isActive() || instance.look.isOn();
	}
}
