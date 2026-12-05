package net.aeroclient.module.render;

import java.util.List;

import com.carrotsearch.hppc.IntFloatHashMap;
import com.carrotsearch.hppc.IntHashSet;

import net.aeroclient.event.Render3DEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.event.WorldLoadEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Little numbers pop up over animals and monsters when they lose health (and,
 * if you like, green ones when they heal), then float up and fade. Players
 * are left out on purpose: showing how much health another player has lost
 * isn't something vanilla shows, so it stays fair.
 */
public class DamageNumbersModule extends Module {

	private static final int MAX = 40;
	private static final long LIFE = 1200L; // ms
	private static final double RANGE_SQ = 32.0D * 32.0D;

	private final BooleanSetting heals = add(new BooleanSetting("Show Healing", "Green numbers when a mob heals.", false));

	private final IntFloatHashMap lastHealth = new IntFloatHashMap();
	private final IntHashSet seen = new IntHashSet();
	private int ticks = 0;

	// the numbers on screen (a small ring, oldest replaced first)
	private final double[] px = new double[MAX], py = new double[MAX], pz = new double[MAX];
	private final String[] text = new String[MAX];
	private final int[] color = new int[MAX];
	private final long[] born = new long[MAX];
	private int next = 0;

	public DamageNumbersModule() {
		super("Damage Numbers", "Numbers pop up over mobs when they take damage.", Category.RENDER, 0);
		listen(TickEvent.class, e -> tick());
		listen(Render3DEvent.class, e -> draw(e.getPartialTicks()));
		listen(WorldLoadEvent.class, e -> {
			this.lastHealth.clear();
			java.util.Arrays.fill(this.born, 0L);
		});
	}

	private void tick() {
		if (this.mc.world == null || this.mc.player == null) {
			return;
		}
		boolean cleanup = ++this.ticks % 100 == 0;
		if (cleanup) {
			this.seen.clear();
		}
		List<Entity> entities = this.mc.world.loadedEntityList;
		for (int i = 0, n = entities.size(); i < n; i++) {
			Entity e = entities.get(i);
			if (!(e instanceof EntityLivingBase) || e instanceof EntityPlayer
					|| e.getDistanceSqToEntity(this.mc.player) > RANGE_SQ) {
				continue;
			}
			int id = e.getEntityId();
			if (cleanup) {
				this.seen.add(id);
			}
			float health = ((EntityLivingBase) e).getHealth();
			if (this.lastHealth.containsKey(id)) {
				float before = this.lastHealth.get(id);
				float change = health - before;
				if (change < -0.05F) {
					spawn(e, "-" + amount(-change), 0xFFFF5555);
				} else if (change > 0.05F && this.heals.isOn() && health > 0.0F) {
					spawn(e, "+" + amount(change), 0xFF55FF55);
				}
			}
			this.lastHealth.put(id, health);
		}
		if (cleanup) { // forget mobs that are gone
			int[] keys = this.lastHealth.keys().toArray();
			for (int k : keys) {
				if (!this.seen.contains(k)) {
					this.lastHealth.remove(k);
				}
			}
		}
	}

	/** "3" or "2.5": half hearts are as fine as health goes. */
	private static String amount(float v) {
		float rounded = Math.round(v * 2.0F) / 2.0F;
		return rounded == (int) rounded ? String.valueOf((int) rounded) : String.valueOf(rounded);
	}

	private void spawn(Entity e, String s, int c) {
		int i = this.next;
		this.next = (this.next + 1) % MAX;
		double jitter = 0.35D;
		this.px[i] = e.posX + (Math.random() - 0.5D) * jitter;
		this.py[i] = e.posY + e.height + 0.25D;
		this.pz[i] = e.posZ + (Math.random() - 0.5D) * jitter;
		this.text[i] = s;
		this.color[i] = c;
		this.born[i] = Minecraft.getSystemTime();
	}

	private void draw(float partialTicks) {
		long now = Minecraft.getSystemTime();
		RenderManager rm = this.mc.getRenderManager();
		FontRenderer font = this.mc.fontRendererObj;
		boolean any = false;
		for (int i = 0; i < MAX; i++) {
			long age = now - this.born[i];
			if (this.born[i] == 0L || age > LIFE) {
				continue;
			}
			if (!any) {
				any = true;
				GlStateManager.disableLighting();
				GlStateManager.enableBlend();
				GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
				GlStateManager.depthMask(false);
			}
			float life = age / (float) LIFE;
			float rise = life * 0.6F;
			float alpha = life < 0.6F ? 1.0F : 1.0F - (life - 0.6F) / 0.4F;
			float pop = life < 0.12F ? 0.7F + life / 0.12F * 0.5F : 1.2F - Math.min(0.2F, (life - 0.12F)); // a little pop
			int a = Math.max(8, Math.round(alpha * 255.0F));
			GlStateManager.pushMatrix();
			GlStateManager.translate((float) (this.px[i] - rm.viewerPosX), (float) (this.py[i] + rise - rm.viewerPosY),
					(float) (this.pz[i] - rm.viewerPosZ));
			EaglercraftGPU.glNormal3f(0.0F, 1.0F, 0.0F);
			GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
			GlStateManager.rotate((this.mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * rm.playerViewX, 1.0F, 0.0F, 0.0F);
			float s = 0.025F * pop;
			GlStateManager.scale(-s, -s, s);
			String t = this.text[i];
			font.drawString(t, -font.getStringWidth(t) / 2.0F, 0.0F, (a << 24) | (this.color[i] & 0xFFFFFF), true);
			GlStateManager.popMatrix();
		}
		if (any) {
			GlStateManager.depthMask(true);
			GlStateManager.disableBlend();
			GlStateManager.enableLighting();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}
}
