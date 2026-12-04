package net.aeroclient.module.performance;

import java.util.Set;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * When you join a world, teleport or fly fast, the chunks around you have to
 * be built (turned into shapes the graphics card can draw). To keep frames
 * smooth, chunk building only gets a few milliseconds per frame (Smart Chunk
 * Updates), so a big batch of chunks loads at about one chunk per frame.
 * Faster Chunk Loading gives chunk building extra time per frame, but only
 * while lots of chunks are waiting, and builds the ones closest to you and in
 * front of you first. The world appears sooner, starting where you're looking;
 * the frame rate dips a little only while it's loading.
 */
public class FasterChunkLoadingModule extends Module {

	private static FasterChunkLoadingModule instance;

	/** Below this many waiting chunks, nothing extra happens (normal play, a block placed here and there). */
	private static final int LOADING = 8;

	private final ModeSetting speed = add(new ModeSetting("Loading Speed",
			"How much extra time chunk building gets per frame while loading. Faster loads sooner but dips the frame rate more while it loads.",
			"Fast", "Fast", "Faster", "Fastest"));
	private final BooleanSetting frontFirst = add(new BooleanSetting("In Front First",
			"Build the chunks you're looking at before the ones behind you.", true));

	private RenderChunk[] picked = new RenderChunk[8];
	private double[] scores = new double[8];

	public FasterChunkLoadingModule() {
		super("Faster Chunk Loading", "The world appears sooner, nearest and in front of you first.",
				Category.PERFORMANCE, 0);
		instance = this;
		enabledByDefault();
	}

	public static boolean active() {
		return instance != null && instance.isEnabled();
	}

	/** Extra milliseconds per frame for chunk building while loading. */
	private double extraMs() {
		return this.speed.is("Fastest") ? 16.0D : (this.speed.is("Faster") ? 10.0D : 5.0D);
	}

	/**
	 * When chunk building has to stop this frame. normalDeadline is the Smart
	 * Chunk Updates deadline; while at least 8 chunks are waiting it gets the
	 * extra time.
	 */
	public static long deadline(long now, long normalDeadline, int waiting) {
		if (!active() || waiting < LOADING) {
			return normalDeadline;
		}
		return normalDeadline + (long) (instance.extraMs() * 1000000.0D);
	}

	/** Most chunks built in one frame: the normal limit, raised while loading. */
	public static int maxPerFrame(int normalMax, int waiting) {
		if (!active() || waiting < LOADING) {
			return normalMax;
		}
		return Math.max(normalMax, instance.speed.is("Fastest") ? 8 : (instance.speed.is("Faster") ? 6 : 4));
	}

	/** How many more chunks to hand to the builder this frame, given how many are already waiting there. */
	public static int room(int queued, int waiting) {
		int max = SmartChunkUpdatesModule.active() ? maxPerFrame(SmartChunkUpdatesModule.maxPerFrame(), waiting) : 2;
		return Math.max(0, Math.min(8, max + 1 - queued));
	}

	/**
	 * The best (up to) n chunks to build next, best first; the rest of the array
	 * is null. Chunks that must be rebuilt right away (a block you just placed)
	 * come first, then the nearest, with chunks behind you counted as 4 times
	 * farther when "In Front First" is on.
	 */
	public static RenderChunk[] pickBest(Set<RenderChunk> chunks, int n, Entity viewer, float partialTicks) {
		FasterChunkLoadingModule m = instance;
		if (m.picked.length < n) {
			m.picked = new RenderChunk[n];
			m.scores = new double[n];
		}
		RenderChunk[] best = m.picked;
		double[] scores = m.scores;
		for (int i = 0; i < best.length; i++) {
			best[i] = null;
		}
		if (n <= 0) {
			return best;
		}
		Vec3d eye = viewer.getPositionEyes(partialTicks);
		Vec3d look = viewer.getLook(partialTicks);
		boolean front = m.frontFirst.isOn();
		int count = 0;
		for (RenderChunk chunk : chunks) {
			double score;
			if (chunk.isNeedsUpdateCustom()) {
				score = -1.0D;
			} else {
				BlockPos p = chunk.getPosition();
				double dx = p.getX() + 8 - eye.xCoord, dy = p.getY() + 8 - eye.yCoord, dz = p.getZ() + 8 - eye.zCoord;
				score = dx * dx + dy * dy + dz * dz;
				if (front && score > 24 * 24 && dx * look.xCoord + dy * look.yCoord + dz * look.zCoord < 0.0D) {
					score *= 4.0D; // behind you (the ones right around you count as in front)
				}
			}
			if (count < n) {
				insert(best, scores, count++, chunk, score);
			} else if (score < scores[n - 1]) {
				insert(best, scores, n - 1, chunk, score);
			}
		}
		return best;
	}

	/** Puts the chunk into the sorted list, replacing slot "last" and shifting worse ones down. */
	private static void insert(RenderChunk[] best, double[] scores, int last, RenderChunk chunk, double score) {
		int i = last;
		while (i > 0 && scores[i - 1] > score) {
			best[i] = best[i - 1];
			scores[i] = scores[i - 1];
			i--;
		}
		best[i] = chunk;
		scores[i] = score;
	}
}
