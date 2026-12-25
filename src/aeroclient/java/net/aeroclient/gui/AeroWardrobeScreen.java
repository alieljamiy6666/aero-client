package net.aeroclient.gui;

import java.io.IOException;

import net.aeroclient.module.cosmetics.CompanionPetModule;
import net.aeroclient.module.cosmetics.HatsModule;
import net.aeroclient.module.cosmetics.NameColorModule;
import net.aeroclient.module.cosmetics.TrailsModule;
import net.aeroclient.module.cosmetics.WingsModule;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;

/**
 * The Wardrobe: try on hats, wings, a pet, a trail and a name color, with a
 * preview of your player that turns to follow the mouse. Capes have their own
 * gallery, one click away. Everything here is only seen by you (capes can be
 * shared, see the Capes gallery).
 */
public class AeroWardrobeScreen extends GuiScreen {

	private static final String[] TABS = { "Hats", "Wings", "Pets", "Trails", "Name", "Capes" };
	private static final int ID_DONE = 1, ID_CAPES = 2, ID_SKIN = 3, TAB_H = 16, OPT_H = 20;

	private static int tab;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private float panelX, panelY, panelW, panelH, listX, listW;

	public AeroWardrobeScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(440, this.width - 16);
		this.panelH = Math.min(250, this.height - 40);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 26) / 2.0F);
		this.listX = this.panelX + 150;
		this.listW = this.panelW - 160;
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 - 100, (int) (this.panelY + this.panelH) + 6, 200, 20, "Done"));
		this.buttonList.add(new GuiButton(ID_SKIN, (int) (this.panelX + this.panelW) - 84, (int) this.panelY + 5, 76, 18, "Edit My Skin"));
		if (tab == 5) {
			this.buttonList.add(new GuiButton(ID_CAPES, (int) (this.listX + this.listW / 2) - 70, (int) this.panelY + 80, 140, 20,
					"Open the Cape Gallery"));
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) { // Escape goes back to where you came from (like Done), not out to the game
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_CAPES) {
			this.mc.displayGuiScreen(new AeroCosmeticsScreen(this));
		} else if (button.id == ID_SKIN) {
			this.mc.displayGuiScreen(new AeroSkinEditorScreen(this)); // 3.6.0: paint your own skin
		}
	}

	/** The options on a tab ("None" first), and which is on now. */
	private static String[] options(int t) {
		switch (t) {
		case 0: { // event hats: once unlocked, or while their event is on (locked until its challenges are done)
			java.util.List<String> hats = new java.util.ArrayList<>();
			net.aeroclient.challenges.SeasonalEvent ev = net.aeroclient.challenges.SeasonalEvent.current();
			for (String h : HatsModule.HATS) {
				if (!net.aeroclient.challenges.SeasonalEvent.isReward(h) || net.aeroclient.challenges.Challenges.unlocked(h)
						|| (ev != null && ev.reward.equals(h))) {
					hats.add(h);
				}
			}
			return withNone(hats.toArray(new String[0]));
		}
		case 1:
			return withNone(WingsModule.WINGS);
		case 2:
			return withNone(CompanionPetModule.PETS);
		case 3:
			return withNone(TrailsModule.TRAILS);
		case 4:
			return withNone(NameColorModule.COLORS);
		default:
			return new String[0];
		}
	}

	private static String[] withNone(String[] list) {
		String[] out = new String[list.length + 1];
		out[0] = "None";
		System.arraycopy(list, 0, out, 1, list.length);
		return out;
	}

	private static String selected(int t) {
		String s;
		switch (t) {
		case 0:
			s = HatsModule.current();
			break;
		case 1:
			s = WingsModule.current();
			break;
		case 2:
			s = CompanionPetModule.current();
			break;
		case 3:
			s = TrailsModule.current();
			break;
		case 4:
			s = NameColorModule.current();
			break;
		default:
			s = null;
			break;
		}
		return s == null ? "None" : s;
	}

	private static void choose(int t, String option) {
		String v = "None".equals(option) ? null : option;
		if (t == 0 && v != null && !HatsModule.available(v)) {
			net.aeroclient.challenges.SeasonalEvent ev = net.aeroclient.challenges.SeasonalEvent.ofReward(v);
			net.aeroclient.toast.Toasts.info(v + " is locked", "Finish the " + (ev == null ? "event" : ev.name)
					+ " challenges to unlock it (main menu, Challenges).");
			return;
		}
		switch (t) {
		case 0:
			HatsModule.wear(v);
			break;
		case 1:
			WingsModule.wear(v);
			break;
		case 2:
			CompanionPetModule.choose(v);
			break;
		case 3:
			TrailsModule.choose(v);
			break;
		case 4:
			NameColorModule.choose(v);
			break;
		default:
			break;
		}
	}

	private float tabX(int i) {
		return this.listX + i * (this.listW / TABS.length);
	}

	private float optionX(int i) {
		return this.listX + (i % 2) * (this.listW / 2.0F);
	}

	private float optionY(int i) {
		return this.panelY + 52 + (i / 2) * (OPT_H + 4);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (mouseButton != 0) {
			return;
		}
		float tw = this.listW / TABS.length;
		for (int i = 0; i < TABS.length; i++) {
			if (mouseX >= tabX(i) && mouseX < tabX(i) + tw - 2 && mouseY >= this.panelY + 26 && mouseY < this.panelY + 26 + TAB_H) {
				tab = i;
				initGui();
				return;
			}
		}
		String[] opts = options(tab);
		float ow = this.listW / 2.0F - 4;
		for (int i = 0; i < opts.length; i++) {
			if (mouseX >= optionX(i) && mouseX < optionX(i) + ow && mouseY >= optionY(i) && mouseY < optionY(i) + OPT_H) {
				choose(tab, opts[i]);
				return;
			}
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW, h = this.panelH;
		AeroPanel.draw(x, y, w, h, a);
		this.fontRendererObj.drawStringWithShadow("Wardrobe", x + 12, y + 9, Theme.accentLight);
		TextUtil.drawTrimmed(this.fontRendererObj, "Only you see these.", x + 70, y + 9, (int) w - 160, Theme.textFaded);

		// the preview: your player, turning to follow the mouse
		AeroPanel.inset(x + 8, y + 26, 134, h - 34, 8.0F, a);
		if (this.mc.player != null) {
			int px = (int) (x + 75), py = (int) (y + h - 22);
			GuiInventory.drawEntityOnScreen(px, py, (int) Math.min(60, (h - 60) / 2.2F), px - mouseX, py - 70 - mouseY,
					this.mc.player);
			if (tab == 2 && CompanionPetModule.current() != null) {
				TextUtil.drawCentered(this.fontRendererObj, "Your pet floats", x + 75, y + 32, Theme.textFaded);
				TextUtil.drawCentered(this.fontRendererObj, "beside you in game", x + 75, y + 42, Theme.textFaded);
			}
		} else {
			TextUtil.drawCentered(this.fontRendererObj, "Join a world", x + 75, y + h / 2 - 8, Theme.textFaded);
			TextUtil.drawCentered(this.fontRendererObj, "to see yourself", x + 75, y + h / 2 + 2, Theme.textFaded);
		}

		// tabs
		float tw = this.listW / TABS.length;
		for (int i = 0; i < TABS.length; i++) {
			boolean on = i == tab;
			boolean over = mouseX >= tabX(i) && mouseX < tabX(i) + tw - 2 && mouseY >= y + 26 && mouseY < y + 26 + TAB_H;
			RenderUtil.roundedRect(tabX(i), y + 26, tw - 2, TAB_H, 6.0F,
					on ? Theme.withAlpha(Theme.accent, 0.9F) : over ? 0x40FFFFFF : 0x20FFFFFF);
			// small screens: the label shrinks to fit its tab instead of running into the next one
			float lw = this.fontRendererObj.getStringWidth(TABS[i]), k = Math.min(1.0F, (tw - 6) / Math.max(1.0F, lw));
			float lx = tabX(i) + (tw - 2) / 2.0F;
			net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
			net.lax1dude.eaglercraft.opengl.GlStateManager.translate(lx, y + 30 + (1.0F - k) * 4.0F, 0);
			net.lax1dude.eaglercraft.opengl.GlStateManager.scale(k, k, 1);
			TextUtil.drawCentered(this.fontRendererObj, TABS[i], 0, 0, on ? 0xFFFFFFFF : Theme.text);
			net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
		}

		// options
		String[] opts = options(tab);
		String sel = selected(tab);
		float ow = this.listW / 2.0F - 4;
		for (int i = 0; i < opts.length; i++) {
			float ox = optionX(i), oy = optionY(i);
			boolean on = opts[i].equals(sel);
			boolean over = mouseX >= ox && mouseX < ox + ow && mouseY >= oy && mouseY < oy + OPT_H;
			RenderUtil.roundedRect(ox, oy, ow, OPT_H, 6.0F, on ? Theme.accent : over ? 0xFF3A4658 : 0xFF2A3342);
			RenderUtil.roundedRect(ox + 1, oy + 1, ow - 2, OPT_H - 2, 5.0F, on ? 0xFF15304F : over ? 0xFF1D2633 : 0xFF161C26);
			String label = tab == 4 && !"None".equals(opts[i]) ? NameColorModule.paint(opts[i], opts[i]) : opts[i];
			boolean locked = tab == 0 && !"None".equals(opts[i]) && !HatsModule.available(opts[i]);
			if (locked) {
				label = opts[i] + " (locked)";
			}
			TextUtil.drawCentered(this.fontRendererObj, (on ? "✔ " : "") + label, ox + ow / 2.0F, oy + 6,
					on ? 0xFFFFFFFF : locked ? Theme.textFaded : Theme.text);
		}
		if (tab == 5) {
			TextUtil.drawCentered(this.fontRendererObj, "Capes have their own gallery with previews.",
					this.listX + this.listW / 2.0F, y + 58, Theme.textFaded);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
