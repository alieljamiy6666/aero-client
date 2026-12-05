package net.lax1dude.eaglercraft.opengl;

import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import com.carrotsearch.hppc.LongObjectHashMap;
import com.carrotsearch.hppc.cursors.LongObjectCursor;

import net.lax1dude.eaglercraft.internal.IBufferGL;
import net.lax1dude.eaglercraft.internal.PlatformOpenGL;

/**
 * Aero Client: Chunk Batching, the graphics-chip half.
 *
 * Minecraft keeps each 16x16x16 piece of the world in its own buffer and
 * draws them one by one, so a normal view is hundreds of separate drawings,
 * and in a browser each drawing has a real cost. Like Sodium does on desktop,
 * this copies the pieces of one region (4x4x4 pieces) into one bigger buffer
 * on the graphics chip, so the visible pieces of a region are drawn in a few
 * calls instead of one call each. The copy happens on the graphics chip
 * (copyBufferSubData), so no data goes back through the game.
 *
 * Every piece's buffer stays as it is, so whenever a batch is out of date
 * (a piece changed), the pieces are simply drawn the old way until the batch
 * has been rebuilt. Nothing is ever drawn from an out-of-date batch.
 *
 * Needs WebGL 2 (or OpenGL ES 3 on desktop); {@link #supported()} says so.
 */
public final class AeroChunkBatcher {

	private static final int GL_COPY_READ_BUFFER = 0x8F36;
	private static final int GL_COPY_WRITE_BUFFER = 0x8F37;
	private static final int LAYERS = 3; // solid, cutout mipped, cutout (see-through water is sorted, so not batched)

	/** One region's pieces of one layer, copied into one buffer. */
	public static final class Batch {
		final long key;
		final int layer;
		final DisplayList merged = new DisplayList();
		int lastUsedFrame;
		int lastBuiltFrame = -1000;
		int members;

		Batch(long key, int layer) {
			this.key = key;
			this.layer = layer;
		}

		public int getMembers() {
			return this.members;
		}
	}

	@SuppressWarnings("unchecked")
	private static final LongObjectHashMap<Batch>[] batches = new LongObjectHashMap[LAYERS];
	static {
		for (int i = 0; i < LAYERS; i++) {
			batches[i] = new LongObjectHashMap<>();
		}
	}

	private static int frame = 0;
	private static int supported = -1;
	private static long gpuBytes = 0L;
	private static int batchCount = 0;
	private static int drawsThisFrame = 0, drawsLastFrame = 0;

	private AeroChunkBatcher() {
	}

	/** True if this browser can copy buffers on the graphics chip (WebGL 2). */
	public static boolean supported() {
		if (supported < 0) {
			try {
				supported = PlatformOpenGL._wglAeroCanCopyBuffers() && EaglercraftGPU.checkOpenGLESVersion() >= 300
						&& !EaglercraftGPU.emulatedVAOs ? 1 : 0;
			} catch (Throwable t) {
				supported = 0;
			}
		}
		return supported == 1;
	}

	/** Called once a frame. Frees batches that haven't been drawn for a while. */
	public static void nextFrame() {
		++frame;
		drawsLastFrame = drawsThisFrame;
		drawsThisFrame = 0;
		if ((frame & 127) == 0) {
			for (int layer = 0; layer < LAYERS; layer++) {
				LongObjectHashMap<Batch> map = batches[layer];
				long[] stale = null;
				int n = 0;
				for (LongObjectCursor<Batch> c : map) {
					if (frame - c.value.lastUsedFrame > 600) {
						if (stale == null) {
							stale = new long[map.size()];
						}
						stale[n++] = c.key;
					}
				}
				for (int i = 0; i < n; i++) {
					free(map.remove(stale[i]));
				}
			}
		}
	}

	public static int frame() {
		return frame;
	}

	/** The batch for a region and layer, or null if there's none yet. */
	public static Batch get(long key, int layer) {
		Batch b = batches[layer].get(key);
		if (b != null) {
			b.lastUsedFrame = frame;
		}
		return b;
	}

	/** True if this display list is in the batch, exactly as it is now. */
	public static boolean isCurrent(Batch b, int displayList) {
		DisplayList dp = EaglercraftGPU.mapDisplayListsGL.get(displayList);
		return dp != null && dp.aeroBatch == b && dp.aeroVersion == dp.version && dp.attribs != -1;
	}

	/** Where this display list starts in its batch, in vertices. */
	public static int firstVertex(int displayList) {
		return EaglercraftGPU.mapDisplayListsGL.get(displayList).aeroFirst;
	}

	/** How many vertices this display list has. */
	public static int vertexCount(int displayList) {
		return EaglercraftGPU.mapDisplayListsGL.get(displayList).count;
	}

