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
 * hunger bar starts dropping. Saturated shanks glow gold.</li>
 * <li><b>Food preview</b>: while you hold food, the shanks it would fill (and
 * the saturation it would add) blink, so you can see if it's worth eating.</li>
 * </ul>
 * It only shows numbers the server already sends to your game.
 */
public class HungerSaturationModule extends Module {

	private static HungerSaturationModule instance;

	private final BooleanSetting saturation = add(new BooleanSetting("Show Saturation",
			"Saturated hunger shanks glow gold.", true));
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

		// saturation: a gold glow added on top of the shanks
		if (m.saturation.isOn() || newSat > sat) {
			GlStateManager.blendFunc(770, 1);
			if (m.saturation.isOn()) {
				glow(gui, right, y, 0.0F, sat, 0.55F);
			}
			if (newSat > sat) {
				glow(gui, right, y, sat, newSat, 0.55F * blink * 2.0F);
			}
		}

		GlStateManager.blendFunc(770, 771);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** Gold glow over the shanks covering saturation from "from" to "to" (each shank is 2). */
	private static void glow(Gui gui, int right, int y, float from, float to, float alpha) {
		GlStateManager.color(1.0F, 0.75F, 0.1F, Math.max(0.0F, Math.min(1.0F, alpha)));
		for (int i = 0; i < 10; i++) {
			float lo = i * 2.0F, hi = lo + 2.0F;
			if (to <= lo || from >= hi) {
				continue;
			}
			int x = right - i * 8 - 9;
			boolean wholeShank = to >= hi || to - lo > 1.0F;
			gui.drawTexturedModalRect(x, y, wholeShank ? 52 : 61, 27, 9, 9);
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
