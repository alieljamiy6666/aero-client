package net.aeroclient.module.utility;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.Render3DEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.event.WorldLoadEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.world.AeroBuildToolsScreen;
import net.aeroclient.world.BuildTools;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

/**
 * Creative build tools for your own worlds: [ and ] set the corners at the block you look at, V opens the tools
 * (fill, hollow box, walls, clear, replace, copy, paste, mirror, undo). The box shows as a blue outline.
 */
public class BuildToolsModule extends Module {

	private final KeybindSetting menuKey = add(new KeybindSetting("Menu Key", "Opens Build Tools (in your own worlds).", 47)); // V
	private final KeybindSetting corner1Key = add(new KeybindSetting("Corner 1 Key", "Sets corner 1 at the block you look at.", 26)); // [
	private final KeybindSetting corner2Key = add(new KeybindSetting("Corner 2 Key", "Sets corner 2 at the block you look at.", 27)); // ]
	private final ButtonSetting open = add(new ButtonSetting("Open Build Tools",
			"Fill, copy, paste and mirror in your own worlds.", () -> this.mc.displayGuiScreen(new AeroBuildToolsScreen(null))));

	public BuildToolsModule() {
		super("Build Tools", "Fill, copy, paste, mirror and undo in your own worlds. V opens them; [ and ] set corners.",
				Category.UTILITY, 0);
		enabledByDefault();
		listen(KeyEvent.class, e -> {
			if (!e.isPressed() || e.isRepeat() || e.getKey() == 0 || this.mc.currentScreen != null || this.mc.player == null) {
				return;
			}
			if (e.getKey() == this.menuKey.getKey()) {
				this.mc.displayGuiScreen(new AeroBuildToolsScreen(null));
			} else if (e.getKey() == this.corner1Key.getKey() || e.getKey() == this.corner2Key.getKey()) {
				boolean first = e.getKey() == this.corner1Key.getKey();
				String no = BuildTools.whyNot();
				BlockPos p = lookedAt();
				if (no != null) {
					this.mc.ingameGUI.setRecordPlaying(no, false);
				} else if (p == null) {
					this.mc.ingameGUI.setRecordPlaying("Look at a block to set the corner.", false);
				} else {
					if (first) {
						BuildTools.corner1 = p;
					} else {
						BuildTools.corner2 = p;
					}
					this.mc.ingameGUI.setRecordPlaying("Corner " + (first ? 1 : 2) + ": " + p.getX() + ", " + p.getY() + ", "
							+ p.getZ() + (BuildTools.hasBox() ? "  (" + BuildTools.size() + ")" : ""), false);
				}
			}
		});
		listen(TickEvent.class, e -> BuildTools.tick());
		listen(WorldLoadEvent.class, e -> BuildTools.reset());
		listen(Render3DEvent.class, e -> draw());
	}

	public static BlockPos lookedAt() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		RayTraceResult r = mc.objectMouseOver;
		return r != null && r.typeOfHit == RayTraceResult.Type.BLOCK ? r.getBlockPos() : null;
	}

	private void draw() {
		if (this.mc.player == null || (BuildTools.corner1 == null && BuildTools.corner2 == null && BuildTools.mirror == 0)
				|| !net.aeroclient.world.HostWorld.inOwnWorld()) {
			return;
		}
		RenderManager rm = this.mc.getRenderManager();
		double vx = rm.viewerPosX, vy = rm.viewerPosY, vz = rm.viewerPosZ;
		GlStateManager.pushMatrix();
		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		net.lax1dude.eaglercraft.opengl.EaglercraftGPU.glLineWidth(2.0F);
		GlStateManager.depthMask(false);
		if (BuildTools.hasBox()) {
			int[] b = BuildTools.box();
			RenderGlobal.drawBoundingBox(b[0] - vx - 0.002, b[1] - vy - 0.002, b[2] - vz - 0.002, b[3] + 1 - vx + 0.002,
					b[4] + 1 - vy + 0.002, b[5] + 1 - vz + 0.002, 0.30F, 0.64F, 0.97F, 1.0F);
		}
		corner(BuildTools.corner1, vx, vy, vz, 0.30F, 0.90F, 0.45F);
		corner(BuildTools.corner2, vx, vy, vz, 0.98F, 0.65F, 0.25F);
		if (BuildTools.mirror != 0) { // the mirror line, near you (gold)
			double c = BuildTools.mirrorCenter, y = Math.floor(this.mc.player.posY);
			if (BuildTools.mirror == 1) {
				double z = Math.floor(this.mc.player.posZ);
				RenderGlobal.drawBoundingBox(c - vx, y - vy, z - 12 - vz, c + 1 - vx, y + 0.02 - vy, z + 13 - vz, 0.98F, 0.80F, 0.20F, 0.9F);
			} else {
				double x = Math.floor(this.mc.player.posX);
				RenderGlobal.drawBoundingBox(x - 12 - vx, y - vy, c - vz, x + 13 - vx, y + 0.02 - vy, c + 1 - vz, 0.98F, 0.80F, 0.20F, 0.9F);
			}
		}
		GlStateManager.depthMask(true);
		GlStateManager.enableTexture2D();
		GlStateManager.disableBlend();
		GlStateManager.popMatrix();
	}

	private static void corner(BlockPos p, double vx, double vy, double vz, float r, float g, float b) {
		if (p != null) {
			RenderGlobal.drawBoundingBox(p.getX() - vx - 0.01, p.getY() - vy - 0.01, p.getZ() - vz - 0.01, p.getX() + 1.01 - vx,
					p.getY() + 1.01 - vy, p.getZ() + 1.01 - vz, r, g, b, 1.0F);
		}
	}
}
