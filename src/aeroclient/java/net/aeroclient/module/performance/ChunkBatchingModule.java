package net.aeroclient.module.performance;

import java.util.ArrayList;
import java.util.List;

import com.carrotsearch.hppc.LongIntHashMap;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.lax1dude.eaglercraft.opengl.AeroChunkBatcher;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.ListedRenderChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;

/**
 * Chunk Batching: draws the world in big batches instead of one 16x16x16
 * piece at a time, the main idea behind Sodium (written from scratch here for
 * browsers; Sodium itself can't run in one).
 *
 * The world is split into regions of 4x4x4 pieces (64 blocks each way). Each
 * region's pieces are copied into one buffer on the graphics chip, and the
 * pieces you can see are drawn from it in as few calls as possible, usually
 * one or two per region instead of one per piece. Fewer, bigger drawings are
 * much cheaper for the browser. See-through water and ice still draw piece by
 * piece, because they have to be sorted back to front.
 *
 * While a region is changing (blocks placed or broken, the world loading in)
 * its pieces are drawn one by one as before, so nothing ever looks wrong.
 * Needs WebGL 2, which nearly every browser has; otherwise it does nothing.
 */
public class ChunkBatchingModule extends Module {

	private static final int REBUILDS_PER_LAYER = 2; // regions copied per layer per frame, at most
	private static ChunkBatchingModule instance;

	// reused every frame so drawing makes no garbage
	private static final LongIntHashMap groupIndex = new LongIntHashMap();
	private static final List<List<RenderChunk>> groups = new ArrayList<>();
	private static long[] groupKeys = new long[64];
	private static int groupCount = 0;
	private static int[] rangeFirst = new int[64], rangeCount = new int[64];
	private static int[] lists = new int[64];
	private static final long[] rebuildQueue = new long[16];
	private static final BlockPos lookup = new BlockPos(0, 0, 0); // BlockPos can change in this build
	private static int lastFrameCounted = -1;

	public ChunkBatchingModule() {
		super("Chunk Batching", "Draws the world in big batches instead of piece by piece, like Sodium.",
				Category.PERFORMANCE, 0);
		instance = this;
		enabledByDefault();
	}

	/** True while it's on and this browser supports it. */
	public static boolean active() {
		return instance != null && instance.isEnabled() && AeroChunkBatcher.supported();
	}

	@Override
	protected void onDisable() {
		AeroChunkBatcher.clear(); // give the memory back
	}

	/** Region key from a block position (each part shifted down to region units, 21 bits each). */
	private static long regionKey(BlockPos pos) {
		long x = (pos.getX() >> 6) & 0x1FFFFF, y = (pos.getY() >> 6) & 0x1FFFFF, z = (pos.getZ() >> 6) & 0x1FFFFF;
		return (x << 42) | (y << 21) | z;
	}

	private static List<RenderChunk> newGroup() {
		int i = groupCount;
		if (i < groups.size()) {
			List<RenderChunk> g = groups.get(i);
			g.clear();
			return g;
		}
		List<RenderChunk> g = new ArrayList<>(16);
		groups.add(g);
		return g;
	}

	/**
	 * Draws one layer of the visible pieces. Returns false to let Minecraft
	 * draw them the usual way (module off, see-through layer, no WebGL 2).
	 */
	public static boolean renderLayer(List<RenderChunk> chunks, BlockRenderLayer layer, double viewX, double viewY,
			double viewZ) {
		if (layer == BlockRenderLayer.TRANSLUCENT || chunks.isEmpty() || !active()) {
			return false;
		}
		if (layer == BlockRenderLayer.SOLID || lastFrameCounted < 0) {
			AeroChunkBatcher.nextFrame(); // the solid layer is drawn first each frame
			lastFrameCounted = AeroChunkBatcher.frame();
		}
		int layerIndex = layer.ordinal();

		// 1. sort the visible pieces into their regions, keeping the near-to-far order of the regions
		groupIndex.clear();
		groupCount = 0;
		for (int i = 0, n = chunks.size(); i < n; i++) {
			RenderChunk c = chunks.get(i);
			long key = regionKey(c.getPosition());
			int g = groupIndex.getOrDefault(key, -1);
			if (g < 0) {
				g = groupCount;
				newGroup();
				if (g >= groupKeys.length) {
					groupKeys = java.util.Arrays.copyOf(groupKeys, g * 2);
				}
				groupKeys[g] = key;
				groupIndex.put(key, g);
				groupCount++;
			}
			groups.get(g).add(c);
		}

		// 2. draw each region: from its batch if the batch is up to date, else piece by piece
		int queued = 0;
		for (int g = 0; g < groupCount; g++) {
			List<RenderChunk> group = groups.get(g);
			BlockPos p = group.get(0).getPosition();
			int ox = RenderChunk.aeroRegionOrigin(p.getX()), oy = RenderChunk.aeroRegionOrigin(p.getY()),
					oz = RenderChunk.aeroRegionOrigin(p.getZ());
			GlStateManager.pushMatrix();
			GlStateManager.translate((float) (ox - viewX), (float) (oy - viewY), (float) (oz - viewZ));
			AeroChunkBatcher.Batch batch = AeroChunkBatcher.get(groupKeys[g], layerIndex);
			boolean current = batch != null;
			int n = group.size();
			if (current) {
				for (int i = 0; i < n; i++) {
					ListedRenderChunk c = (ListedRenderChunk) group.get(i);
					int list = c.getDisplayList(layer, c.getCompiledChunk());
					if (list >= 0 && !AeroChunkBatcher.isCurrent(batch, list)) {
						current = false;
						break;
					}
				}
			}
			if (current) {
				drawFromBatch(batch, group, layer);
			} else {
				for (int i = 0; i < n; i++) {
					ListedRenderChunk c = (ListedRenderChunk) group.get(i);
					int list = c.getDisplayList(layer, c.getCompiledChunk());
					if (list >= 0) {
						GlStateManager.callList(list);
					}
				}
				if (queued < rebuildQueue.length) {
					rebuildQueue[queued++] = groupKeys[g];
				}
			}
			GlStateManager.popMatrix();
		}

		// 3. copy a few out-of-date regions into fresh batches, nearest first (they're drawn from next frame)
		int rebuilt = 0;
		for (int i = 0; i < queued && rebuilt < REBUILDS_PER_LAYER; i++) {
			if (rebuildRegion(rebuildQueue[i], layer)) {
				rebuilt++;
			}
		}
		for (int g = 0; g < groupCount; g++) {
			groups.get(g).clear();
		}
		return true;
	}

