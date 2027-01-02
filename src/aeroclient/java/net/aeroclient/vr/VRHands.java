package net.aeroclient.vr;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockEnchantmentTable;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockShulkerBox;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemElytra;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Using things with your hands in VR, like ImmersiveMC (our own code):
 * <ul>
 * <li>push doors, trapdoors and gates open, flip levers and press buttons by touching them</li>
 * <li>lift a chest's lid with your hand (or touch a crafting table, furnace or enchanting table and pull the
 * trigger) to open it in the world</li>
 * <li>eat and drink by bringing food, a potion or milk to your mouth</li>
 * <li>put armor on by holding it where it goes (a helmet to your head, boots to your feet)</li>
 * <li>dip an empty bucket into water or lava to scoop it</li>
 * <li>feed animals by holding their food to them, and pet them (hearts)</li>
 * <li>reach over your shoulder and squeeze the grip to open your backpack</li>
 * </ul>
 * Fair play: each is the same as right-clicking that thing (vanilla reach from your eyes, facing it first, never
 * through walls). Petting only shows hearts to you.
 */
public final class VRHands {

	private static final double[][] pos = new double[2][3], vel = new double[2][3];
	private static final boolean[] had = new boolean[2];
	private static final Map<BlockPos, Long> blockCooldown = new HashMap<>();
	private static final Map<Integer, Long> entityCooldown = new HashMap<>();
	private static long armorAt, bucketAt, backpackAt;
	private static final boolean[] touching = new boolean[2];
	private static final long[] eatRetryAt = new long[2];
	private static float lastWorldYaw = Float.NaN;
	/** The hand eating or drinking right now (-1 none): the use key is held quietly while it's at your mouth. */
	static int eatingHand = -1;
	/** Where the last thing you opened by hand is, and when (so the world version of its screen knows where to go). */
	static BlockPos openedPos;
	static long openedAt;
	/** Self-test: what happened last with an animal. */
	public static String testInfo = "";
	public static double testMaxUp;
	/** Self-test: how many times each thing happened. */
	public static int doorsUsed, opened, eats, armorOn, scoops, feeds, pets, backpacks;

	private VRHands() {
	}

	static void reset() {
		had[0] = had[1] = false;
		eatingHand = -1;
		blockCooldown.clear();
		entityCooldown.clear();
		lastWorldYaw = Float.NaN;
	}

	/** Every frame while playing (no menu open). */
	static void frame(Minecraft mc, float pt, int m, int o, boolean[] triggerPressed, boolean[] gripPressed) {
		EntityPlayerSP p = mc.player;
		if (p == null || mc.world == null || mc.playerController == null || p.isSpectator()) {
			return;
		}
		float dt = Math.max(0.004F, VR.frameSeconds);
		boolean turned = !Float.isNaN(lastWorldYaw) && Math.abs(VR.worldYaw - lastWorldYaw) > 0.01F;
		lastWorldYaw = VR.worldYaw;
		double[] feet = new double[3], now = new double[3];
		VR.feet(mc, pt, feet);
		for (int h = 0; h < 2; h++) {
			int c = VR.HAND0 + h * VR.HAND_STRIDE;
			if (VR.d[c] < 0.5F) {
				had[h] = false;
				continue;
			}
			VR.offsetAt(c + VR.H_GRIP, now);
			for (int i = 0; i < 3; i++) {
				now[i] += feet[i];
			}
			if (had[h] && !turned) {
				for (int i = 0; i < 3; i++) {
					vel[h][i] += ((now[i] - pos[h][i]) / dt - vel[h][i]) * 0.5D;
				}
			} else {
				vel[h][0] = vel[h][1] = vel[h][2] = 0;
			}
			System.arraycopy(now, 0, pos[h], 0, 3);
			had[h] = true;
		}
		long t = System.currentTimeMillis();
		if (!VRModule.handUse()) {
			stopEating(mc);
			return;
		}
		double[] head = new double[3], look = new double[3];
		VR.offsetAt(VR.HEAD, head);
		for (int i = 0; i < 3; i++) {
			head[i] += feet[i];
		}
		VR.directionAt(VR.HEAD + 3, 0, 0, -1, look);
		eat(mc, p, m, head, look, t);
		for (int h = 0; h < 2; h++) {
			touching[h] = false;
			if (!had[h]) {
				continue;
			}
			touchBlocks(mc, p, h, m, triggerPressed[h], t);
			armor(mc, p, h, m, head, t);
			bucket(mc, p, h, m, t);
			animals(mc, p, h, m, t);
		}
		backpack(mc, p, head, look, gripPressed, t);
	}

