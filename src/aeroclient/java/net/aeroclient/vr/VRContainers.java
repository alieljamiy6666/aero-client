package net.aeroclient.vr;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.internal.PlatformOpenGL;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockEnchantmentTable;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.BlockShulkerBox;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.ContainerEnchantment;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.ContainerShulkerBox;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

/**
 * VR: chests, crafting tables, furnaces and enchanting tables open in the world instead of on a screen (like
 * ImmersiveMC; our own code), and your backpack (reach over your shoulder) floats above your other hand.
 * <p>
 * Chests show their items floating over the chest, a crafting table its 3x3 grid on its top, a furnace its slots on
 * its front, an enchanting table its three choices above the book. Touch a slot (or point at it) and pull the
 * trigger: a slot with something in it gives it to you; an empty slot takes what's in your hand (one at a time on a
 * crafting grid). The result of a craft goes to your hand or inventory. Walk away, or touch the X, to close it.
 * <p>
 * Fair play: it's the same container the normal screen would use, with the same clicks a mouse would make (the
 * server sees exactly that).
 */
public final class VRContainers {

	private static final int CHEST = 0, TABLE = 1, FURNACE = 2, ENCHANT = 3, BACKPACK = 4;
	private static final int K_SLOT = 0, K_RESULT = 1, K_BUTTON = 2, K_CLOSE = 3;

	/** One thing you can touch on a panel: a slot, a result, an enchanting choice, or the X. */
	private static final class Cell {
		final float x, y, w, h;
		final int kind, index; // (slot number in the container, or enchanting choice 0..2)
		final boolean placeOne;