	/** Draws the visible pieces of a region from its batch, joining pieces that sit next to each other. */
	private static void drawFromBatch(AeroChunkBatcher.Batch batch, List<RenderChunk> group, BlockRenderLayer layer) {
		int n = group.size();
		if (rangeFirst.length < n) {
			rangeFirst = new int[n * 2];
			rangeCount = new int[n * 2];
		}
		int r = 0;
		for (int i = 0; i < n; i++) {
			ListedRenderChunk c = (ListedRenderChunk) group.get(i);
			int list = c.getDisplayList(layer, c.getCompiledChunk());
			if (list >= 0) {
				rangeFirst[r] = AeroChunkBatcher.firstVertex(list);
				rangeCount[r] = AeroChunkBatcher.vertexCount(list);
				r++;
			}
		}
		if (r == 0) {
			return;
		}
		sortRanges(r);
		AeroChunkBatcher.begin(batch);
		int start = rangeFirst[0], end = start + rangeCount[0];
		for (int i = 1; i < r; i++) {
			if (rangeFirst[i] == end) {
				end += rangeCount[i]; // right after the last one: one drawing for both
			} else {
				AeroChunkBatcher.draw(start, end - start);
				start = rangeFirst[i];
				end = start + rangeCount[i];
			}
		}
		AeroChunkBatcher.draw(start, end - start);
	}

	/** Insertion sort by start (a region has at most 64 pieces). */
	private static void sortRanges(int n) {
		for (int i = 1; i < n; i++) {
			int f = rangeFirst[i], c = rangeCount[i];
			int j = i - 1;
			while (j >= 0 && rangeFirst[j] > f) {
				rangeFirst[j + 1] = rangeFirst[j];
				rangeCount[j + 1] = rangeCount[j];
				j--;
			}
			rangeFirst[j + 1] = f;
			rangeCount[j + 1] = c;
		}
	}

	/**
	 * Copies every built piece of a region (seen or not, so turning around
	 * doesn't need a new copy) into its batch. Pieces go in row by row, so
	 * pieces that are seen together tend to sit together.
	 */
	private static boolean rebuildRegion(long key, BlockRenderLayer layer) {
		Minecraft mc = Minecraft.getMinecraft();
		ViewFrustum frustum = mc.renderGlobal == null ? null : mc.renderGlobal.aeroViewFrustum();
		if (frustum == null) {
			return false;
		}
		int rx = (int) (key >>> 42) & 0x1FFFFF, ry = (int) (key >>> 21) & 0x1FFFFF, rz = (int) key & 0x1FFFFF;
		// back from 21 bits to signed region numbers, then to blocks
		int bx = ((rx << 11) >> 11) << 6, by = ((ry << 11) >> 11) << 6, bz = ((rz << 11) >> 11) << 6;
		int n = 0;
		for (int y = 0; y < 4; y++) {
			for (int z = 0; z < 4; z++) {
				for (int x = 0; x < 4; x++) {
					lookup.setPos(bx + (x << 4), by + (y << 4), bz + (z << 4));
					RenderChunk c = frustum.getRenderChunk(lookup);
					if (c == null || !c.getPosition().equals(lookup) || !(c instanceof ListedRenderChunk)) {
						continue; // that spot is outside the render distance (or holds a piece from elsewhere)
					}
					int list = ((ListedRenderChunk) c).getDisplayList(layer, c.getCompiledChunk());
					if (list >= 0) {
						lists[n++] = list;
					}
				}
			}
		}
		return n > 0 && AeroChunkBatcher.rebuild(key, layer.ordinal(), lists, n);
	}
}