	private static EnumHand hand(int h, int m) {
		return h == m ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
	}

	private static double speed(int h) {
		return Math.sqrt(vel[h][0] * vel[h][0] + vel[h][1] * vel[h][1] + vel[h][2] * vel[h][2]) / VR.scale;
	}

	/** Turns you to look at this point (like moving the mouse there), before using what's there. */
	private static void faceAt(Minecraft mc, Vec3d at) {
		Vec3d eye = mc.player.getPositionEyes(1.0F);
		VRInput.faceToward(mc, new double[] { at.xCoord - eye.xCoord, at.yCoord - eye.yCoord, at.zCoord - eye.zCoord });
	}

	/** True if this point is in reach from your eyes, with nothing solid in between. */
	private static boolean reachable(Minecraft mc, BlockPos bp, Vec3d at) {
		Vec3d eye = mc.player.getPositionEyes(1.0F);
		if (eye.distanceTo(at) > mc.playerController.getBlockReachDistance()) {
			return false;
		}
		RayTraceResult r = mc.world.rayTraceBlocks(eye, at, false, true, false);
		return r == null || r.typeOfHit != RayTraceResult.Type.BLOCK || r.getBlockPos().equals(bp);
	}

	// ---------------- doors, trapdoors, gates, levers, buttons, and opening containers ----------------

	/** True for blocks your hand uses by touching them (so swinging into them doesn't break them). */
	static boolean usesByHand(Block b) {
		return VRModule.handUse() && (b instanceof BlockDoor || b instanceof BlockTrapDoor || b instanceof BlockFenceGate
				|| b instanceof BlockLever || b instanceof BlockButton || b instanceof BlockChest || b instanceof BlockEnderChest
				|| b instanceof BlockShulkerBox || b instanceof BlockWorkbench || b instanceof BlockFurnace
				|| b instanceof BlockEnchantmentTable);
	}

	private static void touchBlocks(Minecraft mc, EntityPlayerSP p, int h, int m, boolean triggerPressed, long t) {
		Vec3d at = new Vec3d(pos[h][0], pos[h][1], pos[h][2]);
		BlockPos bp = new BlockPos(at);
		IBlockState st = mc.world.getBlockState(bp);
		Block b = st.getBlock();
		boolean push = b instanceof BlockDoor && st.getMaterial() != Material.IRON
				|| b instanceof BlockTrapDoor && st.getMaterial() != Material.IRON || b instanceof BlockFenceGate
				|| b instanceof BlockLever || b instanceof BlockButton;
		boolean container = b instanceof BlockChest || b instanceof BlockEnderChest || b instanceof BlockShulkerBox
				|| b instanceof BlockWorkbench || b instanceof BlockFurnace || b instanceof BlockEnchantmentTable;
		if (!push && !container) {
			return;
		}
		AxisAlignedBB box = st.getBoundingBox(mc.world, bp).offset(bp).expandXyz(0.06D);
		if (!box.isVecInside(at)) {
			return;
		}
		touching[h] = true; // (this hand's trigger opens it: no attack on it)
		Long until = blockCooldown.get(bp);
		if (until != null && t < until) {
			return;
		}
		if (container) {
			testMaxUp = Math.max(testMaxUp, vel[h][1]);
		}
		boolean go;
		if (push) {
			go = speed(h) > 0.4D; // (a push, not a hand resting there)
		} else if (b instanceof BlockChest || b instanceof BlockEnderChest || b instanceof BlockShulkerBox) {
			go = vel[h][1] / VR.scale > 0.4D || triggerPressed; // (lift the lid, or pull the trigger at it)
		} else {
			go = triggerPressed;
		}
		if (!go || !reachable(mc, bp, at)) {
			testInfo = "touched " + b + " go " + go + " reachable " + reachable(mc, bp, at) + " up " + vel[h][1];
			return;
		}
		blockCooldown.put(copy(bp), t + 700L);
		Vec3d eye = p.getPositionEyes(1.0F);
		EnumFacing side = EnumFacing.getFacingFromVector((float) (eye.xCoord - (bp.getX() + 0.5D)),
				(float) (eye.yCoord - (bp.getY() + 0.5D)), (float) (eye.zCoord - (bp.getZ() + 0.5D)));
		faceAt(mc, at);
		if (container) {
			openedPos = copy(bp);
			openedAt = t;
		}
		EnumActionResult r = mc.playerController.processRightClickBlock(p, mc.world, bp, side, at, hand(h, m));
		testInfo = "used " + b + ": " + r;
		if (r == EnumActionResult.SUCCESS) {
			p.swingArm(hand(h, m));
			VRInput.buzz(h, 0.5F, 30);
			if (container) {
				opened++;
			} else {
				doorsUsed++;
			}
		}
	}

