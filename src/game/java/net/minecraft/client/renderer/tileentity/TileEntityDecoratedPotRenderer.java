package net.minecraft.client.renderer.tileentity;

import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.block.BlockDecoratedPot;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntityDecoratedPot;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): draws a Decorated Pot the way 1.20's
 * DecoratedPotRenderer does: a 14x16x14 body whose four sides show brick or a
 * sherd's pattern, a narrow throat and a lip on top. Uses Mojang's
 * textures/entity/decorated_pot/ images (base 32x32, sides 16x16).
 */
public class TileEntityDecoratedPotRenderer extends TileEntitySpecialRenderer<TileEntityDecoratedPot> {
	private static final ResourceLocation BASE = new ResourceLocation(
			"textures/entity/decorated_pot/decorated_pot_base.png");
	private static final ResourceLocation PLAIN_SIDE = new ResourceLocation(
			"textures/entity/decorated_pot/decorated_pot_side.png");
	private static final Map<Item, ResourceLocation> PATTERNS = new HashMap<Item, ResourceLocation>();

	/** The picture for one side: a sherd's pattern, or the plain brick side. */
	public static ResourceLocation sideTexture(Item item) {
		ResourceLocation tex = PATTERNS.get(item);

		if (tex == null) {
			String name = AeroItems.sherdName(item);
			tex = name == null || "brick".equals(name) ? PLAIN_SIDE
					: new ResourceLocation("textures/entity/decorated_pot/" + name + "_pottery_pattern.png");
			PATTERNS.put(item, tex);
		}

		return tex;
	}

