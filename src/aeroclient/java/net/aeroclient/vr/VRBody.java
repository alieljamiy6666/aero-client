package net.aeroclient.vr;

import net.minecraft.block.BlockLadder;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemExpBottle;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemLingeringPotion;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemSplashPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Things you do with your body in VR, like Vivecraft, VR Swing Sprint and VR throwing (our own code):
 * <ul>
 * <li>swing a tool (or your fist) into a block to mine it</li>
 * <li>swing both arms, like running, to walk and sprint</li>
 * <li>swim with breaststrokes, row a boat with your arms, pull yourself up ladders and vines (hold the grip)</li>
 * <li>a bow with two hands: the trigger near the bow grabs the string, pull back, let go to shoot</li>
 * <li>flick a fishing rod to cast it, yank it to reel in</li>
 * <li>throw snowballs, eggs, ender pearls and potions: hold the grip, throw, let go</li>
 * </ul>
 * Fair play: each of these only presses the keys a player could press (walk, sprint, jump, attack, use, drop), faces
 * where you act the way moving the mouse would, and reaches no farther than vanilla (measured from your eyes, never
 * through walls).
 */
public final class VRBody {

	// hands: where they are (offsets from your feet, in blocks) and how fast they move (blocks per second)
	private static final double[][] pos = new double[2][3], vel = new double[2][3];
	private static final boolean[] had = new boolean[2];
	private static float lastWorldYaw = Float.NaN;

	// mining by swinging
	private static final double[] lastTip = new double[3];
	private static boolean hasTip;
	private static RayTraceResult mineTarget;
	private static long mineUntil;
	/** Self-test: how many blocks a swing has started mining (and the fastest the tool's end moved, where it is). */
	public static int swingMines;
	public static double testTopSpeed, testRowBack;
	public static int testWantFrames;
	public static float testMaxEnergy;
	/** Self-test: no walking by arm swings (the pretend hands jump around, which real hands don't). */
	public static boolean testNoArmWalk;
	public static String testWhy = "";
	public static Vec3d testLastTip;

	// arm moves: walking/running, swimming, rowing, climbing
	private static float armEnergy;
	private static boolean armWalking, armSprinting;
	private static final int[] lastSign = new int[2];
	private static final long[] turns = new long[6];
	private static int turnAt;
	static boolean sprint, jump, sneak;
	private static double wantX, wantZ, wantAmount;
	private static final long[] rowUntil = new long[2];
	private static long swimUntil, climbUntil;
	private static double swimX, swimZ;
	private static boolean swimUp;
	private static boolean grabbingLadder;

	// the bow, fishing rod and throwing
	static boolean bowDrawing;
	private static int bowHand = -1;
	private static final double[] bowDir = new double[3];
	private static final double[] faceDir = new double[3];
	private static long faceUntil;
	private static int tapUse;
	private static boolean tapDrop;
	private static boolean throwReady;
	private static long lastFlick;
	/** Self-test: how many throws, casts and bow shots there were. */
	public static int throwsDone, casts, bowShots;

	private VRBody() {
	}

	static void reset() {
		had[0] = had[1] = false;
		hasTip = false;
		mineTarget = null;
		armEnergy = 0;
		armWalking = armSprinting = false;
		sprint = jump = sneak = false;
		wantAmount = 0;
		bowDrawing = false;
		bowHand = -1;
		tapUse = 0;
		tapDrop = false;
		throwReady = false;
		grabbingLadder = false;
		lastWorldYaw = Float.NaN;
	}

	/** Every frame while playing (no menu open): works out what your body is doing. */
	static void frame(Minecraft mc, float pt, int m, int o, boolean[] trigger, boolean[] squeeze, boolean[] triggerPressed) {
		EntityPlayerSP p = mc.player;
		float dt = Math.max(0.004F, VR.frameSeconds);
		boolean turned = !Float.isNaN(lastWorldYaw) && Math.abs(VR.worldYaw - lastWorldYaw) > 0.01F;
		lastWorldYaw = VR.worldYaw;
		double[] now = new double[3];
		for (int h = 0; h < 2; h++) {
			int c = VR.HAND0 + h * VR.HAND_STRIDE;
			if (VR.d[c] < 0.5F) {
				had[h] = false;
				vel[h][0] = vel[h][1] = vel[h][2] = 0;
				continue;
			}
			VR.offsetAt(c + VR.H_GRIP, now);
			if (had[h] && !turned) { // (a snap turn moves your hands around you: not a real movement)
				for (int i = 0; i < 3; i++) {
					double raw = (now[i] - pos[h][i]) / dt;
					vel[h][i] += (raw - vel[h][i]) * 0.5D;
				}
			} else {
				vel[h][0] = vel[h][1] = vel[h][2] = 0;
			}
			System.arraycopy(now, 0, pos[h], 0, 3);
			had[h] = true;
		}
		long t = System.currentTimeMillis();
		bow(mc, pt, m, o, trigger, triggerPressed, t);
		mine(mc, pt, m, trigger[m], t);
		armMoves(mc, p, m, o, squeeze, dt, t);
		flickAndThrow(mc, p, m, squeeze[m], t);
	}