	/** Remembers a container you opened with the trigger or grip (pointing), so it opens in the world too. */
	static void usedBlock(BlockPos bp) {
		openedPos = bp == null ? null : copy(bp);
		openedAt = System.currentTimeMillis();
	}

	/** (A block position the game won't change later.) */
	static BlockPos copy(BlockPos bp) {
		return new BlockPos(bp.getX(), bp.getY(), bp.getZ());
	}

	// ---------------- eating and drinking ----------------

	private static boolean edible(EntityPlayerSP p, ItemStack s) {
		Item i = s.getItem();
		if (i instanceof ItemFood) {
			return true; // (the food itself says if you can eat it now; a "no" waits a second before asking again)
		}
		return i instanceof ItemPotion && !(i instanceof net.minecraft.item.ItemSplashPotion)
				&& !(i instanceof net.minecraft.item.ItemLingeringPotion) || i == Items.MILK_BUCKET;
	}

	private static void eat(Minecraft mc, EntityPlayerSP p, int m, double[] head, double[] look, long t) {
		// your mouth: a little in front of and below your eyes
		double mx = head[0] + look[0] * 0.06D * VR.scale, my = head[1] - 0.1D * VR.scale, mz = head[2] + look[2] * 0.06D * VR.scale;
		if (eatingHand >= 0) {
			int h = eatingHand;
			double d = dist(pos[h], mx, my, mz);
			if (!had[h] || d > 0.24D * VR.scale || !p.isHandActive()) {
				if (!p.isHandActive()) {
					eatRetryAt[h] = t + 350L; // (finished one: the next one after a moment, if you keep it there)
				}
				stopEating(mc);
			}
			return;
		}
		for (int h = 0; h < 2; h++) {
			if (!had[h] || t < eatRetryAt[h]) {
				continue;
			}
			ItemStack s = p.getHeldItem(hand(h, m));
			if (s.func_190926_b() || !edible(p, s) || dist(pos[h], mx, my, mz) > 0.16D * VR.scale || p.isHandActive()) {
				continue;
			}
			if (mc.playerController.processRightClick(p, mc.world, hand(h, m)) == EnumActionResult.SUCCESS && p.isHandActive()) {
				eatingHand = h;
				eats++;
				VRInput.holdUseQuietly(mc, true);
				return;
			}
			eatRetryAt[h] = t + 1000L; // (not hungry, say)
		}
	}

	private static void stopEating(Minecraft mc) {
		if (eatingHand >= 0) {
			eatingHand = -1;
			VRInput.holdUseQuietly(mc, false); // (the game stops eating when use lets go, like the mouse)
		}
	}

