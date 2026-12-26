package net.aeroclient.replay;

import net.aeroclient.replay.editor.ReplayEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/**
 * The "You" camera in replays, the way you saw it: your hand with the item you held, and your hotbar, hearts,
 * hunger, armor and XP from that moment. Following someone else (your own worlds only), you see their hand and
 * the item they held, but never their health or hotbar.
 */
public final class ReplayPov {

	private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
	/** Whose arm the hand drawing uses right now (null: yours, like normal). */
	private static AbstractClientPlayer armOwner;
	private static Replay.Hud stacksFor;
	private static final ItemStack[] stacks = new ItemStack[9];

	private ReplayPov() {
	}

	/** The player ghost the You camera looks through, or null. */
	private static AbstractClientPlayer pov() {
		Minecraft mc = Minecraft.getMinecraft();
		if (!ReplayViewer.active() || !ReplayEditor.pov || ReplayViewer.camera() != ReplayViewer.CAM_YOU || ReplayViewer.pathDriving()
				|| mc.gameSettings.thirdPersonView != 0) {
			return null;
		}
		Entity e = ReplayViewer.followedEntity();
		return e instanceof AbstractClientPlayer && e != mc.player && ReplayViewer.isGhost(e) ? (AbstractClientPlayer) e : null;
	}

	/** True when the replay draws the hand itself (the You camera). */
	public static boolean handShown() {
		return pov() != null;
	}

	/** The arm to draw in first person: the ghost's while the replay draws it, otherwise yours. */
	public static AbstractClientPlayer armOwner(AbstractClientPlayer normal) {
		return armOwner != null ? armOwner : normal;
	}

