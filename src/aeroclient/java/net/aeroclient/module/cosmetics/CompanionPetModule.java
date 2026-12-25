package net.aeroclient.module.cosmetics;

import net.aeroclient.cosmetics.Shapes;
import net.aeroclient.event.Render3DEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.MathHelper;

/**
 * A little companion that floats next to you and follows you around. It's
 * only a picture on your screen: it isn't a mob, other players can't see it,
 * and it can't touch anything.
 */
public class CompanionPetModule extends Module {

	private static CompanionPetModule instance;

	public static final String[] PETS = { "Slime", "Aero Bot", "Ghost", "Fox", "Bee" };

	private final ModeSetting pet = add(new ModeSetting("Pet", "Which companion follows you.", "Aero Bot", PETS));
	private final BooleanSetting firstPerson = add(new BooleanSetting("In First Person", "Show it in first person too.", true));

	private double px, py, pz;
	private boolean placed;
	private float yaw;

	public CompanionPetModule() {
		super("Companion Pet", "A little pet that floats beside you. Only you see it.", Category.COSMETICS, 0);
		instance = this;
		listen(Render3DEvent.class, e -> draw(e.getPartialTicks()));
	}

	public static String current() {
		return instance != null && instance.isEnabled() ? instance.pet.get() : null;
	}

	public static void choose(String name) {
		if (instance == null) {
			return;
		}
		if (name != null) {
			instance.pet.set(name);
		}
		instance.setEnabled(name != null);
	}

	@Override
	protected void onEnable() {
		this.placed = false;
	}

	private void draw(float partialTicks) {
		if (net.aeroclient.replay.ReplayViewer.active()) {
			return; // (not in replays: it would float where you are now)
		}
		if (this.mc.player == null || (this.mc.gameSettings.thirdPersonView == 0 && !this.firstPerson.isOn())) {
			return;
		}
		double ex = this.mc.player.prevPosX + (this.mc.player.posX - this.mc.player.prevPosX) * partialTicks;
		double ey = this.mc.player.prevPosY + (this.mc.player.posY - this.mc.player.prevPosY) * partialTicks;
		double ez = this.mc.player.prevPosZ + (this.mc.player.posZ - this.mc.player.prevPosZ) * partialTicks;
		float bodyYaw = this.mc.player.renderYawOffset;
		// a spot just behind your left shoulder
		double rad = Math.toRadians(bodyYaw);
		double tx = ex + Math.cos(rad) * 0.9D + Math.sin(rad) * 0.5D;
		double tz = ez + Math.sin(rad) * 0.9D - Math.cos(rad) * 0.5D;
		double ty = ey + 1.7D;
		if (!this.placed || (tx - this.px) * (tx - this.px) + (tz - this.pz) * (tz - this.pz) > 100.0D) {
			this.px = tx;
			this.py = ty;
			this.pz = tz;
			this.placed = true;
		}
		// it drifts after you, a little behind
		this.px += (tx - this.px) * 0.08D;
		this.py += (ty - this.py) * 0.08D;
		this.pz += (tz - this.pz) * 0.08D;
		this.yaw += MathHelper.wrapDegrees(this.mc.player.rotationYawHead - this.yaw) * 0.1F;
		float time = (this.mc.player.ticksExisted + partialTicks);
		float bob = MathHelper.sin(time * 0.1F) * 0.08F;

		RenderManager rm = this.mc.getRenderManager();
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) (this.px - rm.viewerPosX), (float) (this.py + bob - rm.viewerPosY),
				(float) (this.pz - rm.viewerPosZ));
		GlStateManager.rotate(-this.yaw, 0.0F, 1.0F, 0.0F);
		GlStateManager.scale(1.0F, -1.0F, 1.0F); // model space: y points down, like the hats
		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.disableCull();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getBuffer();
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		drawPet(w, this.pet.get(), time);
		t.draw();
		GlStateManager.enableTexture2D();
		GlStateManager.enableCull();
		GlStateManager.disableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.popMatrix();
	}

	/** Pets are about 0.3 blocks big; the front faces -z after the turn above (+z is its face here). */
	private static void drawPet(WorldRenderer w, String pet, float time) {
		double s = 0.15D;
		boolean blink = (int) (time / 4) % 30 == 0;
		double eyeH = blink ? 0.01D : 0.05D;
		switch (pet) {
		case "Slime":
			Shapes.box(w, -s, -s, -s, s, s, s, 0xFF4ADE80, 0.75F);
			Shapes.box(w, -0.08, -0.04, s, 0.08, 0.06, s + 0.01, 0xFF166534, 0.9F);
			eyes(w, s, 0xFF14532D, eyeH);
			break;
		case "Ghost":
			Shapes.box(w, -s, -s, -s, s, s * 1.4, s, 0xFFF8FAFC, 0.6F);
			eyes(w, s, 0xFF111827, eyeH);
			break;
		case "Fox":
			Shapes.box(w, -s, -s, -s, s, s, s, 0xFFF97316, 1.0F);
			Shapes.box(w, -s, 0.03, s - 0.01, s, s, s + 0.01, 0xFFFFF7ED, 1.0F);
			Shapes.box(w, -s, -s - 0.08, -0.04, -s + 0.07, -s, 0.04, 0xFFEA580C, 1.0F);
			Shapes.box(w, s - 0.07, -s - 0.08, -0.04, s, -s, 0.04, 0xFFEA580C, 1.0F);
			eyes(w, s + 0.01, 0xFF1C1917, eyeH);
			break;
		case "Bee":
			Shapes.box(w, -s, -s, -s, s, s, s, 0xFFFACC15, 1.0F);
			Shapes.box(w, -s - 0.005, -0.03, -s - 0.005, s + 0.005, 0.03, s + 0.005, 0xFF1C1917, 1.0F);
			Shapes.box(w, -s - 0.12, -s - 0.02, -0.05, -s, -s + 0.06, 0.05, 0xFFE0F2FE, 0.7F);
			Shapes.box(w, s, -s - 0.02, -0.05, s + 0.12, -s + 0.06, 0.05, 0xFFE0F2FE, 0.7F);
			eyes(w, s + 0.01, 0xFF1C1917, eyeH);
			break;
		default: // Aero Bot
			Shapes.box(w, -s, -s, -s, s, s, s, 0xFF2563EB, 1.0F);
			Shapes.box(w, -0.11, -0.09, s - 0.01, 0.11, 0.07, s + 0.01, 0xFF0B1220, 1.0F);
			Shapes.box(w, -0.07, -0.05, s + 0.01, -0.03, -0.05 + eyeH, s + 0.02, 0xFF7DD3FC, 1.0F);
			Shapes.box(w, 0.03, -0.05, s + 0.01, 0.07, -0.05 + eyeH, s + 0.02, 0xFF7DD3FC, 1.0F);
			Shapes.box(w, -0.01, -s - 0.1, -0.01, 0.01, -s, 0.01, 0xFF93C5FD, 1.0F);
			Shapes.box(w, -0.03, -s - 0.14, -0.03, 0.03, -s - 0.08, 0.03, 0xFF38BDF8, 1.0F);
			return;
		}
	}

	private static void eyes(WorldRenderer w, double z, int color, double h) {
		Shapes.box(w, -0.08, -0.06, z, -0.03, -0.06 + h, z + 0.01, color, 1.0F);
		Shapes.box(w, 0.03, -0.06, z, 0.08, -0.06 + h, z + 0.01, color, 1.0F);
	}
}