	private static double dist(double[] a, double x, double y, double z) {
		double dx = a[0] - x, dy = a[1] - y, dz = a[2] - z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	// ---------------- armor ----------------

	private static void armor(Minecraft mc, EntityPlayerSP p, int h, int m, double[] head, long t) {
		ItemStack s = p.getHeldItem(hand(h, m));
		if (s.func_190926_b() || t < armorAt) {
			return;
		}
		EntityEquipmentSlot slot = EntityLiving.getSlotForItemStack(s);
		if (slot.getSlotType() != EntityEquipmentSlot.Type.ARMOR || !(s.getItem() instanceof ItemArmor
				|| s.getItem() instanceof ItemElytra) || !p.getItemStackFromSlot(slot).func_190926_b()) {
			return;
		}
		double down;
		switch (slot) {
		case HEAD:
			down = 0.0D;
			break;
		case CHEST:
			down = 0.45D;
			break;
		case LEGS:
			down = 0.85D;
			break;
		default:
			down = 1.3D;
			break;
		}
		double d = dist(pos[h], head[0], head[1] - down * VR.scale, head[2]);
		if (d < (slot == EntityEquipmentSlot.FEET ? 0.35D : 0.22D) * VR.scale) {
			armorAt = t + 800L;
			if (mc.playerController.processRightClick(p, mc.world, hand(h, m)) == EnumActionResult.SUCCESS) {
				armorOn++;
				VRInput.buzz(h, 0.6F, 50);
			}
		}
	}

	// ---------------- buckets ----------------

	private static void bucket(Minecraft mc, EntityPlayerSP p, int h, int m, long t) {
		ItemStack s = p.getHeldItem(hand(h, m));
		if (s.getItem() != Items.BUCKET || t < bucketAt) {
			return;
		}
		Vec3d at = new Vec3d(pos[h][0], pos[h][1], pos[h][2]);
		BlockPos bp = new BlockPos(at);
		IBlockState st = mc.world.getBlockState(bp);
		if (!(st.getBlock() instanceof BlockLiquid) || st.getValue(BlockLiquid.LEVEL) != 0 || !reachable(mc, bp, at)) {
			return;
		}
		bucketAt = t + 800L;
		faceAt(mc, new Vec3d(bp.getX() + 0.5D, bp.getY() + 0.5D, bp.getZ() + 0.5D)); // (the bucket scoops what you look at)
		if (mc.playerController.processRightClick(p, mc.world, hand(h, m)) == EnumActionResult.SUCCESS) {
			scoops++;
			VRInput.buzz(h, 0.5F, 40);
		}
	}

	// ---------------- feeding and petting animals ----------------

	private static void animals(Minecraft mc, EntityPlayerSP p, int h, int m, long t) {
		Vec3d at = new Vec3d(pos[h][0], pos[h][1], pos[h][2]);
		List<Entity> list = mc.world.getEntitiesWithinAABBExcludingEntity(p, new AxisAlignedBB(at, at).expandXyz(0.4D));
		ItemStack s = p.getHeldItem(hand(h, m));
		for (Entity e : list) {
			if (!(e instanceof EntityLiving) || e.isDead || !e.getEntityBoundingBox().expandXyz(0.12D).isVecInside(at)) {
				continue;
			}
			Long until = entityCooldown.get(e.getEntityId());
			if (until != null && t < until) {
				continue;
			}
			if (!p.canEntityBeSeen(e) || p.getPositionEyes(1.0F).distanceTo(at) > 3.0D) {
				continue;
			}
			boolean food = e instanceof EntityAnimal && !s.func_190926_b() && ((EntityAnimal) e).isBreedingItem(s);
			if (food) {
				entityCooldown.put(e.getEntityId(), t + 1000L);
				faceAt(mc, new Vec3d(e.posX, e.posY + e.height * 0.5D, e.posZ));
				// (like right-clicking it: the server feeds it; the game here often says "pass" for animals)
				mc.playerController.interactWithEntity(p, e, hand(h, m));
				feeds++;
				p.swingArm(hand(h, m));
				VRInput.buzz(h, 0.5F, 40);
				return;
			}
			testInfo = "animal " + e.getName() + " empty hand " + s.func_190926_b() + " speed " + speed(h);
			if (s.func_190926_b() && (e instanceof EntityAnimal || e instanceof EntityTameable) && speed(h) > 0.25D) {
				entityCooldown.put(e.getEntityId(), t + 600L); // petting: hearts, only for you
				for (int i = 0; i < 3; i++) {
					mc.world.spawnParticle(EnumParticleTypes.HEART, at.xCoord + (Math.random() - 0.5D) * 0.3D,
							at.yCoord + 0.2D + Math.random() * 0.2D, at.zCoord + (Math.random() - 0.5D) * 0.3D, 0.0D, 0.05D, 0.0D);
				}
				pets++;
				VRInput.buzz(h, 0.2F, 30);
				return;
			}
		}
	}

	// ---------------- the backpack over your shoulder ----------------

	private static void backpack(Minecraft mc, EntityPlayerSP p, double[] head, double[] look, boolean[] gripPressed, long t) {
		if (t < backpackAt) {
			return;
		}
		double fl = Math.hypot(look[0], look[2]);
		double fx = fl > 1e-4D ? look[0] / fl : 0, fz = fl > 1e-4D ? look[2] / fl : 1;
		for (int h = 0; h < 2; h++) {
			if (!had[h] || !gripPressed[h]) {
				continue;
			}
			double dx = pos[h][0] - head[0], dy = pos[h][1] - head[1], dz = pos[h][2] - head[2];
			double behind = -(dx * fx + dz * fz), side = Math.abs(dx * fz - dz * fx);
			testInfo = "grip at shoulder? up " + dy + " behind " + behind + " side " + side;
			if (dy > -0.35D * VR.scale && dy < 0.25D * VR.scale && behind > 0.0D && behind < 0.4D * VR.scale
					&& side < 0.45D * VR.scale) { // (over your shoulder, behind your head)
				backpackAt = t + 500L;
				VRContainers.toggleBackpack(mc);
				backpacks++;
				VRInput.buzz(h, 0.6F, 60);
				return;
			}
		}
	}

	/** True while this hand is in a door, lever, chest or table it uses by touch (its trigger opens, not attacks). */
	static boolean touching(int h) {
		return touching[h] && VRModule.handUse();
	}
}
