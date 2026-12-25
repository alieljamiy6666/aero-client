package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.show;
import static net.aeroclient.selftest.SelfTest.then;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.aeroclient.gui.AeroItemGuideScreen;
import net.aeroclient.gui.AeroSkinEditorScreen;
import net.aeroclient.world.AeroBuildToolsScreen;
import net.aeroclient.world.BuildTools;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** TEST ONLY: Batch 4 (Build Tools, Item Guide, Skin Editor) in the self-test world. */
final class BuildTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static BlockPos base;
	private static AeroSkinEditorScreen editor;
	private static int skinsBefore;

	private BuildTest() {
	}

	private static void hold(Block b) {
		ItemStack s = new ItemStack(b);
		mc.player.inventory.setInventorySlotContents(mc.player.inventory.currentItem, s);
		mc.playerController.sendSlotPacket(s, 36 + mc.player.inventory.currentItem); // (creative: tell the world too)
	}

	private static int count(BlockPos a, BlockPos b, Block what) {
		int n = 0;
		for (int x = Math.min(a.getX(), b.getX()); x <= Math.max(a.getX(), b.getX()); x++) {
			for (int y = Math.min(a.getY(), b.getY()); y <= Math.max(a.getY(), b.getY()); y++) {
				for (int z = Math.min(a.getZ(), b.getZ()); z <= Math.max(a.getZ(), b.getZ()); z++) {
					if (mc.world.getBlockState(new BlockPos(x, y, z)).getBlock() == what) {
						n++;
					}
				}
			}
		}
		return n;
	}

	private static void expect(String what, int got, int want) {
		log("build check: " + what + " = " + got + " (want " + want + ")");
		if (got != want) {
			problem(what + ": " + got + ", wanted " + want);
		}
	}

	private static Object call(Object o, String name, Class<?>[] types, Object... args) throws Exception {
		Class<?> c = o.getClass();
		while (c != null) {
			try {
				Method m = c.getDeclaredMethod(name, types);
				m.setAccessible(true);
				return m.invoke(o, args);
			} catch (NoSuchMethodException e) {
				c = c.getSuperclass();
			}
		}
		throw new NoSuchMethodException(name);
	}

	private static float field(Object o, String name) throws Exception {
		Field f = o.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return ((Number) f.get(o)).floatValue();
	}

	private static void press(GuiScreen s, int id) throws Exception {
		for (GuiButton b : net.minecraft.client.gui.AeroSelfTestAccess.buttons(s)) {
			if (b.id == id) {
				call(s, "actionPerformed", new Class<?>[] { GuiButton.class }, b);
				return;
			}
		}
		problem("no button " + id + " on " + s.getClass().getSimpleName());
	}

	static void plan() {
		then(() -> { // a clean spot for the pictures: no mobs, dropped items or blocks left from earlier runs
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/fill ~-14 ~ ~-10 ~14 ~8 ~14 air");
		});
		pause(30);
		then(() -> mc.ingameGUI.getChatGUI().clearChatMessages(true)); // (no chat lines in the pictures)
		then(() -> {
			net.aeroclient.module.Module hb = net.aeroclient.AeroClient.MODULES.getModule("AeroHitbox");
			if (hb != null) {
				hb.setEnabled(false); // (cleaner pictures)
			}
			mc.player.rotationYaw = 0.0F; // facing +z
			mc.player.rotationPitch = 20.0F;
			base = new BlockPos(mc.player).add(-2, 0, 9); // straight ahead, a little way off
			BuildTools.corner1 = base;
			BuildTools.corner2 = base.add(4, 3, 4); // 5 x 4 x 5 = 100 blocks
			hold(Blocks.STONEBRICK);
			log("build: " + BuildTools.run(BuildTools.FILL, null));
		});
		pause(40);
		then(() -> expect("filled with stone bricks", count(base, base.add(4, 3, 4), Blocks.STONEBRICK), 100));
		show("Build Tools: filled box", null);
		then(() -> {
			hold(Blocks.GLASS);
			log("build: " + BuildTools.run(BuildTools.HOLLOW, null));
			mc.player.rotationPitch = 8.0F; // (the whole box in the picture)
		});
		pause(40);
		then(() -> {
			expect("hollow box: air inside", count(base.add(1, 1, 1), base.add(3, 2, 3), Blocks.AIR), 18);
			expect("hollow box: glass shell", count(base, base.add(4, 3, 4), Blocks.GLASS), 82);
		});
		show("Build Tools: hollow glass box", null);
		then(() -> mc.player.rotationPitch = 20.0F);
		then(() -> log("build: " + BuildTools.undo()));
		pause(40);
		then(() -> expect("undo brings the stone bricks back", count(base, base.add(4, 3, 4), Blocks.STONEBRICK), 100));
		then(() -> {
			log("build: " + BuildTools.copy());
			log("build: " + BuildTools.paste(base.add(-8, 0, 0)));
		});
		pause(40);
		then(() -> {
			expect("pasted copy", count(base.add(-8, 0, 0), base.add(-4, 3, 4), Blocks.STONEBRICK), 100);
			mc.player.rotationYaw = 30.0F; // a bit to the right, to see the copy next to the original
			mc.player.rotationPitch = 18.0F;
		});
		show("Build Tools: pasted copy", null);
		then(() -> {
			mc.player.rotationYaw = 0.0F;
			mc.player.rotationPitch = 20.0F;
		});
		then(() -> log("build: " + BuildTools.undo()));
		pause(40);
		then(() -> expect("undo the paste", count(base.add(-8, 0, 0), base.add(-4, 3, 4), Blocks.STONEBRICK), 0));
		then(() -> {
			hold(Blocks.PLANKS);
			log("build: " + BuildTools.run(BuildTools.REPLACE, Blocks.STONEBRICK.getDefaultState()));
		});
		pause(40);
		then(() -> expect("replace stone bricks with planks", count(base, base.add(4, 3, 4), Blocks.PLANKS), 100));
		then(() -> {
			hold(Blocks.GLASS);
			log("build: " + BuildTools.run(BuildTools.WALLS, null));
		});
		pause(40);
		then(() -> expect("walls", count(base, base.add(4, 3, 4), Blocks.GLASS), 64));
		then(() -> log("build: " + BuildTools.run(BuildTools.CLEAR, null)));
		pause(40);
		then(() -> expect("clear", count(base, base.add(4, 3, 4), Blocks.AIR), 100));
		// mirror: place a block 3 to the east, the copy appears 3 to the west
		final BlockPos[] placed = new BlockPos[1];
		then(() -> { // (the world gives the gold block, so it knows what's in your hand)
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar." + mc.player.inventory.currentItem + " gold_block");
		});
		pause(15);
		then(() -> {
			BuildTools.mirror = 1;
			BuildTools.mirrorCenter = new BlockPos(mc.player).getX();
			log("holding: " + mc.player.getHeldItemMainhand().getDisplayName());
			BlockPos ground = new BlockPos(mc.player).add(2, -1, -4); // (away from the test's mobs)
			placed[0] = ground.up();
			mc.playerController.processRightClickBlock(mc.player, mc.world, ground, EnumFacing.UP,
					new Vec3d(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5), EnumHand.MAIN_HAND);
		});
		pause(30);
		then(() -> {
			BlockPos m = new BlockPos(2 * BuildTools.mirrorCenter - placed[0].getX(), placed[0].getY(), placed[0].getZ());
			expect("placed gold block", mc.world.getBlockState(placed[0]).getBlock() == Blocks.GOLD_BLOCK ? 1 : 0, 1);
			expect("mirrored gold block", mc.world.getBlockState(m).getBlock() == Blocks.GOLD_BLOCK ? 1 : 0, 1);
			boolean ok = mc.playerController.clickBlock(placed[0], EnumFacing.UP); // (creative: breaks it at once, like a click)
			log("clicked: " + ok + ", now " + mc.world.getBlockState(placed[0]).getBlock().getLocalizedName());
		});
		pause(10);
		then(() -> log("10 ticks later: " + mc.world.getBlockState(placed[0]).getBlock().getLocalizedName()));
		pause(20);
		then(() -> {
			BlockPos m = new BlockPos(2 * BuildTools.mirrorCenter - placed[0].getX(), placed[0].getY(), placed[0].getZ());
			expect("mirrored break", mc.world.getBlockState(m).getBlock() == Blocks.AIR ? 1 : 0, 1);
			BuildTools.corner1 = base;
			BuildTools.corner2 = base.add(4, 3, 4);
			hold(Blocks.STONEBRICK);
		});
		show("Build Tools: menu", () -> new AeroBuildToolsScreen(null));

		// the item guide
		show("Item Guide: piston", () -> new AeroItemGuideScreen(null, new ItemStack(Blocks.PISTON)));
		show("Item Guide: iron ingot", () -> new AeroItemGuideScreen(null, new ItemStack(Items.IRON_INGOT)));
		show("Item Guide: diamond", () -> new AeroItemGuideScreen(null, new ItemStack(Items.DIAMOND)));
		then(() -> {
			mc.displayGuiScreen(new AeroItemGuideScreen(null, null));
			try {
				for (char c : "torch".toCharArray()) {
					call(mc.currentScreen, "keyTyped", new Class<?>[] { char.class, int.class }, c, 0);
				}
			} catch (Exception e) {
				problem("typing in the item guide: " + e);
			}
		});
		pause(14);
		then(() -> log("SHOW Item Guide: search torch"));
		pause(16);
		then(() -> {
			GuiInventory inv = new GuiInventory(mc.player);
			mc.displayGuiScreen(inv);
			mc.player.inventory.setInventorySlotContents(0, new ItemStack(Blocks.CRAFTING_TABLE));
		});
		pause(6);
		then(() -> {
			net.minecraft.client.gui.inventory.GuiContainer inv = (net.minecraft.client.gui.inventory.GuiContainer) mc.currentScreen;
			net.minecraft.inventory.Slot slot = null; // (in creative this is the creative inventory)
			for (net.minecraft.inventory.Slot sl : inv.inventorySlots.inventorySlots) {
				if (sl.getHasStack()) {
					slot = sl;
					break;
				}
			}
			boolean opened = net.aeroclient.module.utility.ItemGuideModule.containerKey(inv, 34, slot);
			expect("G over an item opens the guide", opened && mc.currentScreen instanceof AeroItemGuideScreen ? 1 : 0, 1);
		});
		pause(14);
		then(() -> log("SHOW Item Guide: from the inventory"));
		pause(16);

		// the skin editor
		then(() -> {
			skinsBefore = EaglerProfile.customSkins.size();
			editor = new AeroSkinEditorScreen(null);
			mc.displayGuiScreen(editor);
		});
		pause(10);
		then(() -> {
			try { // paint a red stripe across the face (pixels 9..14 of row 12), mirror on
				int cell = (int) field(editor, "cell"); // red is the 5th color of the 2nd row
				call(editor, "clickColors", new Class<?>[] { int.class, int.class }, (int) field(editor, "rightX") + 4 * cell + 2,
						(int) field(editor, "palY") + 20 + (cell + 1) + 2);
				float cx = field(editor, "canvasX"), cy = field(editor, "canvasY"), s = field(editor, "scale");
				int px = (int) (cx + 9 * s + s / 2), py = (int) (cy + 12 * s + s / 2);
				call(editor, "mouseClicked", new Class<?>[] { int.class, int.class, int.class }, px, py, 0);
				call(editor, "mouseClickMove", new Class<?>[] { int.class, int.class, int.class, long.class },
						(int) (cx + 11 * s + s / 2), py, 0, 0L);
				call(editor, "mouseReleased", new Class<?>[] { int.class, int.class, int.class }, px, py, 0);
				log("skin editor painted");
			} catch (Exception e) {
				problem("painting in the skin editor: " + e);
				e.printStackTrace(System.out);
			}
		});
		pause(14);
		then(() -> log("SHOW Skin Editor: painted"));
		pause(16);
		then(() -> {
			try {
				press(editor, 9); // next view: Face
			} catch (Exception e) {
				problem("skin editor view: " + e);
			}
		});
		pause(14);
		then(() -> log("SHOW Skin Editor: face"));
		pause(16);
		then(() -> {
			try {
				press(editor, 1); // Save Skin
			} catch (Exception e) {
				problem("saving the skin: " + e);
			}
		});
		pause(10);
		then(() -> {
			expect("a new custom skin", EaglerProfile.customSkins.size() - skinsBefore, 1);
			expect("wearing it", EaglerProfile.presetSkinId == -1 && EaglerProfile.customSkinId == EaglerProfile.customSkins.size() - 1 ? 1 : 0, 1);
		});
		show("Wardrobe with Edit My Skin", () -> new net.aeroclient.gui.AeroWardrobeScreen(null));
		then(() -> {
			mc.displayGuiScreen(null);
			mc.gameSettings.thirdPersonView = 2; // look at yourself in the new skin
		});
		pause(30);
		then(() -> log("SHOW Your new skin"));
		pause(16);
		then(() -> mc.gameSettings.thirdPersonView = 0);
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}
}
