package net.aeroclient.module.hud;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

/**
 * Shows more on the hunger bar (inspired by the AppleSkin mod; credit to it
 * for the idea, drawn our own way):
 * <ul>
 * <li><b>Saturation</b>: the hidden "fullness" that has to run out before your
 * hunger bar starts dropping. Saturated shanks get a gold outline, filling
 * from the right in quarters, like AppleSkin's.</li>
 * <li><b>Food preview</b>: while you hold food, the shanks it would fill (and
 * the saturation it would add) blink, so you can see if it's worth eating.</li>
 * </ul>
 * It only shows numbers the server already sends to your game.
 */
public class HungerSaturationModule extends Module {

	private static HungerSaturationModule instance;

	private final BooleanSetting saturation = add(new BooleanSetting("Show Saturation",
			"Saturated hunger shanks get a gold outline.", true));
	private final BooleanSetting preview = add(new BooleanSetting("Food Preview",
			"While you hold food, blink what it would fill.", true));

	public HungerSaturationModule() {
		super("Hunger & Saturation", "Shows saturation and what food will fill on the hunger bar.", Category.HUD, 0);
		instance = this;
	}

	/**
	 * Draws over the hunger bar. right is the right edge of the bar and y its
	 * top, the same as Minecraft uses; the icons texture is bound.
	 */
	public static void draw(Gui gui, EntityPlayer player, int right, int y) {
		HungerSaturationModule m = instance;
		if (m == null || !m.isEnabled()) {
			return;
		}
		int food = player.getFoodStats().getFoodLevel();
		float sat = player.getFoodStats().getSaturationLevel();
		Minecraft.getMinecraft().getTextureManager().bindTexture(Gui.ICONS);
		GlStateManager.enableBlend();

		// what the food in your hand would do
		int newFood = food;
		float newSat = sat;
		float blink = 0.0F;
		if (m.preview.isOn()) {
			ItemStack held = foodInHand(player);
			if (held != null) {
				ItemFood item = (ItemFood) held.getItem();
				int heal = item.getHealAmount(held);
				newFood = Math.min(20, food + heal);
				newSat = Math.min(newFood, sat + heal * item.getSaturationModifier(held) * 2.0F);
				blink = 0.35F + 0.3F * MathHelper.sin(Minecraft.getSystemTime() / 160.0F);
			}
		}

		// the hunger the food would fill, blinking
		if (newFood > food) {
			GlStateManager.blendFunc(770, 771);
			GlStateManager.color(1.0F, 1.0F, 1.0F, blink);
			for (int i = 0; i < 10; i++) {
				int x = right - i * 8 - 9;
				int half = i * 2 + 1;
				if (half < newFood && !(half < food)) {
					gui.drawTexturedModalRect(x, y, 52, 27, 9, 9);
				} else if (half == newFood && half > food) {
					gui.drawTexturedModalRect(x, y, 61, 27, 9, 9);
				}
			}
		}

		// saturation: a gold outline around the shanks
		if (m.saturation.isOn()) {
			outlines(right, y, 0.0F, sat, GOLD, 1.0F);
		}
		if (newSat > sat) {
			outlines(right, y, sat, newSat, GOLD_LIGHT, Math.min(1.0F, blink * 2.0F));
		}

		GlStateManager.enableBlend();
		GlStateManager.blendFunc(770, 771);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		Minecraft.getMinecraft().getTextureManager().bindTexture(Gui.ICONS);
	}

	private static final int GOLD = 0xFFF2B33D, GOLD_LIGHT = 0xFFFFE08A;

	/**
	 * The outline of a hunger shank, pixel by pixel (x, y), worked out from the
	 * shank in Minecraft's icons picture: the border around the meat and bone.
	 */
	private static final int[][] OUTLINE = { { 2, 0 }, { 3, 0 }, { 1, 1 }, { 4, 1 }, { 0, 2 }, { 5, 2 }, { 0, 3 },
			{ 6, 3 }, { 1, 4 }, { 6, 4 }, { 2, 5 }, { 6, 5 }, { 3, 6 }, { 4, 6 }, { 5, 6 }, { 7, 6 }, { 8, 6 },
			{ 6, 7 }, { 8, 7 }, { 6, 8 }, { 7, 8 } };

	/**
	 * Gold outlines over the shanks for saturation from "from" to "to" (each
	 * shank holds 2). A partly saturated shank gets part of its outline, from the
	 * right, in quarters.
	 */
	private static void outlines(int right, int y, float from, float to, int color, float alpha) {
		if (alpha <= 0.0F) {
			return;
		}
		int c = ((int) (alpha * 255.0F) << 24) | (color & 0xFFFFFF);
		for (int i = 0; i < 10; i++) {
			float lo = i * 2.0F;
			float start = Math.max(0.0F, Math.min(2.0F, from - lo)) / 2.0F;
			float end = Math.max(0.0F, Math.min(2.0F, to - lo)) / 2.0F;
			if (end <= start) {
				continue;
			}
			// round to quarters so a little saturation still shows a little outline
			float q = (float) Math.ceil(end * 4.0F) / 4.0F;
			float qs = (float) Math.ceil(start * 4.0F) / 4.0F;
			int minX = 9 - Math.round(9 * q), maxX = 9 - Math.round(9 * qs);
			int x = right - i * 8 - 9;
			for (int[] p : OUTLINE) {
				if (p[0] >= minX && p[0] < maxX) {
					Gui.drawRect(x + p[0], y + p[1], x + p[0] + 1, y + p[1] + 1, c);
				}
			}
		}
	}

	/** The food in your main hand, or else your off hand, or null. */
	private static ItemStack foodInHand(EntityPlayer player) {
		ItemStack main = player.getHeldItemMainhand();
		if (!main.func_190926_b() && main.getItem() instanceof ItemFood) {
			return main;
		}
		ItemStack off = player.getHeldItemOffhand();
		if (!off.func_190926_b() && off.getItem() instanceof ItemFood) {
			return off;
		}
		return null;
	}
}