	public void func_192841_a(TileEntityDecoratedPot te, double x, double y, double z, float partialTicks,
			int destroyStage, float alpha) {
		EnumFacing facing = EnumFacing.NORTH;

		if (te.hasWorldObj()) {
			IBlockState state = te.getWorld().getBlockState(te.getPos());

			if (state.getBlock() instanceof BlockDecoratedPot) {
				facing = (EnumFacing) state.getValue(BlockDecoratedPot.FACING);
			}
		}

		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x + 0.5F, (float) y, (float) z + 0.5F);
		// same turn as 1.20: the front (drawn on the +Z side) ends up facing the placer
		GlStateManager.rotate(180.0F - facing.getHorizontalAngle(), 0.0F, 1.0F, 0.0F);
		GlStateManager.translate(-0.5F, 0.0F, -0.5F);
		GlStateManager.scale(0.0625F, 0.0625F, 0.0625F);
		GlStateManager.enableRescaleNormal();
		GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);

		// body top + bottom, throat and lip (32x32 base texture)
		bind(BASE);
		begin();
		up(1, 16, 1, 15, 15, 14, 13, 28, 27, 32);
		down(1, 0, 1, 15, 15, 0, 13, 14, 27, 32);
		// throat: 6x1x6 grown by 0.2 (1.20 uses an inflated box), between body and lip
		float t0 = 4.8F, t1 = 11.2F;
		sides(t0, 15.8F, t0, t1, 17.2F, t1, new float[][] { { 6, 11, 12, 12 }, { 18, 11, 24, 12 },
				{ 12, 11, 18, 12 }, { 0, 11, 6, 12 } }, 32);
		// lip: 8x3x8 shrunk by 0.1
		float l0 = 4.1F, l1 = 11.9F;
		sides(l0, 17.1F, l0, l1, 19.9F, l1, new float[][] { { 8, 8, 16, 11 }, { 24, 8, 32, 11 }, { 16, 8, 24, 11 },
				{ 0, 8, 8, 11 } }, 32);
		up(l0, 19.9F, l0, l1, l1, 8, 0, 16, 8, 32);
		down(l0, 17.1F, l0, l1, l1, 16, 0, 24, 8, 32);
		Tessellator.getInstance().draw();

		// the four 14x16 sides (16x16 pattern textures, u 1..15)
		side(TileEntityDecoratedPot.BACK, te, EnumFacing.NORTH);
		side(TileEntityDecoratedPot.LEFT, te, EnumFacing.WEST);
		side(TileEntityDecoratedPot.RIGHT, te, EnumFacing.EAST);
		side(TileEntityDecoratedPot.FRONT, te, EnumFacing.SOUTH);

		GlStateManager.disableRescaleNormal();
		GlStateManager.popMatrix();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private static void bind(ResourceLocation tex) {
		Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
	}

	private static void begin() {
		Tessellator.getInstance().getBuffer().begin(7, DefaultVertexFormats.OLDMODEL_POSITION_TEX_NORMAL);
	}

	private static void side(int which, TileEntityDecoratedPot te, EnumFacing out) {
		bind(sideTexture(te.getSide(which)));
		begin();
		float[] uv = { 1, 0, 15, 16 };

		switch (out) {
		case NORTH:
			faceNorth(1, 0, 15, 16, 1, uv, 16);
			break;
		case SOUTH:
			faceSouth(1, 0, 15, 16, 15, uv, 16);
			break;
		case WEST:
			faceWest(1, 0, 1, 16, 15, uv, 16);
			break;
		default:
			faceEast(15, 0, 1, 16, 15, uv, 16);
			break;
		}

		Tessellator.getInstance().draw();
	}

	/** The four sides of a box; uv rows are north, south, east, west (in texture pixels). */
	private static void sides(float x0, float y0, float z0, float x1, float y1, float z1, float[][] uv, float size) {
		faceNorth(x0, y0, x1, y1, z0, uv[0], size);
		faceSouth(x0, y0, x1, y1, z1, uv[1], size);
		faceEast(x1, y0, z0, y1, z1, uv[2], size);
		faceWest(x0, y0, z0, y1, z1, uv[3], size);
	}

	// Each face is drawn counter-clockwise as seen from outside, with the picture
	// upright and not mirrored: corners bottom-left, bottom-right, top-right, top-left.

	private static void faceSouth(float x0, float y0, float x1, float y1, float z, float[] uv, float s) {
		quad(x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z, uv, s, 0, 0, 1);
	}

	private static void faceNorth(float x0, float y0, float x1, float y1, float z, float[] uv, float s) {
		quad(x1, y0, z, x0, y0, z, x0, y1, z, x1, y1, z, uv, s, 0, 0, -1);
	}

	private static void faceEast(float x, float y0, float z0, float y1, float z1, float[] uv, float s) {
		quad(x, y0, z1, x, y0, z0, x, y1, z0, x, y1, z1, uv, s, 1, 0, 0);
	}

	private static void faceWest(float x, float y0, float z0, float y1, float z1, float[] uv, float s) {
		quad(x, y0, z0, x, y0, z1, x, y1, z1, x, y1, z0, uv, s, -1, 0, 0);
	}

	/** Top face at height y; the top of the picture points north. */
	private static void up(float x0, float y, float z0, float x1, float z1, float u0, float v0, float u1, float v1,
			float s) {
		quad(x0, y, z1, x1, y, z1, x1, y, z0, x0, y, z0, new float[] { u0, v0, u1, v1 }, s, 0, 1, 0);
	}

	/** Bottom face at height y. */
	private static void down(float x0, float y, float z0, float x1, float z1, float u0, float v0, float u1, float v1,
			float s) {
		quad(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, new float[] { u0, v0, u1, v1 }, s, 0, -1, 0);
	}

	private static void quad(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
			float dx, float dy, float dz, float[] uv, float s, float nx, float ny, float nz) {
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		float u0 = uv[0] / s, v0 = uv[1] / s, u1 = uv[2] / s, v1 = uv[3] / s;
		b.pos(ax, ay, az).tex(u0, v1).normal(nx, ny, nz).endVertex();
		b.pos(bx, by, bz).tex(u1, v1).normal(nx, ny, nz).endVertex();
		b.pos(cx, cy, cz).tex(u1, v0).normal(nx, ny, nz).endVertex();
		b.pos(dx, dy, dz).tex(u0, v0).normal(nx, ny, nz).endVertex();
	}
}
