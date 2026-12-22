package net.aeroclient.gui.lobby;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.AeroClient;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.buffer.FloatBuffer;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

/**
 * The party lobby on the main menu (Step 39, like a Fortnite lobby and the
 * OneClient party photo): a little holiday plaza made of real blocks, with
 * you and your party standing on the grass in front of it. Your friends stand
 * at your sides; empty spots show "+ Invite".
 *
 * The plaza is drawn once into a display list (fast to draw again), then
 * every frame: the sky, the plaza with soft fog, and the players. Name tags
 * and buttons are 2D: {@link #project} says where a point of the lobby is on
 * the screen.
 */
public final class LobbyScene {

	/** Someone standing in the lobby. */
	public static final class Spot {
		public final String name;
		public final ResourceLocation skin;
		public final boolean slim;
		public final ResourceLocation cape;
		public final boolean you;
		/** Where they stand (x along the line) and, once drawn, their tag's screen spot. */
		public float x, z;
		public float tagX, tagY, footX, footY, top, bottom, left, right;
		public boolean visible;
		/** Extra movement: lift (blocks up, for a hop) and spin (degrees around), for screens that animate you. */
		public float lift, spin;

		public Spot(String name, ResourceLocation skin, boolean slim, ResourceLocation cape, boolean you) {
			this.name = name;
			this.skin = skin;
			this.slim = slim;
			this.cape = cape;
			this.you = you;
		}
	}

	private static LobbyWorld world;
	private static int list = -1;
	private static String builtFor = null;
	private static boolean failed = false;
	private static ModelPlayer steve, alex;
	private static final FloatBuffer FOG = GLAllocation.createDirectFloatBuffer(16);

	// the camera (fixed, with a slow drift so it feels alive)
	private static final float FOV = 40.0F;
	private float camX, camY, camZ, pitch, yaw;
	private float aspect = 1.0F;
	private int screenW, screenH;

	private LobbyScene() {
	}

	private static final LobbyScene INSTANCE = new LobbyScene();

	public static LobbyScene get() {
		return INSTANCE;
	}

	/** The lobby's sky colours: top and horizon (soft, a little hazy, like the photo). */
	private static final int SKY_TOP = 0xFF9CB6D3, SKY_LOW = 0xFFDCE4EC;

	/** Builds the plaza into a display list (again if the resource packs changed). */
	private static void build() {
		Minecraft mc = Minecraft.getMinecraft();
		String packs = String.valueOf(mc.gameSettings.resourcePacks) + mc.gameSettings.fancyGraphics;
		if (list != -1 && packs.equals(builtFor)) {
			return;
		}
		if (failed && packs.equals(builtFor)) {
			return;
		}
		builtFor = packs;
		try {
			if (world == null) {
				world = LobbyWorld.build();
			}
			if (list == -1) {
				list = EaglercraftGPU.glGenLists();
			}
			BlockRendererDispatcher blocks = mc.getBlockRendererDispatcher();
			Tessellator t = Tessellator.getInstance();
			WorldRenderer b = t.getBuffer();
			b.begin(7, DefaultVertexFormats.BLOCK);
			for (int x = world.minX(); x <= world.maxX(); x++) {
				for (int y = world.minY(); y <= world.maxY(); y++) {
					for (int z = world.minZ(); z <= world.maxZ(); z++) {
						if (!world.has(x, y, z)) {
							continue;
						}
						BlockPos pos = new BlockPos(x, y, z);
						net.minecraft.block.state.IBlockState st = world.getBlockState(pos);
						if (st.getMaterial() != net.minecraft.block.material.Material.AIR) {
							blocks.renderBlock(st, pos, world, b);
						}
					}
				}
			}
			t.uploadDisplayList(list);
			failed = false;
		} catch (Throwable e) {
			failed = true;
			AeroClient.LOGGER.warn("The party lobby couldn't be built: " + e);
		}
	}

	private void camera(float time) {
		// looking down a little at the spot where the party stands, drifting very slowly
		this.camX = 0.3F + (float) Math.sin(time * 0.00011) * 0.3F;
		this.camY = 3.7F;
		this.camZ = 11.5F;
		float lookY = 1.35F;
		this.pitch = (float) Math.toDegrees(Math.atan2(this.camY - lookY, this.camZ));
		this.yaw = (float) Math.sin(time * 0.00007) * 1.2F;
	}