		Cell(float x, float y, float w, float h, int kind, int index, boolean placeOne) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			this.kind = kind;
			this.index = index;
			this.placeOne = placeOne;
		}
	}

	/** A flat picture in the world (or on your hand): middle, right/up/toward-you directions, size. */
	private static final class Panel {
		final double[] c = new double[3], r = new double[3], u = new double[3], n = new double[3];
		double w, h;
		float unitsW, unitsH;
		final List<Cell> cells = new ArrayList<>();
		int hovered = -1;
		boolean touching;
		final VRBuffer buffer = new VRBuffer();
		boolean shown;
	}

	private static final Panel world = new Panel(), pack = new Panel();
	private static Container container;
	private static int type = -1;
	private static BlockPos at;
	private static boolean backpackOpen;
	private static boolean triggerTaken;
	private static final boolean[] onPanel = new boolean[2];
	/** Self-test: how many panel actions there were, and the last one. */
	public static int actions;
	public static String lastAction = "";
	public static String testLog = "";

	private VRContainers() {
	}

	// ---------------- opening and closing ----------------

	/**
	 * Called when the game is about to show a screen: a chest, crafting table, furnace or enchanting table you just
	 * opened in VR opens in the world instead (true: don't show the screen). Server menus that look like chests (not a
	 * real block you touched) still open as screens.
	 */
	public static boolean takeOver(Minecraft mc, GuiScreen s) {
		if (container != null && s instanceof GuiContainer) {
			// another container: the inventory you opened closes this one (telling the server); one the server opened
			// has already replaced it there
			close(mc, s instanceof net.minecraft.client.gui.inventory.GuiInventory);
		}
		if (!VR.on() || !VRModule.handContainers() || mc.player == null || mc.world == null || mc.currentScreen != null
				|| !(s instanceof GuiContainer)) {
			return false;
		}
		Container c = ((GuiContainer) s).inventorySlots;
		int t = c instanceof ContainerChest || c instanceof ContainerShulkerBox ? CHEST
				: c instanceof ContainerWorkbench ? TABLE
						: c instanceof ContainerFurnace ? FURNACE : c instanceof ContainerEnchantment ? ENCHANT : -1;
		if (t < 0) {
			return false;
		}
		BlockPos bp = null;
		if (VRHands.openedPos != null && System.currentTimeMillis() - VRHands.openedAt < 2500L) {
			bp = VRHands.openedPos;
		} else if (mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK) {
			bp = mc.objectMouseOver.getBlockPos();
		}
		if (bp == null || !matches(mc.world.getBlockState(bp).getBlock(), t)
				|| mc.player.getDistanceSq(bp.getX() + 0.5D, bp.getY() + 0.5D, bp.getZ() + 0.5D) > 49.0D) {
			testLog = "not taken: " + s.getClass().getSimpleName() + " at " + bp;
			return false;
		}
		testLog = "taken: " + s.getClass().getSimpleName() + " at " + bp;
		mc.player.openContainer = c; // (what the screen would have done; the game then sets its window id)
		container = c;
		type = t;
		at = VRHands.copy(bp);
		VRHands.openedPos = null;
		layout(world, t, c);
		return true;
	}

	private static boolean matches(Block b, int t) {
		switch (t) {
		case CHEST:
			return b instanceof BlockChest || b instanceof BlockEnderChest || b instanceof BlockShulkerBox;
		case TABLE:
			return b instanceof BlockWorkbench;
		case FURNACE:
			return b instanceof BlockFurnace;
		case ENCHANT:
			return b instanceof BlockEnchantmentTable;
		default:
			return false;
		}
	}

	/** Closes the container in the world (telling the server, like closing its screen). */
	static void close(Minecraft mc, boolean tellServer) {
		if (container != null && mc.player != null) {
			Container c = container;
			container = null;
			if (tellServer && mc.player.openContainer == c) {
				c.onContainerClosed(mc.player);
				mc.player.closeScreen();
			}
		}
		container = null;
		type = -1;
		world.shown = false;
	}

	static void toggleBackpack(Minecraft mc) {
		backpackOpen = !backpackOpen;
		if (backpackOpen) {
			layout(pack, BACKPACK, mc.player.inventoryContainer);
		}
	}

	/** True while the backpack is open (the hotbar above your hand steps aside for it). */
	static boolean backpackOpen() {
		return backpackOpen && VR.on();
	}

	static void stop(Minecraft mc) {
		if (container != null) {
			close(mc, true);
		}
		backpackOpen = false;
		world.buffer.destroy();
		pack.buffer.destroy();
	}

	// ---------------- layouts (GUI units) ----------------

	private static void layout(Panel p, int t, Container c) {
		p.cells.clear();
		switch (t) {
		case CHEST: {
			int rows = Math.max(1, (c.inventorySlots.size() - 36) / 9);
			for (int i = 0; i < rows * 9; i++) {
				p.cells.add(new Cell(4 + (i % 9) * 18, 14 + (i / 9) * 18, 18, 18, K_SLOT, i, false));
			}
			p.unitsW = 170;
			p.unitsH = 18 + rows * 18;
			p.w = 0.95D;
			break;
		}
		case TABLE:
			for (int i = 0; i < 9; i++) {
				p.cells.add(new Cell(4 + (i % 3) * 18, 14 + (i / 3) * 18, 18, 18, K_SLOT, 1 + i, true));
			}
			p.cells.add(new Cell(84, 32, 22, 22, K_RESULT, 0, false));
			p.unitsW = 112;
			p.unitsH = 72;
			p.w = 0.8D;
			break;
		case FURNACE:
			p.cells.add(new Cell(6, 14, 18, 18, K_SLOT, 0, false));
			p.cells.add(new Cell(6, 50, 18, 18, K_SLOT, 1, false));
			p.cells.add(new Cell(62, 30, 22, 22, K_SLOT, 2, false));
			p.unitsW = 92;
			p.unitsH = 72;
			p.w = 0.62D;
			break;
		case ENCHANT:
			p.cells.add(new Cell(4, 14, 18, 18, K_SLOT, 0, false));
			p.cells.add(new Cell(4, 36, 18, 18, K_SLOT, 1, false));
			for (int i = 0; i < 3; i++) {
				p.cells.add(new Cell(28, 14 + i * 19, 130, 18, K_BUTTON, i, false));
			}
			p.unitsW = 162;
			p.unitsH = 74;
			p.w = 0.85D;
			break;
		default: // the backpack: your inventory (3 rows), and 2x2 crafting
			for (int i = 0; i < 27; i++) {
				p.cells.add(new Cell(4 + (i % 9) * 18, 14 + (i / 9) * 18, 18, 18, K_SLOT, 9 + i, false));
			}
			for (int i = 0; i < 4; i++) {
				p.cells.add(new Cell(174 + (i % 2) * 18, 14 + (i / 2) * 18, 18, 18, K_SLOT, 1 + i, true));
			}
			p.cells.add(new Cell(216, 21, 22, 22, K_RESULT, 0, false));
			p.unitsW = 242;
			p.unitsH = 72;
			p.w = 0.5D;
			break;
		}
		if (t != BACKPACK) {
			p.cells.add(new Cell(p.unitsW - 12, 2, 10, 10, K_CLOSE, 0, false));
		}
		p.h = p.w * p.unitsH / p.unitsW;
	}

	// ---------------- every frame ----------------

	/**
	 * Works out where the panels are and what your hands touch or point at; the trigger on a slot uses it. Returns
	 * nothing: see {@link #triggerTaken()} for whether the trigger was used here (so it doesn't also attack).
	 */
	static void frame(Minecraft mc, float pt, int m, int o, boolean[] triggerPressed) {
		triggerTaken = false;
		EntityPlayerSP p = mc.player;
		if (p == null) {
			return;
		}
		if (container != null && (p.openContainer != container || at == null
				|| p.getDistanceSq(at.getX() + 0.5D, at.getY() + 0.5D, at.getZ() + 0.5D) > 30.0D
				|| !matches(mc.world.getBlockState(at).getBlock(), type))) {
			testLog += "; closed: open " + (p.openContainer == container) + " at " + at + " block "
					+ (at == null ? "-" : mc.world.getBlockState(at).getBlock().toString());
			close(mc, p.openContainer == container); // (the server closed it, you walked away, or it's gone)
		}
		double[] feet = new double[3];
		VR.feet(mc, pt, feet);
		world.shown = container != null && placeWorld(mc, feet, pt);
		pack.shown = backpackOpen() && placePack(o);
		for (Panel panel : new Panel[] { world, pack }) {
			panel.hovered = -1;
			panel.touching = false;
		}
		onPanel[0] = onPanel[1] = false;
		// what each hand touches, then what the main hand points at
		for (int h = 0; h < 2; h++) {
			int c = VR.HAND0 + h * VR.HAND_STRIDE;
			if (VR.d[c] < 0.5F) {
				continue;
			}
			double[] g = new double[3], f = new double[3];
			VR.offsetAt(c + VR.H_GRIP, g);
			VR.directionAt(c + VR.H_GRIP + 3, 0, 0, -1, f);
			double[] front = { g[0] + f[0] * 0.05D, g[1] + f[1] * 0.05D, g[2] + f[2] * 0.05D };
			for (Panel panel : new Panel[] { world, pack }) {
				if (!panel.shown || (panel == pack && h == o)) {
					continue;
				}
				int cell = touch(panel, front);
				if (cell >= 0) {
					panel.hovered = cell;
					panel.touching = true;
					onPanel[h] = true;
					if (triggerPressed[h]) {
						act(mc, panel, panel.cells.get(cell));
						triggerTaken = true;
						VRInput.buzz(h, 0.4F, 30);
					}
				}
			}
		}
		if (!triggerTaken) {
			double[] origin = new double[3], dir = new double[3];
			int c = VR.HAND0 + m * VR.HAND_STRIDE;
			if (VR.d[c] > 0.5F) {
				VR.offsetAt(c + VR.H_AIM, origin);
				VR.directionAt(c + VR.H_AIM + 3, 0, 0, -1, dir);
				for (Panel panel : new Panel[] { pack, world }) {
					if (!panel.shown || panel.touching) {
						continue;
					}
					int cell = point(panel, origin, dir);
					if (cell >= 0) {
						panel.hovered = cell;
						onPanel[m] = true;
						if (triggerPressed[m]) {
							act(mc, panel, panel.cells.get(cell));
							triggerTaken = true;
							VRInput.buzz(m, 0.4F, 30);
						}
						break;
					}
				}
			}
		}
	}

	/** True if the trigger was used on a panel this frame (not an attack). */
	static boolean triggerTaken() {
		return triggerTaken;
	}

	/** True while this hand touches (or, the main hand, points at) a panel: its trigger is for the panel. */
	static boolean onPanel(int h) {
		return onPanel[h];
	}

	// ---------------- where the panels go ----------------

	private static boolean placeWorld(Minecraft mc, double[] feet, float pt) {
		Panel p = world;
		double bx = at.getX() + 0.5D - feet[0], by = at.getY() - feet[1], bz = at.getZ() + 0.5D - feet[2];
		// (toward you, level)
		double[] head = new double[3];
		VR.offsetAt(VR.HEAD, head);
		double tx = head[0] - bx, tz = head[2] - bz, tl = Math.hypot(tx, tz);
		if (tl < 1e-4D) {
			tx = 0;
			tz = 1;
			tl = 1;
		}
		tx /= tl;
		tz /= tl;
		if (type == CHEST) {
			// a double chest: in the middle of both halves
			IBlockState st = mc.world.getBlockState(at);
			for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
				if (mc.world.getBlockState(at.offset(f)).getBlock() == st.getBlock() && st.getBlock() instanceof BlockChest) {
					bx += f.getFrontOffsetX() * 0.5D;
					bz += f.getFrontOffsetZ() * 0.5D;
					break;
				}
			}
			// floating over the open lid, tilted back so you look down into it
			tilted(p, bx + tx * 0.1D, by + 1.35D, bz + tz * 0.1D, tx, tz, 40.0D);
		} else if (type == TABLE) {
			tilted(p, bx, by + 1.02D, bz, tx, tz, 90.0D); // (lying on the table top, reading from your side)
		} else if (type == FURNACE) {
			IBlockState st = mc.world.getBlockState(at);
			EnumFacing f = st.getBlock() instanceof BlockFurnace ? st.getValue(BlockFurnace.FACING) : EnumFacing.NORTH;
			tilted(p, bx + f.getFrontOffsetX() * 0.53D, by + 0.5D, bz + f.getFrontOffsetZ() * 0.53D, f.getFrontOffsetX(),
					f.getFrontOffsetZ(), 0.0D); // (on its front)
		} else {
			tilted(p, bx, by + 1.45D, bz, tx, tz, 15.0D); // (above the book)
		}
		return true;
	}

	/**
	 * A panel facing (tx, tz) horizontally, tilted back by `tilt` degrees (0 = standing up, 90 = lying flat, its top
	 * away from you).
	 */
	private static void tilted(Panel p, double x, double y, double z, double tx, double tz, double tilt) {
		double a = Math.toRadians(tilt), ca = Math.cos(a), sa = Math.sin(a);
		p.c[0] = x;
		p.c[1] = y;
		p.c[2] = z;
		// right: as you look at it (toward -t), your right
		p.r[0] = tz;
		p.r[1] = 0;
		p.r[2] = -tx;
		// toward you, tilted up
		p.n[0] = tx * ca;
		p.n[1] = sa;
		p.n[2] = tz * ca;
		// up: n x r... (the far edge)
		p.u[0] = -tx * sa;
		p.u[1] = ca;
		p.u[2] = -tz * sa;
	}

	/** The backpack above your other hand (where the hotbar is), a little bigger. */
	private static boolean placePack(int o) {
		int c = VR.HAND0 + o * VR.HAND_STRIDE;
		if (VR.d[c] < 0.5F) {
			return false;
		}
		Panel p = pack;
		double[] g = new double[3], pos = new double[3];
		float[] q = new float[4];
		VR.offsetAt(c + VR.H_GRIP, pos);
		VR.worldQuat(c + VR.H_GRIP + 3, q);
		VRDraw.hotbarToGrip(0.0D, 0.03D, g); // (where the hotbar is: it steps aside while the backpack is open)
		VR.rotate(q[0], q[1], q[2], q[3], g[0], g[1], g[2], p.c);
		for (int i = 0; i < 3; i++) {
			p.c[i] += pos[i];
		}
		double s = Math.sin(Math.toRadians(VRDraw.HOTBAR_TILT)), k = Math.cos(Math.toRadians(VRDraw.HOTBAR_TILT));
		VR.rotate(q[0], q[1], q[2], q[3], 1, 0, 0, p.r);
		VR.rotate(q[0], q[1], q[2], q[3], 0, s, -k, p.u);
		VR.rotate(q[0], q[1], q[2], q[3], 0, k, s, p.n);
		return true;
	}

	// ---------------- touching and pointing ----------------

	private static int cellAt(Panel p, double a, double b) {
		float x = (float) ((a / p.w + 0.5D) * p.unitsW), y = (float) ((0.5D - b / p.h) * p.unitsH);
		for (int i = 0; i < p.cells.size(); i++) {
			Cell c = p.cells.get(i);
			if (x >= c.x && x < c.x + c.w && y >= c.y && y < c.y + c.h) {
				return i;
			}
		}
		return -1;
	}

	private static int touch(Panel p, double[] pt) {
		double dx = pt[0] - p.c[0], dy = pt[1] - p.c[1], dz = pt[2] - p.c[2];
		double nd = dx * p.n[0] + dy * p.n[1] + dz * p.n[2];
		if (nd < -0.06D * VR.scale || nd > 0.08D * VR.scale) {
			return -1;
		}
		return cellAt(p, dx * p.r[0] + dy * p.r[1] + dz * p.r[2], dx * p.u[0] + dy * p.u[1] + dz * p.u[2]);
	}

	private static int point(Panel p, double[] o, double[] d) {
		double den = d[0] * p.n[0] + d[1] * p.n[1] + d[2] * p.n[2];
		if (Math.abs(den) < 1e-5D) {
			return -1;
		}
		double t = ((p.c[0] - o[0]) * p.n[0] + (p.c[1] - o[1]) * p.n[1] + (p.c[2] - o[2]) * p.n[2]) / den;
		if (t < 0.0D || t > 4.0D * VR.scale) {
			return -1;
		}
		double dx = o[0] + d[0] * t - p.c[0], dy = o[1] + d[1] * t - p.c[1], dz = o[2] + d[2] * t - p.c[2];
		return cellAt(p, dx * p.r[0] + dy * p.r[1] + dz * p.r[2], dx * p.u[0] + dy * p.u[1] + dz * p.u[2]);
	}

	// ---------------- what the trigger does ----------------

	private static void act(Minecraft mc, Panel panel, Cell cell) {
		EntityPlayerSP p = mc.player;
		Container c = panel == pack ? p.openContainer : container;
		if (c == null) {
			return;
		}
		int win = c.windowId;
		actions++;
		if (cell.kind == K_CLOSE) {
			lastAction = "close";
			close(mc, true);
			return;
		}
		if (cell.kind == K_BUTTON) {
			ContainerEnchantment ce = (ContainerEnchantment) c;
			int i = cell.index;
			if (ce.enchantLevels[i] > 0 && ce.enchantItem(p, i)) {
				mc.playerController.sendEnchantPacket(win, i);
				lastAction = "enchant " + i;
			}
			return;
		}
		int slotNumber = cell.index;
		if (panel == pack) {
			if (cell.kind == K_SLOT && cell.index >= 9) {
				Slot inv = c.getSlotFromInventory(p.inventory, cell.index); // (your inventory, in whatever is open)
				if (inv == null) {
					return;
				}
				slotNumber = inv.slotNumber;
			} else if (c != p.inventoryContainer) {
				return; // (the backpack's crafting only while nothing else is open)
			}
		}
		if (slotNumber < 0 || slotNumber >= c.inventorySlots.size()) {
			return;
		}
		Slot s = c.getSlot(slotNumber);
		Slot hot = c.getSlotFromInventory(p.inventory, p.inventory.currentItem);
		ItemStack held = p.inventory.getCurrentItem();
		if (cell.kind == K_RESULT) {
			if (!s.getHasStack()) {
				return;
			}
			mc.playerController.windowClick(win, slotNumber, 0, ClickType.PICKUP, p); // one craft on the cursor
			putAway(mc, c, hot);
			lastAction = "craft";
			return;
		}
		if (s.getHasStack()) {
			if (panel == pack && cell.index >= 9) {
				// from your backpack into your hand (what you held goes where it was)
				mc.playerController.windowClick(win, slotNumber, p.inventory.currentItem, ClickType.SWAP, p);
				lastAction = "swap " + cell.index;
			} else {
				mc.playerController.windowClick(win, slotNumber, 0, ClickType.QUICK_MOVE, p); // to your inventory
				lastAction = "take " + slotNumber;
			}
			return;
		}
		if (held.func_190926_b() || hot == null) {
			return;
		}
		if (panel == pack && cell.index >= 9) {
			mc.playerController.windowClick(win, slotNumber, p.inventory.currentItem, ClickType.SWAP, p); // (into the bag)
			lastAction = "stash " + cell.index;
			return;
		}
		mc.playerController.windowClick(win, hot.slotNumber, 0, ClickType.PICKUP, p); // what you hold, to the cursor
		mc.playerController.windowClick(win, slotNumber, cell.placeOne ? 1 : 0, ClickType.PICKUP, p); // (one, on a grid)
		if (!p.inventory.getItemStack().func_190926_b()) {
			mc.playerController.windowClick(win, hot.slotNumber, 0, ClickType.PICKUP, p); // the rest back in your hand
		}
		putAway(mc, c, hot);
		lastAction = "put " + slotNumber;
	}

	/** Whatever is on the cursor goes to your hand (if it fits) or anywhere in your inventory. */
	private static void putAway(Minecraft mc, Container c, Slot hot) {
		EntityPlayerSP p = mc.player;
		ItemStack cur = p.inventory.getItemStack();
		if (cur.func_190926_b()) {
			return;
		}
		if (hot != null && fits(hot.getStack(), cur)) {
			mc.playerController.windowClick(c.windowId, hot.slotNumber, 0, ClickType.PICKUP, p);
			if (p.inventory.getItemStack().func_190926_b()) {
				return;
			}
		}
		for (int i = 0; i < 36; i++) { // (your hotbar first, then the rest of your inventory)
			Slot s = c.getSlotFromInventory(p.inventory, i);
			if (s != null && fits(s.getStack(), p.inventory.getItemStack())) {
				mc.playerController.windowClick(c.windowId, s.slotNumber, 0, ClickType.PICKUP, p);
				if (p.inventory.getItemStack().func_190926_b()) {
					return;
				}
			}
		}
	}

	private static boolean fits(ItemStack in, ItemStack add) {
		return in.func_190926_b() || ItemStack.areItemsEqual(in, add) && ItemStack.areItemStackTagsEqual(in, add)
				&& in.func_190916_E() < in.getMaxStackSize();
	}

	// ---------------- drawing ----------------

	/** Draws the panels' pictures (every other frame, like the HUD). */
	static void drawBuffers(Minecraft mc) {
		for (Panel panel : new Panel[] { world, pack }) {
			if (!panel.shown) {
				continue;
			}
			panel.buffer.begin(mc.displayWidth, mc.displayHeight);
			PlatformOpenGL._wglSetDefaultFramebuffer(panel.buffer.framebuffer);
			try {
				GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
				GlStateManager.colorMask(true, true, true, true);
				GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
				GlStateManager.clear(RealOpenGLEnums.GL_COLOR_BUFFER_BIT | RealOpenGLEnums.GL_DEPTH_BUFFER_BIT);
				GlStateManager.enableTexture2D();
				mc.entityRenderer.setupOverlayRendering();
				GlStateManager.enableOverlayFramebufferBlending();
				try {
					drawPanel(mc, panel, panel == pack ? BACKPACK : type, panel == pack ? mc.player.openContainer : container);
				} finally {
					GlStateManager.disableOverlayFramebufferBlending();
				}
			} finally {
				PlatformOpenGL._wglSetDefaultFramebuffer(null);
			}
		}
	}

	private static String title(int t) {
		switch (t) {
		case CHEST:
			return "Chest";
		case TABLE:
			return "Crafting";
		case FURNACE:
			return "Furnace";
		case ENCHANT:
			return "Enchanting";
		default:
			return "Backpack";
		}
	}

	private static void drawPanel(Minecraft mc, Panel p, int t, Container c) {
		FontRenderer fr = mc.fontRendererObj;
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
		RenderUtil.roundedRect(0, 0, p.unitsW, p.unitsH, 5, 0xD00B1220);
		RenderUtil.roundedOutline(0, 0, p.unitsW, p.unitsH, 5, 1.0F, Theme.withAlpha(Theme.accent, 0.9F));
		fr.drawStringWithShadow(title(t), 5, 3, Theme.accentLight);
		if (c == null) {
			return;
		}
		EntityPlayerSP pl = mc.player;
		// the furnace's flame and arrow, the crafting arrow
		if (t == FURNACE && c.inventorySlots.size() > 0) {
			net.minecraft.inventory.IInventory inv = c.getSlot(0).inventory;
			int burn = inv.getField(0), burnMax = Math.max(1, inv.getField(1)), cook = inv.getField(2),
					cookMax = Math.max(1, inv.getField(3));
			float fire = burn > 0 ? Math.min(1.0F, burn / (float) burnMax) : 0.0F;
			RenderUtil.rect(8, 34 + 14 * (1 - fire), 22, 48, burn > 0 ? 0xFFFF8A1F : 0x40FFFFFF);
			float cooked = cook / (float) cookMax;
			RenderUtil.rect(30, 39, 58, 43, 0x40FFFFFF);
			RenderUtil.rect(30, 39, 30 + 28 * cooked, 43, Theme.accent);
		} else if (t == TABLE || t == BACKPACK) {
			float ax = t == TABLE ? 62 : 204, ay = t == TABLE ? 41 : 30;
			RenderUtil.rect(ax, ay, ax + 14, ay + 3, 0x80FFFFFF);
		}
		RenderHelper.enableGUIStandardItemLighting();
		for (int i = 0; i < p.cells.size(); i++) {
			Cell cell = p.cells.get(i);
			boolean hover = i == p.hovered;
			if (cell.kind == K_CLOSE) {
				RenderUtil.rect(cell.x, cell.y, cell.x + cell.w, cell.y + cell.h, hover ? 0xC0F87171 : 0x60FFFFFF);
				RenderHelper.disableStandardItemLighting();
				fr.drawString("x", (int) cell.x + 3, (int) cell.y + 1, 0xFFFFFFFF);
				RenderHelper.enableGUIStandardItemLighting();
				continue;
			}
			if (cell.kind == K_BUTTON) {
				drawChoice(mc, (ContainerEnchantment) c, cell, hover);
				RenderHelper.enableGUIStandardItemLighting();
				continue;
			}
			int slotNumber = cell.index;
			if (t == BACKPACK && cell.index >= 9) {
				Slot inv = c.getSlotFromInventory(pl.inventory, cell.index);
				slotNumber = inv == null ? -1 : inv.slotNumber;
			} else if (t == BACKPACK && c != pl.inventoryContainer) {
				slotNumber = -1;
			}
			RenderHelper.disableStandardItemLighting();
			RenderUtil.rect(cell.x + 1, cell.y + 1, cell.x + cell.w - 1, cell.y + cell.h - 1, hover ? 0x90FFFFFF : 0x50000000);
			if (cell.kind == K_RESULT) {
				RenderUtil.roundedOutline(cell.x, cell.y, cell.w, cell.h, 2, 1.0F, Theme.accent);
			}
			RenderHelper.enableGUIStandardItemLighting();
			if (slotNumber >= 0 && slotNumber < c.inventorySlots.size()) {
				ItemStack s = c.getSlot(slotNumber).getStack();
				if (!s.func_190926_b()) {
					int ix = (int) (cell.x + (cell.w - 16) / 2), iy = (int) (cell.y + (cell.h - 16) / 2);
					mc.getRenderItem().renderItemAndEffectIntoGUI(pl, s, ix, iy);
					mc.getRenderItem().renderItemOverlays(fr, s, ix, iy);
				}
			}
		}
		RenderHelper.disableStandardItemLighting();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** One of the enchanting table's three choices: its cost and the hint of what you'll get. */
	private static void drawChoice(Minecraft mc, ContainerEnchantment ce, Cell cell, boolean hover) {
		RenderHelper.disableStandardItemLighting();
		FontRenderer fr = mc.fontRendererObj;
		int i = cell.index, level = ce.enchantLevels[i];
		EntityPlayerSP p = mc.player;
		int lapis = ce.getLapisAmount();
		boolean can = level > 0 && (p.capabilities.isCreativeMode || p.experienceLevel >= level && lapis >= i + 1);
		RenderUtil.rect(cell.x, cell.y, cell.x + cell.w, cell.y + cell.h, level <= 0 ? 0x30FFFFFF : hover && can ? 0xA038BDF8 : 0x60000000);
		if (level <= 0) {
			return;
		}
		String hint = "";
		Enchantment e = Enchantment.getEnchantmentByID(ce.enchantClue[i]);
		if (e != null) {
			hint = e.getTranslatedName(ce.worldClue[i]) + "...?";
		}
		fr.drawStringWithShadow(level + "", (int) cell.x + 3, (int) cell.y + 5, can ? 0xFF80FF20 : 0xFF407F10);
		fr.drawStringWithShadow(fr.trimStringToWidth(hint, (int) cell.w - 24), (int) cell.x + 20, (int) cell.y + 5,
				can ? 0xFFFFFFFF : 0xFF8B949E);
	}

	/** Puts the panels in the world (after the world is drawn, like the hotbar). */
	static void draw(Minecraft mc) {
		for (Panel panel : new Panel[] { world, pack }) {
			if (!panel.shown || panel.buffer.color < 0) {
				continue;
			}
			int sw = mc.scaledResolution.getScaledWidth(), sh = mc.scaledResolution.getScaledHeight();
			double u0 = 0.0D, u1 = panel.unitsW / sw, v0 = 1.0D - panel.unitsH / sh, v1 = 1.0D;
			double hw = panel.w * 0.5D, hh = panel.h * 0.5D;
			double[] c = panel.c, r = panel.r, u = panel.u;
			Tessellator t = Tessellator.getInstance();
			WorldRenderer w = t.getWorldRenderer();
			GlStateManager.disableCull();
			GlStateManager.enableTexture2D();
			GlStateManager.bindTexture(panel.buffer.color);
			GlStateManager.blendFunc(RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			w.begin(7, DefaultVertexFormats.POSITION_TEX);
			w.pos(c[0] - r[0] * hw + u[0] * hh, c[1] - r[1] * hw + u[1] * hh, c[2] - r[2] * hw + u[2] * hh).tex(u0, v1).endVertex();
			w.pos(c[0] - r[0] * hw - u[0] * hh, c[1] - r[1] * hw - u[1] * hh, c[2] - r[2] * hw - u[2] * hh).tex(u0, v0).endVertex();
			w.pos(c[0] + r[0] * hw - u[0] * hh, c[1] + r[1] * hw - u[1] * hh, c[2] + r[2] * hw - u[2] * hh).tex(u1, v0).endVertex();
			w.pos(c[0] + r[0] * hw + u[0] * hh, c[1] + r[1] * hw + u[1] * hh, c[2] + r[2] * hw + u[2] * hh).tex(u1, v1).endVertex();
			t.draw();
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		}
	}

	/** True if anything is shown (so VR draws its pictures). */
	static boolean anyShown() {
		return world.shown || pack.shown;
	}

	/** Self-test: the world point of a slot's middle on the open container (or backpack), or null. */
	public static double[] testCellSpot(boolean backpack, int index, int kind) {
		Panel p = backpack ? pack : world;
		if (!p.shown) {
			return null;
		}
		for (Cell cell : p.cells) {
			if (cell.index == index && cell.kind == kind) {
				double a = ((cell.x + cell.w / 2) / p.unitsW - 0.5D) * p.w, b = (0.5D - (cell.y + cell.h / 2) / p.unitsH) * p.h;
				double[] feet = new double[3];
				VR.feet(Minecraft.getMinecraft(), 1.0F, feet);
				return new double[] { feet[0] + p.c[0] + p.r[0] * a + p.u[0] * b, feet[1] + p.c[1] + p.r[1] * a + p.u[1] * b,
						feet[2] + p.c[2] + p.r[2] * a + p.u[2] * b };
			}
		}
		return null;
	}

	/** Self-test: what's open in the world (-1 nothing, 0 chest, 1 crafting table, 2 furnace, 3 enchanting). */
	public static int testOpenType() {
		return container == null ? -1 : type;
	}

	/** Self-test: what the hands touch or point at on the panels right now. */
	public static String testHover() {
		return "world " + world.shown + " hovered " + world.hovered + " touching " + world.touching + ", pack " + pack.shown
				+ " hovered " + pack.hovered + " touching " + pack.touching + ", on panel " + onPanel[0] + "/" + onPanel[1];
	}

	public static boolean testBackpackShown() {
		return pack.shown;
	}

	public static final int TEST_SLOT = K_SLOT, TEST_RESULT = K_RESULT, TEST_BUTTON = K_BUTTON, TEST_CLOSE = K_CLOSE;
}
