package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.then;
import static net.aeroclient.selftest.SelfTest.until;

import net.aeroclient.vr.VR;
import net.aeroclient.vr.VRContainers;
import net.aeroclient.vr.VRHands;
import net.aeroclient.vr.VRModule;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockLever;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * TEST ONLY: VR hands like ImmersiveMC (-Daero.selftest=vrhands): push a door open and flip a lever by touching
 * them, eat at your mouth, put a helmet on your head, scoop water with a bucket, feed and pet a cow, open your
 * backpack over your shoulder, and use a chest, a crafting table, a furnace and an enchanting table right there in
 * the world.
 */
final class VRHandsTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static int bx, by, bz;
	private static int count0;
	private static long motionStart;

	private VRHandsTest() {
	}

	private static void expect(String what, boolean ok) {
		log("vr hands check: " + what + " = " + (ok ? "yes" : "NO") + String.format(java.util.Locale.ROOT, " (you at z %.2f)", mc.player.posZ)
				+ " arm moves " + net.aeroclient.vr.VRBody.testWantFrames + " " + net.aeroclient.vr.VRBody.testWhy + " stick "
				+ mc.player.movementInput.field_192832_b);
		if (!ok) {
			problem(what);
		}
	}

	private static void give(int slot, ItemStack stack) {
		mc.player.inventory.setInventorySlotContents(slot, stack);
		mc.playerController.sendSlotPacket(stack, 36 + slot);
	}

	private static double[] roomDelta(double dx, double dz) {
		double a = -Math.toRadians(VR.testWorldYaw());
		return new double[] { dx * Math.cos(a) + dz * Math.sin(a), -dx * Math.sin(a) + dz * Math.cos(a) };
	}

	private static void rest() {
		AeroExtras.testVrEachFrame = null;
		for (int h = 0; h < 2; h++) {
			AeroExtras.testHandX[h] = AeroExtras.testHandZ[h] = 0.0F;
			AeroExtras.testHandY[h] = h == 1 ? 0.0F : -0.5F; // (the left hand down at your side, out of the way)
			AeroExtras.testTrigger[h] = AeroExtras.testGrip[h] = 0.0F;
		}
		AeroExtras.testAimYaw = 0.0F;
		AeroExtras.testAimPitch = -10.0F;
		AeroExtras.testLeftYaw = 0.0F;
		AeroExtras.testLeftPitch = -10.0F;
		AeroExtras.testHeadPitch = 0.0F;
	}

	/**
	 * Moves a hand's grip (or, with front, the main hand's front) to a world point: from `back` meters before it
	 * (along `from`, a world direction) to it in a fifth of a second, then it stays there.
	 */
	private static void reach(int h, double[] target, double[] from, double back, boolean front) {
		double[] g = front ? VR.testFrontWorld() : VR.testGrip(h);
		float ox = AeroExtras.testHandX[h], oy = AeroExtras.testHandY[h], oz = AeroExtras.testHandZ[h];
		double[] end = { target[0] - g[0], target[1] - g[1], target[2] - g[2] };
		double[] start = { end[0] - from[0] * back, end[1] - from[1] * back, end[2] - from[2] * back };
		double[] re = roomDelta(end[0], end[2]), rs = roomDelta(start[0], start[2]);
		motionStart = System.nanoTime();
		AeroExtras.testVrEachFrame = () -> {
			double k = Math.min(1.0D, (System.nanoTime() - motionStart) / 1.0E9D / 0.2D);
			AeroExtras.testHandX[h] = (float) (ox + rs[0] + (re[0] - rs[0]) * k);
			AeroExtras.testHandY[h] = (float) (oy + start[1] + (end[1] - start[1]) * k);
			AeroExtras.testHandZ[h] = (float) (oz + rs[1] + (re[1] - rs[1]) * k);
		};
	}

	private static double[] center(int x, int y, int z, double dy) {
		return new double[] { x + 0.5D, y + dy, z + 0.5D };
	}

	private static final double[] FORWARD = { 0, 0, 1 }, UP = { 0, 1, 0 };

	private static void where() {
		double[] head = VR.testHead();
		log(String.format(java.util.Locale.ROOT, "vr hands: you at %.2f %.2f %.2f yaw %.1f, head %.2f %.2f %.2f, world yaw %.1f, start %d %d %d",
				mc.player.posX, mc.player.posY, mc.player.posZ, mc.player.rotationYaw, head[0], head[1], head[2], VR.testWorldYaw(), bx, by, bz));
	}

	/** Touches a slot of the open panel with the right hand and pulls the trigger. */
	private static void tapCell(boolean backpack, int index, int kind) {
		then(() -> {
			double[] spot = VRContainers.testCellSpot(backpack, index, kind);
			if (spot == null) {
				problem("no panel cell " + index);
				return;
			}
			reach(1, spot, FORWARD, 0.15D, true);
		});
		pause(8);
		then(() -> {
			log("vr hands: before tapping " + VRContainers.testHover());
			AeroExtras.testTrigger[1] = 1.0F;
		});
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(6);
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/time set 1000");
			mc.player.sendChatMessage("/weather clear");
			mc.player.sendChatMessage("/fill ~-8 ~ ~-8 ~8 ~6 ~12 air");
			mc.player.rotationPitch = 0;
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F; // (facing south: "ahead" is +Z)
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
			VRModule.testImmersive(true);
			net.aeroclient.vr.VRBody.testNoArmWalk = true;
		});
		pause(30);
		then(() -> {
			AeroExtras.testVR = true;
			AeroExtras.testHeadYaw = 0;
			AeroExtras.testHeadPitch = 0;
			AeroExtras.testHeadX = AeroExtras.testHeadZ = 0;
			AeroExtras.testHeadY = 1.6F;
			VR.askToEnter();
		});
		until("VR to start", VR::on, 200);
		pause(30);
		then(() -> {
			rest();
			bx = MathHelper.floor(mc.player.posX);
			by = MathHelper.floor(mc.player.posY);
			bz = MathHelper.floor(mc.player.posZ);
		});
		pause(6);

		// ---------------- a door: push it open ----------------
		then(() -> {
			mc.player.sendChatMessage("/setblock " + bx + " " + by + " " + (bz + 2) + " wooden_door 1");
			mc.player.sendChatMessage("/setblock " + bx + " " + (by + 1) + " " + (bz + 2) + " wooden_door 8");
		});
		pause(10);
		then(() -> reach(1, center(bx, by + 1, bz + 2, 0.3D), FORWARD, 0.35D, false));
		pause(12);
		then(() -> {
			IBlockState st = mc.world.getBlockState(new BlockPos(bx, by, bz + 2));
			boolean open = st.getBlock() instanceof BlockDoor && st.getValue(BlockDoor.OPEN);
			log("vr hands: door " + st + ", used " + VRHands.doorsUsed);
			expect("pushing a door opens it", open);
			rest();
			mc.player.sendChatMessage("/fill " + bx + " " + by + " " + (bz + 2) + " " + bx + " " + (by + 1) + " " + (bz + 2) + " air");
		});
		pause(10);

		// ---------------- a lever: flip it ----------------
		then(() -> {
			mc.player.sendChatMessage("/setblock " + bx + " " + by + " " + (bz + 1) + " stone");
			mc.player.sendChatMessage("/setblock " + bx + " " + (by + 1) + " " + (bz + 1) + " lever 5");
		});
		pause(10);
		then(() -> reach(1, center(bx, by + 1, bz + 1, 0.15D), UP, 0.3D, false));
		pause(12);
		then(() -> {
			IBlockState st = mc.world.getBlockState(new BlockPos(bx, by + 1, bz + 1));
			expect("touching a lever flips it", st.getBlock() instanceof BlockLever && st.getValue(BlockLever.POWERED));
			rest();
			mc.player.sendChatMessage("/fill " + bx + " " + by + " " + (bz + 1) + " " + bx + " " + (by + 1) + " " + (bz + 1) + " air");
		});
		pause(10);

		// ---------------- eat bread at your mouth ----------------
		then(() -> { // (items first, in creative mode, so the server has them too)
			give(0, new ItemStack(Items.BREAD, 8));
			give(1, new ItemStack(Items.IRON_HELMET));
			give(2, new ItemStack(Items.BUCKET));
			give(3, new ItemStack(Items.WHEAT, 10));
			mc.player.inventory.currentItem = 0;
		});
		pause(6);
		then(() -> {
			mc.player.sendChatMessage("/gamemode survival");
			mc.player.sendChatMessage("/effect @p minecraft:hunger 3 250");
		});
		pause(70);
		then(() -> {
			count0 = mc.player.getFoodStats().getFoodLevel();
			log("vr hands: food before " + count0);
			double[] head = VR.testHead();
			reach(1, new double[] { head[0], head[1] - 0.12D, head[2] + 0.05D }, UP, 0.3D, false);
		});
		pause(8);
		then(() -> expect("bread at your mouth starts eating", mc.player.isHandActive() && VRHands.eats > 0));
		then(() -> log("SHOW VR eating"));
		pause(40);
		then(() -> {
			log("vr hands: food after " + mc.player.getFoodStats().getFoodLevel() + ", bread " + mc.player.inventory.getStackInSlot(0).func_190916_E());
			expect("and eats it", mc.player.getFoodStats().getFoodLevel() > count0);
			rest();
		});
		pause(10);
		then(() -> expect("moving it away stops eating", !mc.player.isHandActive()));

		// ---------------- a helmet on your head ----------------
		then(() -> {
			mc.player.inventory.currentItem = 1;
		});
		pause(10);
		then(() -> {
			double[] head = VR.testHead();
			reach(1, new double[] { head[0], head[1] + 0.02D, head[2] }, UP, 0.3D, false);
		});
		pause(12);
		then(() -> {
			expect("a helmet held to your head goes on",
					mc.player.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem() == Items.IRON_HELMET);
			rest();
		});
		pause(6);

		// ---------------- a bucket dipped into water ----------------
		then(() -> {
			mc.player.inventory.currentItem = 2;
			mc.player.sendChatMessage("/fill " + (bx - 1) + " " + (by - 1) + " " + (bz + 1) + " " + (bx + 1) + " " + (by - 1) + " " + (bz + 1) + " water");
		});
		pause(20);
		then(() -> reach(1, center(bx, by - 1, bz + 1, 0.6D), UP, 0.4D, false));
		pause(12);
		then(() -> {
			expect("dipping a bucket into water fills it", mc.player.inventory.getStackInSlot(2).getItem() == Items.WATER_BUCKET);
			rest();
			mc.player.sendChatMessage("/fill " + (bx - 1) + " " + (by - 1) + " " + (bz + 1) + " " + (bx + 1) + " " + (by - 1) + " " + (bz + 1) + " grass");
		});
		pause(10);

		// ---------------- feed and pet a cow ----------------
		then(() -> {
			mc.player.sendChatMessage("/summon cow " + (bx + 0.5D) + " " + by + " " + (bz + 1.6D) + " {NoAI:1b,Rotation:[180f,0f]}");
			mc.player.inventory.currentItem = 3;
		});
		pause(20);
		then(() -> reach(1, new double[] { bx + 0.5D, by + 1.0D, bz + 1.35D }, FORWARD, 0.3D, false));
		pause(14);
		then(() -> {
			java.util.List<net.minecraft.entity.passive.EntityCow> cows = mc.world.getEntitiesWithinAABB(
					net.minecraft.entity.passive.EntityCow.class, mc.player.getEntityBoundingBox().expandXyz(6.0D));
			double[] g = VR.testGrip(1);
			log("vr hands: " + VRHands.testInfo + ", use key " + mc.gameSettings.keyBindUseItem.isKeyDown());
			log("vr hands: feeds " + VRHands.feeds + ", wheat " + mc.player.inventory.getStackInSlot(3).func_190916_E() + ", cows "
					+ (cows.isEmpty() ? "none" : cows.get(0).getEntityBoundingBox().toString()) + ", hand " + g[0] + " " + g[1] + " " + g[2]);
			expect("holding wheat to a cow feeds it", VRHands.feeds > 0 && mc.player.inventory.getStackInSlot(3).func_190916_E() < 10);
			rest();
			mc.player.inventory.currentItem = 4; // (an empty hand)
		});
		pause(6);
		then(() -> {
			give(4, ItemStack.field_190927_a);
			mc.player.inventory.currentItem = 4;
			log("vr hands: petting with " + mc.player.getHeldItemMainhand() + " / " + mc.player.getHeldItemOffhand());
			int pets0 = VRHands.pets;
			motionStart = System.nanoTime();
			double[] g = VR.testGrip(1);
			double[] to = { bx + 0.5D - g[0], by + 1.05D - g[1], bz + 1.3D - g[2] };
			double[] r = roomDelta(to[0], to[2]);
			AeroExtras.testVrEachFrame = () -> { // (stroking its back, side to side)
				double t = (System.nanoTime() - motionStart) / 1.0E9D;
				AeroExtras.testHandX[1] = (float) (r[0] + Math.sin(t * 9.0D) * 0.12D);
				AeroExtras.testHandY[1] = (float) to[1];
				AeroExtras.testHandZ[1] = (float) r[1];
			};
			count0 = pets0;
		});
		pause(30);
		then(() -> {
			log("vr hands: " + VRHands.testInfo);
			expect("stroking the cow pets it (hearts)", VRHands.pets > count0);
			log("SHOW VR petting");
		});
		pause(10);
		then(() -> {
			rest();
			mc.player.sendChatMessage("/kill @e[type=cow]");
		});
		pause(10);

		// ---------------- the backpack over your shoulder ----------------
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			give(4, ItemStack.field_190927_a);
			mc.player.inventory.setInventorySlotContents(12, new ItemStack(Items.DIAMOND, 7));
			mc.playerController.sendSlotPacket(new ItemStack(Items.DIAMOND, 7), 12);
			mc.player.inventory.currentItem = 4;
			double[] head = VR.testHead();
			reach(1, new double[] { head[0] + 0.15D, head[1] - 0.05D, head[2] - 0.2D }, UP, 0.3D, false);
		});
		pause(10);
		then(() -> AeroExtras.testGrip[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testGrip[1] = 0.0F);
		pause(4);
		then(() -> {
			expect("reaching over your shoulder opens the backpack", VRContainers.testBackpackShown());
			rest();
			AeroExtras.testHandY[0] = 0.1F; // (the left hand up in front of you: the backpack is on it)
			AeroExtras.testHandX[0] = 0.15F;
			AeroExtras.testHeadPitch = -30.0F;
		});
		pause(16);
		then(() -> log("SHOW VR backpack"));
		pause(10);
		tapCell(true, 12, VRContainers.TEST_SLOT); // (the diamonds, into your hand)
		then(() -> {
			log("vr hands: backpack " + VRContainers.lastAction);
			expect("touching an item in the backpack puts it in your hand", mc.player.inventory.getCurrentItem().getItem() == Items.DIAMOND);
		});
		then(() -> {
			rest();
			double[] head = VR.testHead();
			reach(1, new double[] { head[0] + 0.15D, head[1] - 0.05D, head[2] - 0.2D }, UP, 0.3D, false);
		});
		pause(10);
		then(() -> AeroExtras.testGrip[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testGrip[1] = 0.0F);
		pause(4);
		then(() -> {
			log("vr hands: " + VRHands.testInfo);
			expect("and again closes it", !VRContainers.testBackpackShown());
			rest();
		});
		pause(6);

		// ---------------- a chest, right there ----------------
		then(() -> {
			mc.player.inventory.setInventorySlotContents(4, ItemStack.field_190927_a);
			mc.playerController.sendSlotPacket(ItemStack.field_190927_a, 36 + 4);
			mc.player.sendChatMessage("/setblock " + bx + " " + by + " " + (bz + 2) + " chest 2 replace {Items:[{Slot:0b,id:\"minecraft:gold_ingot\",Count:5b}]}");
		});
		pause(14);
		then(() -> reach(1, center(bx, by, bz + 2, 0.45D), FORWARD, 0.3D, false)); // (your hand at the lid)
		pause(16);
		then(() -> reach(1, center(bx, by, bz + 2, 1.05D), UP, 0.6D, false)); // (lift it)
		pause(20);
		then(() -> {
			log("vr hands: " + VRHands.testInfo + ", fastest up in a chest " + VRHands.testMaxUp);
			double[] g = VR.testGrip(1);
			log("vr hands: opened " + VRHands.opened + ", open in the world " + VRContainers.testOpenType() + ", hand " + g[0] + " "
					+ g[1] + " " + g[2] + ", chest at " + bx + " " + by + " " + (bz + 2) + " " + mc.world.getBlockState(new BlockPos(bx, by, bz + 2)));
			expect("lifting a chest's lid opens it in the world", VRContainers.testOpenType() == 0 && mc.currentScreen == null);
			rest();
			AeroExtras.testHeadPitch = -30.0F;
		});
		pause(14);
		then(() -> { where(); log("SHOW VR chest"); });
		pause(10);
		tapCell(false, 0, VRContainers.TEST_SLOT);
		pause(6);
		then(() -> {
			boolean gold = false;
			for (int i = 0; i < 36; i++) {
				gold |= mc.player.inventory.getStackInSlot(i).getItem() == Items.GOLD_INGOT;
			}
			log("vr hands: chest " + VRContainers.lastAction);
			expect("touching the gold in the chest gives it to you", gold);
		});
		tapCell(false, 0, VRContainers.TEST_CLOSE);
		then(() -> {
			expect("the X closes it", VRContainers.testOpenType() == -1);
			rest();
			mc.player.sendChatMessage("/setblock " + bx + " " + by + " " + (bz + 2) + " air");
		});
		pause(10);

		// ---------------- a crafting table: planks on the grid make sticks ----------------
		then(() -> {
			mc.player.sendChatMessage("/setblock " + bx + " " + by + " " + (bz + 2) + " crafting_table");
			give(5, new ItemStack(net.minecraft.init.Blocks.PLANKS, 8));
			mc.player.inventory.currentItem = 5;
		});
		pause(14);
		then(() -> reach(1, center(bx, by, bz + 2, 0.9D), FORWARD, 0.2D, false));
		pause(10);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(16);
		then(() -> {
			log("vr hands: " + VRHands.testInfo + ", opened " + VRHands.opened + ", screen " + mc.currentScreen + ", containers: "
					+ VRContainers.testLog);
			expect("a crafting table opens in the world", VRContainers.testOpenType() == 1);
			rest();
			AeroExtras.testHeadPitch = -40.0F;
		});
		pause(10);
		tapCell(false, 2, VRContainers.TEST_SLOT); // (the top middle)
		tapCell(false, 5, VRContainers.TEST_SLOT); // (the middle)
		then(() -> { where(); log("SHOW VR crafting table"); });
		pause(10);
		tapCell(false, 0, VRContainers.TEST_RESULT);
		then(() -> {
			boolean sticks = false;
			for (int i = 0; i < 36; i++) {
				sticks |= mc.player.inventory.getStackInSlot(i).getItem() == Items.STICK;
			}
			log("vr hands: table " + VRContainers.lastAction);
			expect("two planks on the grid craft sticks into your inventory", sticks);
		});
		tapCell(false, 0, VRContainers.TEST_CLOSE);
		then(() -> {
			rest();
			mc.player.sendChatMessage("/setblock " + bx + " " + by + " " + (bz + 2) + " furnace 2");
		});
		pause(14);

		// ---------------- a furnace and an enchanting table ----------------
		then(() -> reach(1, center(bx, by, bz + 2, 0.5D), FORWARD, 0.2D, false));
		pause(10);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(16);
		then(() -> {
			expect("a furnace opens in the world", VRContainers.testOpenType() == 2);
			rest();
			AeroExtras.testHeadPitch = -20.0F;
		});
		pause(10);
		then(() -> log("SHOW VR furnace"));
		pause(10);
		tapCell(false, 0, VRContainers.TEST_CLOSE);
		then(() -> {
			rest();
			mc.player.sendChatMessage("/setblock " + bx + " " + by + " " + (bz + 2) + " enchanting_table");
		});
		pause(14);
		then(() -> reach(1, center(bx, by, bz + 2, 0.7D), FORWARD, 0.2D, false));
		pause(10);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(16);
		then(() -> {
			expect("an enchanting table opens in the world", VRContainers.testOpenType() == 3);
			rest();
		});
		pause(10);
		then(() -> log("SHOW VR enchanting table"));
		pause(10);
		then(() -> {
			rest();
			mc.player.closeScreen();
			mc.player.sendChatMessage("/setblock " + bx + " " + by + " " + (bz + 2) + " air");
		});
		pause(10);
		then(() -> expect("nothing is left open", VRContainers.testOpenType() == -1 && mc.currentScreen == null));

		// ---------------- done ----------------
		then(() -> {
			VRModule.testImmersive(false);
			net.aeroclient.vr.VRBody.testNoArmWalk = false;
			AeroExtras.vrExit();
		});
		until("VR to end", () -> !VR.on(), 60);
		then(() -> {
			AeroExtras.testVR = false;
			log("DONE: " + SelfTest.problems + " problems");
		});
		pause(20);
		then(() -> mc.shutdown());
	}
}