	/** Leaving the game (a menu opened, VR ended): let go of everything. */
	static void stop() {
		mineTarget = null;
		sprint = jump = sneak = false;
		wantAmount = 0;
		armEnergy = 0;
		armWalking = armSprinting = false;
		bowDrawing = false;
		throwReady = false;
		grabbingLadder = false;
	}

	// ---------------- mining by swinging ----------------

	private static void mine(Minecraft mc, float pt, int m, boolean triggerHeld, long t) {
		EntityPlayerSP p = mc.player;
		int c = VR.HAND0 + m * VR.HAND_STRIDE;
		if (!VRModule.swingToMine() || VR.d[c] < 0.5F || triggerHeld || bowDrawing || mc.playerController == null
				|| p.isSpectator() || running() || p.isRiding() || t < swimUntil) {
			// (running, rowing and swimming with your arms don't mine what your hands pass)
			mineTarget = null;
			hasTip = false;
			return;
		}
		double[] feet = new double[3], grip = new double[3], fwd = new double[3], tip = new double[3];
		VR.feet(mc, pt, feet);
		VR.offsetAt(c + VR.H_GRIP, grip);
		VR.directionAt(c + VR.H_GRIP + 3, 0, 0, -1, fwd);
		boolean holding = !p.getHeldItemMainhand().func_190926_b();
		double len = (holding ? 0.42D : 0.08D) * VR.scale;
		for (int i = 0; i < 3; i++) {
			tip[i] = feet[i] + grip[i] + fwd[i] * len; // the end of the tool, or your knuckles
		}
		if (!hasTip) {
			System.arraycopy(tip, 0, lastTip, 0, 3);
			hasTip = true;
			return;
		}
		Vec3d from = new Vec3d(lastTip[0], lastTip[1], lastTip[2]), to = new Vec3d(tip[0], tip[1], tip[2]);
		double speed = from.distanceTo(to) / Math.max(0.004F, VR.frameSeconds);
		testTopSpeed = Math.max(testTopSpeed, speed);
		testLastTip = to;
		System.arraycopy(tip, 0, lastTip, 0, 3);
		Vec3d eye = p.getPositionEyes(pt);
		double reach = mc.playerController.getBlockReachDistance();
		if (mineTarget != null) {
			BlockPos bp = mineTarget.getBlockPos();
			IBlockState s = mc.world.getBlockState(bp);
			if (s.getMaterial() == Material.AIR || t > mineUntil) {
				mineTarget = null; // (it broke, or you stopped)
			} else if (new AxisAlignedBB(bp).expandXyz(0.25D).isVecInside(to)) {
				mineUntil = Math.max(mineUntil, t + 250L); // (the tool is still on it: keep going)
			}
		}
		if (speed < 1.4D * VR.scale) {
			return;
		}
		RayTraceResult r = mc.world.rayTraceBlocks(from, to, false, false, false);
		if (r == null || r.typeOfHit != RayTraceResult.Type.BLOCK) {
			return;
		}
		BlockPos bp = r.getBlockPos();
		if (r.hitVec.distanceTo(eye) > reach || !seen(mc, eye, bp)) {
			return; // (vanilla reach from your eyes, and nothing behind a wall)
		}
		if (VRHands.usesByHand(mc.world.getBlockState(bp).getBlock())) {
			return; // (doors, levers, chests and tables: your hand uses them; the trigger still breaks them)
		}
		if (mineTarget == null || !mineTarget.getBlockPos().equals(bp)) {
			mineTarget = new RayTraceResult(r.hitVec, r.sideHit, bp);
			swingMines++;
			VRInput.buzz(m, 0.5F, 30);
		}
		mineUntil = t + 400L;
	}

	/** True if nothing solid is between your eyes and that block. */
	private static boolean seen(Minecraft mc, Vec3d eye, BlockPos bp) {
		Vec3d center = new Vec3d(bp.getX() + 0.5D, bp.getY() + 0.5D, bp.getZ() + 0.5D);
		RayTraceResult r = mc.world.rayTraceBlocks(eye, center, false, true, false);
		return r == null || r.typeOfHit != RayTraceResult.Type.BLOCK || r.getBlockPos().equals(bp);
	}