	/**
	 * Copies the given display lists (one region, one layer) into the region's
	 * batch, replacing what was there. Lists that are empty or drawn in a
	 * different way are left out. Returns false if nothing could be batched.
	 */
	public static boolean rebuild(long key, int layer, int[] displayLists, int n) {
		LongObjectHashMap<Batch> map = batches[layer];
		Batch b = map.get(key);
		if (b != null && frame - b.lastBuiltFrame < 4) {
			return false; // rebuilt very recently: wait for the region to settle
		}
		int attribs = -1, totalBytes = 0, totalVerts = 0, members = 0;
		for (int i = 0; i < n; i++) {
			DisplayList dp = EaglercraftGPU.mapDisplayListsGL.get(displayLists[i]);
			if (dp == null || dp.attribs == -1 || dp.mode != GL_QUADS || dp.count <= 0 || dp.vertexBuffer == null
					|| dp.bytes <= 0) {
				continue;
			}
			if (attribs == -1) {
				attribs = dp.attribs;
			} else if (dp.attribs != attribs) {
				continue;
			}
			totalBytes += dp.bytes;
			totalVerts += dp.count;
			++members;
		}
		if (members == 0 || totalBytes <= 0) {
			if (b != null) {
				free(map.remove(key));
			}
			return false;
		}
		if (b == null) {
			b = new Batch(key, layer);
			map.put(key, b);
			++batchCount;
		}
		b.lastBuiltFrame = frame;
		b.lastUsedFrame = frame;
		b.members = members;

		DisplayList m = b.merged;
		if (m.vertexArray == null) {
			m.vertexArray = EaglercraftGPU.createGLVertexArray();
			m.bindQuad16 = false;
			m.bindQuad32 = false;
		}
		if (m.vertexBuffer == null) {
			m.vertexBuffer = EaglercraftGPU.createGLArrayBuffer();
		}
		// make room, then copy each piece in on the graphics chip
		IBufferGL target = m.vertexBuffer;
		EaglercraftGPU.bindVAOGLArrayBufferNow(target);
		gpuBytes += totalBytes - m.bytes;
		PlatformOpenGL._wglBufferData(GL_ARRAY_BUFFER, totalBytes, GL_STATIC_DRAW);
		m.bytes = totalBytes;
		PlatformOpenGL._wglBindBuffer(GL_COPY_WRITE_BUFFER, target);
		int offsetBytes = 0, offsetVerts = 0;
		for (int i = 0; i < n; i++) {
			DisplayList dp = EaglercraftGPU.mapDisplayListsGL.get(displayLists[i]);
			if (dp == null || dp.attribs != attribs || dp.mode != GL_QUADS || dp.count <= 0
					|| dp.vertexBuffer == null || dp.bytes <= 0) {
				continue;
			}
			PlatformOpenGL._wglBindBuffer(GL_COPY_READ_BUFFER, dp.vertexBuffer);
			PlatformOpenGL._wglCopyBufferSubData(GL_COPY_READ_BUFFER, GL_COPY_WRITE_BUFFER, 0, offsetBytes, dp.bytes);
			dp.aeroBatch = b;
			dp.aeroVersion = dp.version;
			dp.aeroFirst = offsetVerts;
			offsetBytes += dp.bytes;
			offsetVerts += dp.count;
		}
		PlatformOpenGL._wglBindBuffer(GL_COPY_READ_BUFFER, null);
		PlatformOpenGL._wglBindBuffer(GL_COPY_WRITE_BUFFER, null);

		m.attribs = attribs;
		m.mode = GL_QUADS;
		m.count = totalVerts;
		FixedFunctionPipeline.setupDisplayList(m);
		return true;
	}

	private static FixedFunctionPipeline current;

	/** Gets ready to draw parts of a batch (after the region's position is set). */
	public static void begin(Batch b) {
		DisplayList m = b.merged;
		current = FixedFunctionPipeline.setupRenderDisplayList(m.attribs).update();
		EaglercraftGPU.bindGLVertexArray(m.vertexArray);
		if (!m.bindQuad32) {
			m.bindQuad16 = false;
			m.bindQuad32 = true;
			EaglercraftGPU.attachQuad32EmulationBuffer(m.count, true);
		} else {
			EaglercraftGPU.attachQuad32EmulationBuffer(m.count, false);
		}
	}

	/** Draws vertices [first, first + count) of the batch given to {@link #begin}. */
	public static void draw(int firstVertex, int vertexCount) {
		// quads are drawn as two triangles: 6 indices for every 4 vertices, 4 bytes each
		current.drawElements(GL_TRIANGLES, vertexCount + (vertexCount >> 1), GL_UNSIGNED_INT,
				(firstVertex >> 2) * 24);
		++drawsThisFrame;
	}

	private static void free(Batch b) {
		if (b == null) {
			return;
		}
		DisplayList m = b.merged;
		if (m.vertexArray != null) {
			EaglercraftGPU.destroyGLVertexArray(m.vertexArray);
			m.vertexArray = null;
		}
		if (m.vertexBuffer != null) {
			EaglercraftGPU.destroyGLArrayBuffer(m.vertexBuffer);
			m.vertexBuffer = null;
		}
		gpuBytes -= m.bytes;
		m.bytes = 0;
		--batchCount;
	}

	/** Frees every batch (the world was unloaded or the renderers were rebuilt). */
	public static void clear() {
		for (int layer = 0; layer < LAYERS; layer++) {
			for (LongObjectCursor<Batch> c : batches[layer]) {
				free(c.value);
			}
			batches[layer].clear();
		}
		batchCount = 0;
		gpuBytes = 0L;
	}

	/** For the debug line: "batches, MB, batched draws last frame". */
	public static String stats() {
		return batchCount + " batches, " + (gpuBytes >> 20) + " MB, " + drawsLastFrame + " draws";
	}
}
