package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ColorSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityThrowable;

/**
 * Colors for the hitboxes you see with F3+B, so players, mobs and items are
 * easy to tell apart, and options to hide the eye line, the look line and the
 * boxes around items and arrows. It only changes the colors of Minecraft's
 * own hitboxes; it doesn't make them bigger.
 */
public class HitboxColorsModule extends Module {

	private static HitboxColorsModule instance;

	private final ColorSetting players = add(new ColorSetting("Players", "Box color for players.", 0xFF4FA8FF, false));
	private final ColorSetting mobs = add(new ColorSetting("Mobs", "Box color for animals and monsters.", 0xFFFFFFFF, false));
	private final ColorSetting items = add(new ColorSetting("Items", "Box color for dropped items and arrows.", 0xFFFACC15, false));
	private final BooleanSetting eyes = add(new BooleanSetting("Eye Line", "Show the red line at eye height.", true));
	private final BooleanSetting look = add(new BooleanSetting("Look Line", "Show the blue line where it's looking.", true));
	private final BooleanSetting hideItems = add(new BooleanSetting("Hide Item Boxes",
			"No boxes around dropped items, experience orbs and arrows.", false));

	public HitboxColorsModule() {
		super("Hitbox Colors", "Colors for F3+B hitboxes, and options to hide some.", Category.RENDER, 0);
		instance = this;
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	private static boolean isSmallThing(Entity e) {
		return e instanceof EntityItem || e instanceof EntityXPOrb || e instanceof EntityArrow
				|| e instanceof EntityThrowable;
	}

	/** True if this entity's box shouldn't be drawn at all. */
	public static boolean hide(Entity e) {
		return isActive() && instance.hideItems.isOn() && isSmallThing(e);
	}

	/** The box color (0xRRGGBB) for this entity. */
	public static int color(Entity e) {
		if (!isActive()) {
			return 0xFFFFFF;
		}
		if (e instanceof EntityPlayer) {
			return instance.players.getColor() & 0xFFFFFF;
		}
		return (isSmallThing(e) ? instance.items.getColor() : instance.mobs.getColor()) & 0xFFFFFF;
	}

	public static boolean showEyes() {
		return !isActive() || instance.eyes.isOn();
	}

	public static boolean showLook() {
		return !isActive() || instance.look.isOn();
	}
}