	/** The block your swing is mining (the game mines it as if you held attack on it), or null. */
	public static RayTraceResult swingTarget() {
		return VR.on() ? mineTarget : null;
	}

	static boolean mining() {
		return mineTarget != null;
	}

	/** True while your arms swing to walk or run. */
	static boolean running() {
		return armWalking || armEnergy > 0.35F;
	}

	// ---------------- walking, running, swimming, rowing and climbing with your arms ----------------

	private static void armMoves(Minecraft mc, EntityPlayerSP p, int m, int o, boolean[] squeeze, float dt, long t) {
		sprint = jump = sneak = false;
		wantAmount = 0;
		if (!VRModule.armMoves() || !had[0] || !had[1]) {
			armEnergy = 0;
		armWalking = armSprinting = false;
			grabbingLadder = false;
			return;
		}
		double[] head = new double[3];
		VR.directionAt(VR.HEAD + 3, 0, 0, -1, head);
		double hl = Math.hypot(head[0], head[2]);
		double fx = hl > 1e-4D ? head[0] / hl : 0, fz = hl > 1e-4D ? head[2] / hl : 1;
		double s = VR.scale;

		// a boat: each hand rows its side (pulling back); both go straight
		if (p.getRidingEntity() instanceof EntityBoat) {
			for (int h = 0; h < 2; h++) {
				double back = -(vel[h][0] * fx + vel[h][2] * fz);
				testRowBack = Math.max(testRowBack, back);
				if (back > 0.7D * s) {
					rowUntil[h] = t + 350L;
				}
			}
			armEnergy = 0;
		armWalking = armSprinting = false;
			return;
		}

		// a ladder or vines: hold the grip and pull down to climb; just hold it to hang on
		boolean ladder = p.isOnLadder();
		grabbingLadder = ladder && (squeeze[0] || squeeze[1]);
		if (grabbingLadder) {
			for (int h = 0; h < 2; h++) {
				if (squeeze[h] && vel[h][1] < -0.35D * s) {
					climbUntil = t + 250L;
				}
			}
			if (t < climbUntil) {
				double[] into = ladderInto(mc, p, fx, fz);
				want(into[0], into[1], 1.0D);
			} else {
				sneak = true; // (hanging on: you don't slide down)
			}
			armEnergy = 0;
		armWalking = armSprinting = false;
			return;
		}

		// water (or lava): breaststrokes push you the other way; pushing down lifts you
		if (p.isInWater() || p.isInLava()) {
			double sx = -(vel[0][0] + vel[1][0]) * 0.5D, sy = -(vel[0][1] + vel[1][1]) * 0.5D,
					sz = -(vel[0][2] + vel[1][2]) * 0.5D;
			double push = Math.sqrt(sx * sx + sy * sy + sz * sz);
			// (only strokes that push you where you look, or up: bringing your hands back forward doesn't pull you back)
			boolean useful = sx * fx + sz * fz > 0.25D * push || sy > 0.5D * push;
			if (push > 0.6D * s && useful) {
				swimUntil = t + 450L;
				double hz = Math.hypot(sx, sz);
				if (hz > 0.3D * s) {
					swimX = sx / hz;
					swimZ = sz / hz;
				} else {
					swimX = swimZ = 0;
				}
				swimUp = sy > 0.35D * s;
			}
			if (t < swimUntil) {
				if (swimX != 0 || swimZ != 0) {
					want(swimX, swimZ, 1.0D);
				}
				jump = swimUp;
			}
			armEnergy = 0;
		armWalking = armSprinting = false;
			return;
		}

		// on land: swinging both arms up and down (one up while the other goes down), like running
		double a = vel[0][1], b = vel[1][1];
		// (a real swing goes up and down: count each hand turning around; one quick reach isn't running)
		for (int h = 0; h < 2; h++) {
			double v = vel[h][1];
			int sign = v > 0.3D * s ? 1 : v < -0.3D * s ? -1 : 0;
			if (sign != 0 && lastSign[h] != 0 && sign != lastSign[h]) {
				turns[turnAt++ % turns.length] = t;
			}
			if (sign != 0) {
				lastSign[h] = sign;
			}
		}
		int recent = 0;
		for (long when : turns) {
			if (t - when < 1200L) {
				recent++;
			}
		}
		double energy = 0;
		if (recent >= 2 && a * b < 0 && Math.min(Math.abs(a), Math.abs(b)) > 0.3D * s
				&& Math.max(Math.abs(a), Math.abs(b)) < 4.5D * s) {
			energy = (Math.abs(a) + Math.abs(b)) * 0.5D / s;
		}
		// (it takes a few swings to get going, so reaching for something with one hand doesn't walk you)
		float k = energy > armEnergy ? Math.min(1.0F, dt * 3.0F) : Math.min(1.0F, dt * 2.5F);
		armEnergy += (float) ((energy - armEnergy) * k);
		if (mining() || bowDrawing || p.isElytraFlying() || p.isRiding() || testNoArmWalk) {
			armEnergy = 0;
		armWalking = armSprinting = false;
		}
		testMaxEnergy = Math.max(testMaxEnergy, armEnergy);
		// (walking starts at a steady swing and keeps going through each swing's slow moment; faster swings sprint)
		armWalking = armEnergy > (armWalking ? 0.3F : 0.45F);
		armSprinting = armWalking && armEnergy > (armSprinting ? 0.75F : 1.0F) && p.getFoodStats().getFoodLevel() > 6;
		if (armWalking) {
			double amount = Math.min(1.0D, (armEnergy - 0.15D) / 0.5D);
			sprint = armSprinting;
			want(fx, fz, sprint ? 1.0D : amount);
		}
	}