	/** Draws the ghost's hand and held items (called by the game where it draws your hand). */
	public static void renderHand(ItemRenderer renderer, float partialTicks) {
		AbstractClientPlayer p = pov();
		if (p == null) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		float pitch = p.rotationPitch, yaw = p.rotationYaw;
		GlStateManager.pushMatrix();
		GlStateManager.rotate(pitch, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
		RenderHelper.enableStandardItemLighting();
		GlStateManager.popMatrix();
		int light = mc.world.getCombinedLight(new BlockPos(p.posX, p.posY + p.getEyeHeight(), p.posZ), 0);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light & 65535), (float) (light >> 16));
		GlStateManager.enableRescaleNormal();
		armOwner = p;
		try {
			float swing = p.isSwingInProgress ? p.swingProgress : 0.0F;
			renderer.renderItemInFirstPerson(p, partialTicks, pitch, EnumHand.MAIN_HAND, swing, p.getHeldItemMainhand(), 0.0F);
			ItemStack off = p.getHeldItemOffhand();
			if (!off.func_190926_b()) {
				renderer.renderItemInFirstPerson(p, partialTicks, pitch, EnumHand.OFF_HAND, 0.0F, off, 0.0F);
			}
		} finally {
			armOwner = null;
		}
		GlStateManager.disableRescaleNormal();
		RenderHelper.disableStandardItemLighting();
	}

	/** True when the hotbar and bars are shown: the You camera, following you, in a replay that has them. */
	public static boolean hudShown() {
		return pov() != null && ReplayViewer.followingYou() && ReplayViewer.hudNow() != null;
	}

	/**
	 * Draws your hotbar, hearts, hunger, armor and XP from this moment of the replay, in a box on the screen (the game
	 * view), at the size they'd be if the game filled the screen.
	 */
	public static void drawHud(float boxX, float boxY, float boxW, float boxH, int screenW) {
		Replay.Hud h = ReplayViewer.hudNow();
		if (!hudShown() || h == null || boxW < 40 || boxH < 30) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		float s = boxW / screenW;
		int w = screenW, ht = (int) (boxH / s);
		GlStateManager.pushMatrix();
		GlStateManager.translate(boxX, boxY, 0.0F);
		GlStateManager.scale(s, s, 1.0F);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableBlend();
		GlStateManager.enableAlpha();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		int cx = w / 2;
		// the hotbar
		mc.getTextureManager().bindTexture(WIDGETS);
		Gui.drawModalRectWithCustomSizedTexture(cx - 91, ht - 22, 0, 0, 182, 22, 256, 256);
		Gui.drawModalRectWithCustomSizedTexture(cx - 91 - 1 + h.slot * 20, ht - 22 - 1, 0, 22, 24, 22, 256, 256);
		if (!h.creative) {
			bars(mc, h, w, ht);
		}
		// the items in it
		if (stacksFor != h) {
			stacksFor = h;
			for (int i = 0; i < 9; i++) {
				Item item = h.items[i] == 0 ? null : Item.getItemById(h.items[i]);
				stacks[i] = item == null ? ItemStack.field_190927_a : new ItemStack(item, Math.max(1, h.counts[i]), h.metas[i]);
				if (item != null && (h.glint & (1 << i)) != 0 && !stacks[i].hasEffect()) {
					stacks[i].addEnchantment(net.minecraft.init.Enchantments.UNBREAKING, 1); // (just for the shimmer)
				}
			}
		}
		RenderItem ri = mc.getRenderItem();
		GlStateManager.enableRescaleNormal();
		RenderHelper.enableGUIStandardItemLighting();
		for (int i = 0; i < 9; i++) {
			if (!stacks[i].func_190926_b()) {
				int x = cx - 90 + i * 20 + 2, y = ht - 16 - 3;
				ri.renderItemAndEffectIntoGUI(stacks[i], x, y);
				ri.renderItemOverlays(mc.fontRendererObj, stacks[i], x, y);
			}
		}
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableRescaleNormal();
		GlStateManager.disableDepth();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.popMatrix();
	}

	/** Hearts, hunger, armor and the XP bar, laid out like the game's own. */
	private static void bars(Minecraft mc, Replay.Hud h, int w, int ht) {
		mc.getTextureManager().bindTexture(Gui.ICONS);
		int cx = w / 2, left = cx - 91, right = cx + 91;
		// XP
		Gui.drawModalRectWithCustomSizedTexture(left, ht - 29, 0, 64, 182, 5, 256, 256);
		int filled = (int) (Math.max(0, Math.min(1, h.xp)) * 183.0F);
		if (filled > 0) {
			Gui.drawModalRectWithCustomSizedTexture(left, ht - 29, 0, 69, filled, 5, 256, 256);
		}
		int top = ht - 39;
		float max = Math.max(1, h.maxHealth) + Math.max(0, h.absorption);
		int hearts = (int) Math.ceil(max / 2.0F), rows = (int) Math.ceil(hearts / 10.0F), rowH = Math.max(10 - (rows - 2), 3);
		// armor (above the hearts)
		if (h.armor > 0) {
			int ay = top - (rows - 1) * rowH - 10;
			for (int i = 0; i < 10; i++) {
				int u = i * 2 + 1 < h.armor ? 34 : i * 2 + 1 == h.armor ? 25 : 16;
				Gui.drawModalRectWithCustomSizedTexture(left + i * 8, ay, u, 9, 9, 9, 256, 256);
			}
		}
		// hearts (and gold absorption hearts after them)
		int health = (int) Math.ceil(h.health), absorb = (int) Math.ceil(h.absorption);
		for (int i = hearts - 1; i >= 0; i--) {
			int x = left + (i % 10) * 8, y = top - (i / 10) * rowH;
			Gui.drawModalRectWithCustomSizedTexture(x, y, 16, 0, 9, 9, 256, 256);
			int hp = i * 2;
			int maxHearts = (int) Math.ceil(Math.max(1, h.maxHealth) / 2.0F);
			if (i >= maxHearts) { // absorption
				int a = hp - maxHearts * 2;
				if (a + 1 < absorb) {
					Gui.drawModalRectWithCustomSizedTexture(x, y, 160, 0, 9, 9, 256, 256);
				} else if (a + 1 == absorb) {
					Gui.drawModalRectWithCustomSizedTexture(x, y, 169, 0, 9, 9, 256, 256);
				}
			} else if (hp + 1 < health) {
				Gui.drawModalRectWithCustomSizedTexture(x, y, 52, 0, 9, 9, 256, 256);
			} else if (hp + 1 == health) {
				Gui.drawModalRectWithCustomSizedTexture(x, y, 61, 0, 9, 9, 256, 256);
			}
		}
		// hunger
		for (int i = 0; i < 10; i++) {
			int x = right - i * 8 - 9;
			Gui.drawModalRectWithCustomSizedTexture(x, top, 16, 27, 9, 9, 256, 256);
			if (i * 2 + 1 < h.food) {
				Gui.drawModalRectWithCustomSizedTexture(x, top, 52, 27, 9, 9, 256, 256);
			} else if (i * 2 + 1 == h.food) {
				Gui.drawModalRectWithCustomSizedTexture(x, top, 61, 27, 9, 9, 256, 256);
			}
		}
		// the XP level
		if (h.level > 0) {
			FontRenderer fr = mc.fontRendererObj;
			String s = String.valueOf(h.level);
			int x = (w - fr.getStringWidth(s)) / 2, y = ht - 35;
			fr.drawString(s, x + 1, y, 0);
			fr.drawString(s, x - 1, y, 0);
			fr.drawString(s, x, y + 1, 0);
			fr.drawString(s, x, y - 1, 0);
			fr.drawString(s, x, y, 8453920);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			mc.getTextureManager().bindTexture(Gui.ICONS);
		}
	}
}