	/**
	 * Where a point of the lobby is on the screen (GUI pixels): {x, y}, or
	 * null when it's behind the camera.
	 */
	public float[] project(float x, float y, float z) {
		float px = x - this.camX, py = y - this.camY, pz = z - this.camZ;
		double ya = Math.toRadians(this.yaw), pa = Math.toRadians(this.pitch);
		// around y (yaw), then around x (pitch), like the GL calls in draw()
		float x1 = (float) (px * Math.cos(ya) + pz * Math.sin(ya));
		float z1 = (float) (-px * Math.sin(ya) + pz * Math.cos(ya));
		float y2 = (float) (py * Math.cos(pa) - z1 * Math.sin(pa));
		float z2 = (float) (py * Math.sin(pa) + z1 * Math.cos(pa));
		if (z2 >= -0.05F) {
			return null;
		}
		float f = (float) (1.0 / Math.tan(Math.toRadians(FOV / 2.0)));
		float nx = (f / this.aspect) * x1 / -z2, ny = f * y2 / -z2;
		return new float[] { (nx * 0.5F + 0.5F) * this.screenW, (1.0F - (ny * 0.5F + 0.5F)) * this.screenH };
	}

	/** True when the lobby can be drawn on this computer (if building it failed, the menu uses its usual background). */
	public boolean ready() {
		build();
		return list != -1 && !failed;
	}

