package net.aeroclient.module.hud;

import java.util.Collection;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.BossInfoClient;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.BossInfo;

/**
 * Boss bars (the Ender Dragon, the Wither, and the bars many servers use for
 * announcements) normally sit at the top middle of the screen. With this on,
 * you can drag them anywhere in the HUD editor, resize them, show fewer of
 * them, or show just the bar or just the name.
 */
public class BossBarModule extends HudModule {

	private static final ResourceLocation BARS = new ResourceLocation("textures/gui/bars.png");
	private static final int BAR_W = 182, BAR_H = 5, ROW_H = 19;
	private static BossBarModule instance;

	private final ModeSetting show = add(new ModeSetting("Show", "What to show for each boss bar.", "Bar and Name",
			"Bar and Name", "Bar Only", "Name Only", "Nothing"));
	private final NumberSetting max = add(new NumberSetting("Most Bars", "Show at most this many bars.", 3, 1, 6, 1));

	private final Gui drawer = new Gui();

	public BossBarModule() {
		super("Boss Bar Editor", "Move, resize or hide boss bars.", 0, Anchor.TOP_CENTER, 0.0F, 0.012F, false);
		instance = this;
	}

	/** True when this module draws the boss bars (or hides them) instead of Minecraft. */
	public static boolean replacesVanilla() {
		return instance != null && instance.isEnabled();
	}

	private Collection<BossInfoClient> bosses() {
		return this.mc.ingameGUI.getBossOverlay().aeroBossInfos();
	}

	/** How many rows to draw: the real bars, or one example in the editor. */
	private int rows() {
		if (this.show.is("Nothing")) {
			return 0;
		}
		int real = this.mc.ingameGUI == null || isPreview() ? 0 : bosses().size();
		if (real == 0 && isEditing()) {
			return 1;
		}
		return Math.min(real, this.max.getInt());
	}

	private boolean bar() {
		return !this.show.is("Name Only");
	}

	private boolean name() {
		return !this.show.is("Bar Only");
	}

	private float rowHeight() {
		return (name() ? 9.0F : 0.0F) + (bar() ? BAR_H + 2.0F : 0.0F) + 3.0F;
	}

	@Override
	protected boolean hasContent() {
		return rows() > 0;
	}

	@Override
	protected float getContentWidth() {
		float w = BAR_W;
		if (name() && !isPreview() && this.mc.ingameGUI != null) {
			int i = 0;
			for (BossInfoClient info : bosses()) {
				if (i++ >= this.max.getInt()) {
					break;
				}
				w = Math.max(w, this.mc.fontRendererObj.getStringWidth(info.getName().getFormattedText()));
			}
		}
		return w;
	}

	@Override
	protected float getContentHeight() {
		return Math.max(0.0F, rows() * rowHeight() - 3.0F);
	}

	@Override
	protected void renderContent(boolean editing) {
		FontRenderer font = this.mc.fontRendererObj;
		float w = getContentWidth();
		float y = 0.0F;
		int drawn = 0;
		Collection<BossInfoClient> list = isPreview() || this.mc.ingameGUI == null ? null : bosses();
		if (list == null || list.isEmpty()) {
			if (editing) {
				drawRow(font, w, y, "Boss Bar", BossInfo.Color.PURPLE, BossInfo.Overlay.PROGRESS, 0.7F);
			}
			return;
		}
		for (BossInfoClient info : list) {
			if (drawn++ >= this.max.getInt()) {
				break;
			}
			drawRow(font, w, y, info.getName().getFormattedText(), info.getColor(), info.getOverlay(), info.getPercent());
			y += rowHeight();
		}
	}

	private void drawRow(FontRenderer font, float w, float y, String title, BossInfo.Color color,
			BossInfo.Overlay overlay, float percent) {
		if (name()) {
			font.drawStringWithShadow(title, w / 2.0F - font.getStringWidth(title) / 2.0F, y, 0xFFFFFFFF);
			y += 9.0F;
		}
		if (bar()) {
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.enableBlend();
			this.mc.getTextureManager().bindTexture(BARS);
			int x = (int) (w / 2.0F - BAR_W / 2.0F);
			int top = (int) y + 1;
			// the same pieces of the bars picture Minecraft uses
			this.drawer.drawTexturedModalRect(x, top, 0, color.ordinal() * 5 * 2, BAR_W, BAR_H);
			if (overlay != BossInfo.Overlay.PROGRESS) {
				this.drawer.drawTexturedModalRect(x, top, 0, 80 + (overlay.ordinal() - 1) * 5 * 2, BAR_W, BAR_H);
			}
			int filled = (int) (percent * 183.0F);
			if (filled > 0) {
				this.drawer.drawTexturedModalRect(x, top, 0, color.ordinal() * 5 * 2 + 5, filled, BAR_H);
				if (overlay != BossInfo.Overlay.PROGRESS) {
					this.drawer.drawTexturedModalRect(x, top, 0, 80 + (overlay.ordinal() - 1) * 5 * 2 + 5, filled,
							BAR_H);
				}
			}
		}
	}

	@Override
	public boolean onVrWatch() {
		return false; // (VR: it stays in front of you, with the chat)
	}
}
