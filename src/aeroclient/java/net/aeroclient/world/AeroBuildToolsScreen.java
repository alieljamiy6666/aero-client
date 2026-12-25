package net.aeroclient.world;

import java.io.IOException;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.TextUtil;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;

/**
 * The Build Tools menu: set the corners to the block you were looking at, then fill, hollow, wall, clear or replace
 * the box; copy and paste; mirror what you build; undo. Only in your own worlds.
 */
public class AeroBuildToolsScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_C1 = 2, ID_C2 = 3, ID_COPY = 4, ID_PASTE = 5, ID_MIRROR = 6, ID_UNDO = 7,
			ID_ACTION = 10;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private BlockPos looked, pasteAt;
	private IBlockState lookedState;
	private String lookedName, message;
	private float panelX, panelY, panelW, panelH;

	public AeroBuildToolsScreen(GuiScreen parent) {
		this.parent = parent;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		RayTraceResult r = mc.objectMouseOver;
		if (mc.world != null && r != null && r.typeOfHit == RayTraceResult.Type.BLOCK) {
			this.looked = r.getBlockPos();
			this.lookedState = mc.world.getBlockState(this.looked);
			ItemStack s = this.lookedState.getBlock().getItem(mc.world, this.looked, this.lookedState);
			this.lookedName = s.func_190926_b() ? this.lookedState.getBlock().getLocalizedName() : s.getDisplayName();
			this.pasteAt = this.looked.offset(r.sideHit);
		} else if (mc.player != null) {
			this.pasteAt = new BlockPos(mc.player);
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(310, this.width - 12);
		this.panelH = Math.min(this.height - 8, 232);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int x = (int) this.panelX + 10, y = (int) this.panelY, w = (int) this.panelW - 20, cx = this.width / 2;
		this.buttonList.add(new GuiButton(ID_DONE, cx - 60, y + (int) this.panelH - 26, 120, 20, "Done"));
		if (BuildTools.whyNot() != null) {
			return;
		}
		int half = (w - 4) / 2;
		GuiButton c1 = new GuiButton(ID_C1, x, y + 62, half, 18, "Corner 1 = this block");
		GuiButton c2 = new GuiButton(ID_C2, x + half + 4, y + 62, half, 18, "Corner 2 = this block");
		c1.enabled = c2.enabled = this.looked != null;
		this.buttonList.add(c1);
		this.buttonList.add(c2);
		int third = (w - 8) / 3, ay = y + 98;
		for (int i = 0; i < BuildTools.ACTIONS.length; i++) {
			String label = BuildTools.ACTIONS[i];
			if (i == BuildTools.REPLACE) {
				label = this.lookedName == null ? "Replace" : "Replace " + trim(this.lookedName, 9);
			}
			GuiButton b = new GuiButton(ID_ACTION + i, x + (i % 3) * (third + 4), ay + (i / 3) * 22, third, 20, label);
			b.enabled = BuildTools.hasBox() && (i == BuildTools.CLEAR || BuildTools.held() != null)
					&& (i != BuildTools.REPLACE || this.lookedState != null);
			this.buttonList.add(b);
		}
		GuiButton u = new GuiButton(ID_UNDO, x + 2 * (third + 4), ay + 22, third, 20,
				BuildTools.canUndo() ? "Undo " + trim(BuildTools.undoName(), 6) : "Undo");
		u.enabled = BuildTools.canUndo();
		this.buttonList.add(u);
		int ry = ay + 52;
		GuiButton copy = new GuiButton(ID_COPY, x, ry, third, 20, "Copy");
		copy.enabled = BuildTools.hasBox();
		GuiButton paste = new GuiButton(ID_PASTE, x + third + 4, ry, third, 20, "Paste here");
		paste.enabled = BuildTools.hasCopy() && this.pasteAt != null;
		this.buttonList.add(copy);
		this.buttonList.add(paste);
		this.buttonList.add(new GuiButton(ID_MIRROR, x + 2 * (third + 4), ry, third, 20, mirrorLabel()));
	}

	private static String trim(String s, int n) {
		return s == null ? "" : s.length() <= n ? s : s.substring(0, n - 1) + ".";
	}

	private static String mirrorLabel() {
		return BuildTools.mirror == 0 ? "Mirror: Off" : BuildTools.mirror == 1 ? "Mirror: E-W" : "Mirror: N-S";
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		if (button.id == ID_C1 || button.id == ID_C2) {
			if (button.id == ID_C1) {
				BuildTools.corner1 = this.looked;
			} else {
				BuildTools.corner2 = this.looked;
			}
			this.message = BuildTools.hasBox() ? "Box: " + BuildTools.size() : "Now set the other corner.";
		} else if (button.id >= ID_ACTION && button.id < ID_ACTION + BuildTools.ACTIONS.length) {
			this.message = BuildTools.run(button.id - ID_ACTION, this.lookedState);
		} else if (button.id == ID_UNDO) {
			this.message = BuildTools.undo();
		} else if (button.id == ID_COPY) {
			this.message = BuildTools.copy();
		} else if (button.id == ID_PASTE) {
			this.message = BuildTools.paste(this.pasteAt);
		} else if (button.id == ID_MIRROR) {
			BuildTools.mirror = (BuildTools.mirror + 1) % 3;
			if (BuildTools.mirror == 1) {
				BuildTools.mirrorCenter = MathHelper.floor(this.mc.player.posX);
				this.message = "Blocks you place or break are copied to the other side (east and west of you).";
			} else if (BuildTools.mirror == 2) {
				BuildTools.mirrorCenter = MathHelper.floor(this.mc.player.posZ);
				this.message = "Blocks you place or break are copied to the other side (north and south of you).";
			} else {
				this.message = "Mirror is off.";
			}
		}
		initGui();
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		this.fontRendererObj.drawStringWithShadow("Build Tools", x + 10, y + 9, Theme.accentLight);
		String no = BuildTools.whyNot();
		if (no != null) {
			TextUtil.drawCentered(this.fontRendererObj, no, this.width / 2.0F, y + 60, Theme.text);
			TextUtil.drawCentered(this.fontRendererObj, "(singleplayer, or a world you host)", this.width / 2.0F, y + 72, Theme.textFaded);
			super.drawScreen(mouseX, mouseY, partialTicks);
			return;
		}
		int lx = (int) x + 10;
		String held = BuildTools.heldName();
		TextUtil.drawTrimmed(this.fontRendererObj, "Looking at: " + (this.lookedName == null ? "nothing" : this.lookedName), lx, y + 26,
				(int) w - 20, Theme.text);
		TextUtil.drawTrimmed(this.fontRendererObj, "Building with: " + (held == null ? "hold a block" : held), lx, y + 37,
				(int) w - 20, held == null ? 0xFFF2B35B : Theme.text);
		String box = BuildTools.hasBox() ? "Box: " + BuildTools.size()
				: "Corners: " + (BuildTools.corner1 == null ? "-" : "1 set") + ", " + (BuildTools.corner2 == null ? "-" : "2 set")
						+ "   ( [ and ] set them too )";
		TextUtil.drawTrimmed(this.fontRendererObj, box, lx, y + 49, (int) w - 20,
				BuildTools.hasBox() && BuildTools.volume() > BuildTools.MAX ? 0xFFF26B5B : Theme.textFaded);
		this.fontRendererObj.drawString("Change the box", lx, (int) y + 87, Theme.textFaded);
		String text = this.message != null ? this.message : "Only in your own worlds. Undo puts the blocks back (not what was in chests).";
		java.util.List<String> lines = this.fontRendererObj.listFormattedStringToWidth(text, (int) w - 24);
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			TextUtil.drawCentered(this.fontRendererObj, lines.get(i), this.width / 2.0F, y + 178 + i * 10,
					this.message != null ? Theme.accentLight : Theme.textFaded);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