	/** Toward the wall a ladder is on (or where you look, for vines). */
	private static double[] ladderInto(Minecraft mc, EntityPlayerSP p, double fx, double fz) {
		BlockPos bp = new BlockPos(p.posX, p.posY + 0.5D, p.posZ);
		IBlockState st = mc.world.getBlockState(bp);
		if (!(st.getBlock() instanceof BlockLadder)) {
			st = mc.world.getBlockState(bp.down());
		}
		if (st.getBlock() instanceof BlockLadder) {
			EnumFacing f = st.getValue(BlockLadder.FACING).getOpposite();
			return new double[] { f.getFrontOffsetX(), f.getFrontOffsetZ() };
		}
		return new double[] { fx, fz };
	}

	private static void want(double x, double z, double amount) {
		testWantFrames++;
		testWhy = "energy " + armEnergy + " ladder " + grabbingLadder;
		wantX = x;
		wantZ = z;
		wantAmount = amount;
	}

	/** Where your arms want to move you (world x and z, and how much 0..1), or null. */
	static double[] wantedMove() {
		return wantAmount > 0 ? new double[] { wantX, wantZ, wantAmount } : null;
	}

	/** In a boat: which paddles your arms are rowing (left, right). */
	static boolean rowingLeft(int m) {
		return System.currentTimeMillis() < rowUntil[0];
	}

	static boolean rowingRight(int m) {
		return System.currentTimeMillis() < rowUntil[1];
	}

	/** True while your hands hold a ladder (the grip then grabs, not uses). */
	static boolean grabbing() {
		return grabbingLadder;
	}

	// ---------------- the bow ----------------

	private static void bow(Minecraft mc, float pt, int m, int o, boolean[] trigger, boolean[] triggerPressed, long t) {
		EntityPlayerSP p = mc.player;
		int holder = -1;
		if (p.getHeldItemMainhand().getItem() instanceof ItemBow) {
			holder = m;
		} else if (p.getHeldItemOffhand().getItem() instanceof ItemBow) {
			holder = o;
		}
		if (!VRModule.twoHandBow() || holder < 0 || !had[0] || !had[1]) {
			if (bowDrawing) {
				bowDrawing = false;
			}
			bowHand = -1;
			return;
		}
		bowHand = holder;
		int string = 1 - holder;
		double dx = pos[holder][0] - pos[string][0], dy = pos[holder][1] - pos[string][1], dz = pos[holder][2] - pos[string][2];
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (!bowDrawing) {
			if (triggerPressed[string] && dist < 0.28D * VR.scale) { // (grab the string at the bow)
				bowDrawing = true;
				VRInput.buzz(string, 0.4F, 30);
			}
		} else if (!trigger[string]) {
			bowDrawing = false; // let go: it shoots (where the arrow points: from your string hand through the bow)
			faceAlong(bowDir, t); // (the game lets go of the bow a moment later: still facing where the arrow points)
			if (dist > 0.12D * VR.scale) {
				bowShots++;
				VRInput.buzz(holder, 0.8F, 60);
			}
		}
		if (dist > 1e-4D) {
			bowDir[0] = dx / dist;
			bowDir[1] = dy / dist;
			bowDir[2] = dz / dist;
		}
		if (bowDrawing && dist > 0.15D * VR.scale && (t / 120L) % 2L == 0L) {
			VRInput.buzz(string, (float) Math.min(0.5D, dist), 10); // (the string pulls)
		}
	}