	/**
	 * Draws the whole lobby: sky, plaza, players. Call first in the menu's
	 * drawScreen (it leaves the GUI's 2D drawing as it found it).
	 */
	public void draw(int screenW, int screenH, List<Spot> spots, float lookX, float lookY) {
		Minecraft mc = Minecraft.getMinecraft();
		this.screenW = screenW;
		this.screenH = screenH;
		this.aspect = (float) mc.displayWidth / Math.max(1, mc.displayHeight);
		float time = (float) (EagRuntime.steadyTimeMillis() % 100000000L);
		camera(time);

		// the sky (2D, behind everything)
		net.aeroclient.util.RenderUtil.gradientV(0, 0, screenW, screenH, SKY_TOP, SKY_LOW);

		build();
		GlStateManager.matrixMode(RealOpenGLEnums.GL_PROJECTION);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.gluPerspective(FOV, this.aspect, 0.05F, 160.0F);
		GlStateManager.matrixMode(RealOpenGLEnums.GL_MODELVIEW);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.rotate(this.pitch, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotate(this.yaw, 0.0F, 1.0F, 0.0F);
		GlStateManager.translate(-this.camX, -this.camY, -this.camZ);

		GlStateManager.clear(RealOpenGLEnums.GL_DEPTH_BUFFER_BIT);
		GlStateManager.enableDepth();
		GlStateManager.depthMask(true);
		GlStateManager.disableBlend();
		GlStateManager.enableAlpha();
		GlStateManager.alphaFunc(516, 0.1F);
		GlStateManager.enableCull();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

		// a soft haze in the distance, like the photo's blurry background
		float fr = ((SKY_LOW >> 16) & 255) / 255.0F, fg = ((SKY_LOW >> 8) & 255) / 255.0F, fb = (SKY_LOW & 255) / 255.0F;
		FOG.clear();
		FOG.put(fr).put(fg).put(fb).put(1.0F);
		FOG.flip();
		EaglercraftGPU.glFog(RealOpenGLEnums.GL_FOG_COLOR, FOG);
		GlStateManager.setFog(RealOpenGLEnums.GL_LINEAR);
		GlStateManager.setFogStart(17.0F);
		GlStateManager.setFogEnd(62.0F);
		GlStateManager.enableFog();

		if (list != -1 && !failed) {
			mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
			GlStateManager.shadeModel(RealOpenGLEnums.GL_SMOOTH);
			GlStateManager.callList(list);
			GlStateManager.shadeModel(RealOpenGLEnums.GL_FLAT);
		}

		// the players
		if (steve == null) {
			steve = new ModelPlayer(0.0F, false);
			alex = new ModelPlayer(0.0F, true);
		}
		GlStateManager.disableCull();
		RenderHelper.enableStandardItemLighting();
		GlStateManager.enableRescaleNormal();
		for (Spot s : spots) {
			drawPlayer(s, time, lookX, lookY);
		}
		GlStateManager.disableRescaleNormal();
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableFog();

		// a soft shadow under each player
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.disableTexture2D();
		GlStateManager.depthMask(false);
		for (Spot s : spots) {
			shadow(s.x, s.z, s.you ? 0x66000000 : 0x55000000, 0.55F);
		}
		GlStateManager.depthMask(true);
		GlStateManager.enableTexture2D();

		GlStateManager.matrixMode(RealOpenGLEnums.GL_PROJECTION);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(RealOpenGLEnums.GL_MODELVIEW);
		GlStateManager.popMatrix();
		GlStateManager.disableDepth();
		GlStateManager.enableCull();
		GlStateManager.enableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

		// where each player's tag and outline are on the screen, for the 2D parts
		for (Spot s : spots) {
			float[] head = project(s.x, 2.05F, s.z), foot = project(s.x, 0.0F, s.z);
			float[] l = project(s.x - 0.45F, 1.0F, s.z), r = project(s.x + 0.45F, 1.0F, s.z);
			s.visible = head != null && foot != null && l != null && r != null;
			if (s.visible) {
				s.tagX = head[0];
				s.tagY = head[1];
				s.footX = foot[0];
				s.footY = foot[1];
				s.top = head[1];
				s.bottom = foot[1];
				s.left = l[0];
				s.right = r[0];
			}
		}
	}

	private void shadow(float x, float z, int color, float r) {
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		float a = ((color >>> 24) & 255) / 255.0F;
		b.begin(6, DefaultVertexFormats.POSITION_COLOR);
		b.pos(x, 0.01F, z).color(0.0F, 0.0F, 0.0F, a).endVertex();
		for (int i = 0; i <= 20; i++) {
			double ang = -i * Math.PI * 2.0 / 20.0;
			b.pos(x + Math.cos(ang) * r, 0.01F, z + Math.sin(ang) * r * 0.8).color(0.0F, 0.0F, 0.0F, 0.0F).endVertex();
		}
		Tessellator.getInstance().draw();
	}

	private void drawPlayer(Spot s, float time, float lookX, float lookY) {
		Minecraft mc = Minecraft.getMinecraft();
		ModelPlayer model = s.slim ? alex : steve;
		GlStateManager.pushMatrix();
		GlStateManager.translate(s.x, 0.0F, s.z);
		// face the camera, turned a little toward the middle (like players in a lobby)
		float face = (float) Math.toDegrees(Math.atan2(this.camX - s.x, this.camZ - s.z)) * 0.6F;
		GlStateManager.translate(0.0F, s.lift, 0.0F);
		GlStateManager.rotate(180.0F - face + s.spin, 0.0F, 1.0F, 0.0F);
		GlStateManager.scale(-1.0F, -1.0F, 1.0F);
		GlStateManager.translate(0.0F, -1.501F, 0.0F);
		float age = time / 50.0F + s.name.hashCode() % 97;
		// you look at the mouse; the others look around a little
		float headYaw = s.you ? lookX * 35.0F : (float) Math.sin(age * 0.02) * 12.0F;
		float headPitch = s.you ? lookY * 20.0F : (float) Math.sin(age * 0.013) * 4.0F;
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		mc.getTextureManager().bindTexture(s.skin);
		try {
			model.isChild = false;
			model.isSneak = false;
			model.swingProgress = 0.0F;
			model.render(null, 0.0F, 0.0F, age, headYaw, headPitch, 0.0625F);
			if (s.cape != null) {
				mc.getTextureManager().bindTexture(s.cape);
				GlStateManager.pushMatrix();
				GlStateManager.translate(0.0F, 0.0F, 0.125F);
				GlStateManager.rotate(6.0F + (float) Math.sin(age * 0.05) * 2.0F, 1.0F, 0.0F, 0.0F);
				GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
				model.renderCape(0.0625F);
				GlStateManager.popMatrix();
			}
		} catch (Throwable t) {
			// an odd skin: they just aren't drawn
		}
		GlStateManager.popMatrix();
	}

	/**
	 * Where the players stand: you in the middle, your party at your sides
	 * (closer together when the party is big), in a gentle curve.
	 */
	public static void layout(List<Spot> spots, int extra, List<float[]> emptyOut) {
		int n = spots.size() + extra;
		float gap = n <= 3 ? 2.2F : n <= 5 ? 1.75F : 1.3F;
		for (int i = 0; i < spots.size() + extra; i++) {
			int side = i == 0 ? 0 : (i % 2 == 1 ? 1 : -1);
			int step = (i + 1) / 2;
			float x = side * step * gap;
			float z = -step * step * 0.08F;
			if (i < spots.size()) {
				spots.get(i).x = x;
				spots.get(i).z = z;
			} else if (emptyOut != null) {
				emptyOut.add(new float[] { x, z });
			}
		}
	}

	/** Builds the list of players (also handy for tests): you first. */
	public static List<Spot> spots(List<Spot> others, Spot you) {
		List<Spot> out = new ArrayList<>();
		out.add(you);
		out.addAll(others);
		return out;
	}
}
