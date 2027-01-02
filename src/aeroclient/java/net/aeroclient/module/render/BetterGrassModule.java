package net.aeroclient.module.render;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.minecraft.block.Block;
import net.minecraft.block.BlockGrass;
import net.minecraft.block.BlockMycelium;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BakedQuadRetextured;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Grass and mycelium sides use the top texture, so hills look smooth and green
 * instead of striped with dirt (like OptiFine's Better Grass).
 * <ul>
 * <li><b>Fancy</b> only turns a side green where grass carries on down the
 * slope, so cliffs and dug edges still show dirt.</li>
 * <li><b>Fast</b> turns every side green.</li>
 * </ul>
 * It works by swapping the side faces of the block's model while the chunk is
 * built, so it costs nothing per frame (the grass is actually a little cheaper,
 * since the overlay layer on the sides is no longer drawn).
 */
public class BetterGrassModule extends Module {

	private static BetterGrassModule instance;

	/** True while the cracks on a block you're mining are drawn: those are left alone. */
	public static boolean crackPass;

	private final ModeSetting mode = add(new ModeSetting("Mode",
			"Fancy: only where the grass carries on down the slope. Fast: every side.", "Fancy", "Fancy", "Fast"));

	/** Per original model: its top texture, the converted side faces and the 16 side combinations. */
	private final IdentityHashMap<IBakedModel, Info> infos = new IdentityHashMap<>();
	private final BlockPos below = new BlockPos();
	private int rebuildIn = -1;

	public BetterGrassModule() {
		super("Better Grass", "Grass blocks are green on the sides too, like OptiFine.", Category.RENDER, 0);
		instance = this;
		this.mode.onChange(m -> this.rebuildIn = 2);
		listen(TickEvent.class, e -> {
			if (this.rebuildIn >= 0 && --this.rebuildIn < 0) {
				rebuildWorld();
			}
		});
	}

	@Override
	protected void onEnable() {
		this.rebuildIn = -1;
		this.infos.clear();
		rebuildWorld();
	}

	@Override
	protected void onDisable() {
		this.infos.clear();
		rebuildWorld();
	}

	private void rebuildWorld() {
		if (this.mc.world != null && this.mc.renderGlobal != null) {
			this.mc.renderGlobal.loadRenderers();
		}
	}

	/**
	 * Called while a chunk is built: returns the model to draw for this block,
	 * which is the normal one unless it's a grass or mycelium block that should get
	 * green sides.
	 */
	public static IBakedModel wrap(IBlockAccess world, IBakedModel model, IBlockState state, BlockPos pos) {
		BetterGrassModule m = instance;
		if (m == null || !m.isEnabled() || crackPass) {
			// (the cracks while you mine are drawn with their own texture already in the faces: turning those faces
			// green again read the crack texture as the grass's, which pointed into the wrong part of the
			// texture sheet and showed doors and other random textures)
			return model;
		}
		Block block = state.getBlock();
		if (block == Blocks.GRASS) {
			if (state.getValue(BlockGrass.SNOWY).booleanValue()) {
				return model;
			}
		} else if (block == Blocks.MYCELIUM) {
			if (state.getValue(BlockMycelium.SNOWY).booleanValue()) {
				return model;
			}
		} else {
			return model;
		}
		int sides = 15;
		if ("Fancy".equals(m.mode.get())) {
			sides = 0;
			for (int i = 0; i < 4; i++) {
				EnumFacing f = EnumFacing.getHorizontal(i);
				m.below.setPos(pos.getX() + f.getFrontOffsetX(), pos.getY() - 1, pos.getZ() + f.getFrontOffsetZ());
				if (world.getBlockState(m.below).getBlock() == block) {
					sides |= 1 << i;
				}
			}
			if (sides == 0) {
				return model;
			}
		}
		if (m.infos.size() > 64) {
			m.infos.clear(); // the resource packs changed, the old models are gone
		}
		Info info = m.infos.get(model);
		if (info == null) {
			info = new Info(model, state);
			m.infos.put(model, info);
		}
		return info.variant(sides);
	}

	private static final class Info {

		final IBakedModel base;
		final TextureAtlasSprite top;
		final int topTint;
		final IdentityHashMap<List<BakedQuad>, List<BakedQuad>> converted = new IdentityHashMap<>();
		final Green[] variants = new Green[16];

		Info(IBakedModel base, IBlockState state) {
			this.base = base;
			List<BakedQuad> up = base.getQuads(state, EnumFacing.UP, 0L);
			if (up.isEmpty()) {
				this.top = null;
				this.topTint = -1;
			} else {
				this.top = up.get(0).getSprite();
				this.topTint = up.get(0).getTintIndex();
			}
		}

		IBakedModel variant(int sides) {
			if (this.top == null) {
				return this.base;
			}
			Green g = this.variants[sides];
			if (g == null) {
				g = new Green(this, sides);
				this.variants[sides] = g;
			}
			return g;
		}

		/** A side's faces with the top texture: the base layer re-textured, the overlay dropped. */
		List<BakedQuad> convert(List<BakedQuad> quads) {
			List<BakedQuad> out = this.converted.get(quads);
			if (out == null) {
				BakedQuad first = quads.get(0);
				BakedQuad moved = new BakedQuadRetextured(first, this.top);
				out = new ArrayList<>(1);
				out.add(new BakedQuad(moved.getVertexData(), this.topTint, first.getFace(), this.top));
				this.converted.put(quads, out);
			}
			return out;
		}
	}

	/** The grass model with some sides (bit = horizontal index) green. */
	private static final class Green implements IBakedModel {

		private final Info info;
		private final int sides;

		Green(Info info, int sides) {
			this.info = info;
			this.sides = sides;
		}

		@Override
		public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long rand) {
			List<BakedQuad> quads = this.info.base.getQuads(state, side, rand);
			if (side == null || side.getAxis() == EnumFacing.Axis.Y || quads.isEmpty()
					|| (this.sides & (1 << side.getHorizontalIndex())) == 0) {
				return quads;
			}
			return this.info.convert(quads);
		}

		@Override
		public boolean isAmbientOcclusion() {
			return this.info.base.isAmbientOcclusion();
		}

		@Override
		public boolean isGui3d() {
			return this.info.base.isGui3d();
		}

		@Override
		public boolean isBuiltInRenderer() {
			return this.info.base.isBuiltInRenderer();
		}

		@Override
		public TextureAtlasSprite getParticleTexture() {
			return this.info.base.getParticleTexture();
		}

		@Override
		public ItemCameraTransforms getItemCameraTransforms() {
			return this.info.base.getItemCameraTransforms();
		}

		@Override
		public ItemOverrideList getOverrides() {
			return this.info.base.getOverrides();
		}
	}
}