	/** Self-test: true while the bow's string is held. */
	public static boolean testBowDrawing() {
		return bowDrawing;
	}

	/** The hand holding the bow while you draw it (or -1). */
	static int bowHand() {
		return bowDrawing ? bowHand : -1;
	}

	/** True when this hand's trigger is for the bow's string (not attack or use). */
	static boolean triggerForBow(int h) {
		return bowHand >= 0 && h == 1 - bowHand;
	}

	/** Where the arrow points while you draw the bow (world direction). */
	static double[] bowDirection() {
		return bowDir;
	}

	// ---------------- the fishing rod and throwing ----------------

	private static void flickAndThrow(Minecraft mc, EntityPlayerSP p, int m, boolean squeezeMain, long t) {
		if (!had[m]) {
			throwReady = false;
			return;
		}
		ItemStack held = p.getHeldItemMainhand();
		Item item = held.getItem();
		double[] v = vel[m];
		double speed = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) / VR.scale;
		// the fishing rod: flick it forward to cast, yank it up or back to reel in
		if (item instanceof ItemFishingRod && VRModule.throwing()) {
			double[] head = new double[3];
			VR.directionAt(VR.HEAD + 3, 0, 0, -1, head);
			double forward = (v[0] * head[0] + v[2] * head[2]) / VR.scale;
			if (t - lastFlick > 700L) {
				if (p.fishEntity == null && speed > 2.4D && forward > speed * 0.5D) {
					lastFlick = t;
					faceAlong(v, t);
					tapUse = 1;
					casts++;
				} else if (p.fishEntity != null && speed > 2.0D && (v[1] / VR.scale > 1.2D || forward < -1.2D)) {
					lastFlick = t;
					tapUse = 1;
				}
			}
			throwReady = false;
			return;
		}
		// throwing: hold the grip, throw, let go while your hand moves
		boolean throwable = item instanceof ItemSnowball || item instanceof ItemEgg || item instanceof ItemEnderPearl
				|| item instanceof ItemSplashPotion || item instanceof ItemLingeringPotion || item instanceof ItemExpBottle;
		boolean weapon = item instanceof ItemSword || item instanceof ItemAxe;
		if (!VRModule.throwing() || !(throwable || weapon)) {
			throwReady = false;
			return;
		}
		if (squeezeMain) {
			throwReady = true;
			return;
		}
		if (throwReady) {
			throwReady = false;
			if (throwable ? speed > 1.6D : speed > 3.2D) {
				faceAlong(v, t);
				if (throwable) {
					tapUse = 1;
				} else {
					tapDrop = true; // (a tool or weapon flies out of your hand, like dropping it)
				}
				throwsDone++;
				VRInput.buzz(m, 0.6F, 40);
			}
		}
	}

	private static void faceAlong(double[] v, long t) {
		double l = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		if (l > 1e-4D) {
			faceDir[0] = v[0] / l;
			faceDir[1] = v[1] / l;
			faceDir[2] = v[2] / l;
			faceUntil = t + 300L;
		}
	}

	/** True while the grip is for throwing (held with something you can throw), not using. */
	static boolean gripForThrow() {
		return throwReady;
	}

	/** One press of use (a cast, reel or throw) waiting to happen. */
	static boolean takeTapUse() {
		if (tapUse > 0) {
			tapUse--;
			return true;
		}
		return false;
	}

	/** One throw of the held tool (a drop) waiting to happen. */
	static boolean takeTapDrop() {
		boolean b = tapDrop;
		tapDrop = false;
		return b;
	}

	/**
	 * Where you're acting right now, if it isn't where the controller points: the block you're mining by swinging, the
	 * bow's arrow, or where you threw. Null when there's nothing special.
	 */
	static double[] actionDirection(Minecraft mc, float pt) {
		if (mineTarget != null && mc.player != null) {
			Vec3d eye = mc.player.getPositionEyes(pt);
			BlockPos bp = mineTarget.getBlockPos();
			return new double[] { bp.getX() + 0.5D - eye.xCoord, bp.getY() + 0.5D - eye.yCoord, bp.getZ() + 0.5D - eye.zCoord };
		}
		if (bowDrawing) {
			return bowDir.clone();
		}
		if (System.currentTimeMillis() < faceUntil) {
			return faceDir.clone();
		}
		return null;
	}

	/** The hand each item is in (for the game's hand names). */
	static EnumHand handOf(int h, int m) {
		return h == m ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
	}
}
