package net.aeroclient.gui.setup;

import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;

/**
 * The pieces the setup screens are made of: rounded buttons, boxed text
 * fields with a label, and tick boxes. Drawn in Aero's style, so light mode
 * and panel colors work on them too.
 */
public final class SetupWidgets {

	private SetupWidgets() {
	}

	/** A rounded button. Primary ones are filled with the accent color. */
	public static final class Button {
		public float x, y, w, h = 20.0F;
		public String label;
		public boolean primary, enabled = true, visible = true;
		/** Red, for things that can't be undone (like deleting an account). */
		public boolean danger;
		public Runnable action;
		private final Animation.Fader hover = new Animation.Fader(120.0F);

		public Button(String label, boolean primary, Runnable action) {
			this.label = label;
			this.primary = primary;
			this.action = action;
		}

		public Button at(float x, float y, float w) {
			this.x = x;
			this.y = y;
			this.w = w;
			return this;
		}

		public boolean over(int mx, int my) {
			return this.visible && Widgets.inside(mx, my, this.x, this.y, this.w, this.h);
		}

		public void draw(FontRenderer font, int mx, int my, float a) {
			if (!this.visible) {
				return;
			}
			boolean over = this.enabled && over(mx, my);
			float h = this.hover.update(over);
			if (over) {
				Widgets.handCursor();
			}
			float r = this.h / 2.0F;
			if (this.primary) {
				int base = this.danger ? 0xFFDC2626 : Theme.accent;
				int fill = this.enabled ? Theme.mix(base, 0xFFFFFFFF, 0.14F * h) : 0xFF2B3646;
				RenderUtil.roundedRect(this.x, this.y, this.w, this.h, r, Widgets.fade(fill, a));
				plainCentered(font, this.label, this.x + this.w / 2.0F, this.y + (this.h - 8) / 2.0F,
						Widgets.fade(!this.enabled ? 0xFF6B7585 : this.danger ? 0xFFFFFFFF : 0xFF08111C, a));
			} else {
				RenderUtil.roundedRect(this.x, this.y, this.w, this.h, r,
						Widgets.fade(Theme.mix(0xFF2E3948, 0xFF46546A, h), a));
				RenderUtil.roundedRect(this.x + 1, this.y + 1, this.w - 2, this.h - 2, r - 1,
						Widgets.fade(Theme.mix(0xFF161D28, 0xFF1D2633, h), a));
				TextUtil.drawCentered(font, this.label, this.x + this.w / 2.0F, this.y + (this.h - 8) / 2.0F,
						Widgets.fade(this.enabled ? Theme.text : 0xFF5B6575, a));
			}
		}

		/** Runs the action if the click was on this button. */
		public boolean click(int mx, int my) {
			if (this.enabled && over(mx, my) && this.action != null) {
				Widgets.click(1.0F);
				this.action.run();
				return true;
			}
			return false;
		}
	}

	/** A text box with a label above it and a rounded frame. */
	public static final class Field {
		public GuiTextField box;
		public final String label, placeholder;
		public float x, y, w;
		private final FontRenderer font;
		private final int maxLength;
		private final boolean password;

		public Field(FontRenderer font, String label, String placeholder, int maxLength, boolean password) {
			this.font = font;
			this.label = label;
			this.placeholder = placeholder;
			this.maxLength = maxLength;
			this.password = password;
			this.box = make(0, 0, 100, "", false);
		}

		private GuiTextField make(int bx, int by, int bw, String text, boolean focused) {
			GuiTextField b = new GuiTextField(0, this.font, bx, by, bw, 12);
			b.setEnableBackgroundDrawing(false);
			b.setMaxStringLength(this.maxLength);
			b.aeroMasked = this.password;
			b.setText(text);
			b.setFocused(focused);
			return b;
		}

		/** Places it: the label at y, the box below it (30 high in all). Keeps what was typed. */
		public Field at(float x, float y, float w) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.box = make((int) x + 7, (int) y + 15, (int) w - 14, this.box.getText(), this.box.isFocused());
			return this;
		}

		public String text() {
			return this.box.getText();
		}

		public void draw(FontRenderer font, int mx, int my, float a) {
			Widgets.text(font, this.label, this.x + 1, this.y, Theme.textFaded, a);
			boolean focus = this.box.isFocused();
			boolean over = Widgets.inside(mx, my, this.x, this.y + 10, this.w, 18);
			if (over) {
				Widgets.textCursor();
			}
			RenderUtil.roundedRect(this.x, this.y + 10, this.w, 18, 6.0F,
					Widgets.fade(focus ? Theme.accent : over ? 0xFF46546A : 0xFF2E3948, a));
			RenderUtil.roundedRect(this.x + 1, this.y + 11, this.w - 2, 16, 5.0F, Widgets.fade(0xFF10161F, a));
			if (this.box.getText().isEmpty() && !focus) {
				Widgets.text(font, TextUtil.trim(font, this.placeholder, (int) this.w - 14), this.x + 7, this.y + 15,
						0xFF5B6575, a);
			}
			this.box.setTextColor(Widgets.fade(0xFFE5E7EB, a));
			this.box.drawTextBox();
		}

		public void click(int mx, int my, int button) {
			boolean inside = Widgets.inside(mx, my, this.x, this.y + 10, this.w, 18);
			this.box.setFocused(inside);
			if (inside) {
				this.box.mouseClicked(Math.max(this.box.xPosition, mx), this.box.yPosition + 2, button);
			}
		}
	}

	/** A tick box with words after it. */
	public static final class Check {
		public float x, y, w;
		public String label;
		public boolean on;
		private final Animation.Fader anim = new Animation.Fader(120.0F);

		public Check(String label, boolean on) {
			this.label = label;
			this.on = on;
		}

		public Check at(float x, float y, float w) {
			this.x = x;
			this.y = y;
			this.w = w;
			return this;
		}

		public boolean over(int mx, int my) {
			return Widgets.inside(mx, my, this.x, this.y - 2, this.w, 14);
		}

		public void draw(FontRenderer font, int mx, int my, float a) {
			float t = this.anim.update(this.on);
			if (over(mx, my)) {
				Widgets.handCursor();
			}
			RenderUtil.roundedRect(this.x, this.y, 10, 10, 3.0F,
					Widgets.fade(Theme.mix(0xFF3A4658, Theme.accent, t), a));
			RenderUtil.roundedRect(this.x + 1, this.y + 1, 8, 8, 2.5F,
					Widgets.fade(Theme.mix(0xFF10161F, Theme.accent, t), a));
			if (t > 0.5F) {
				// a little tick
				RenderUtil.rect(this.x + 2, this.y + 5, this.x + 4, this.y + 7, Widgets.fade(0xFF08111C, a));
				RenderUtil.rect(this.x + 4, this.y + 6, this.x + 5, this.y + 8, Widgets.fade(0xFF08111C, a));
				RenderUtil.rect(this.x + 5, this.y + 3, this.x + 6, this.y + 7, Widgets.fade(0xFF08111C, a));
				RenderUtil.rect(this.x + 6, this.y + 2, this.x + 8, this.y + 5, Widgets.fade(0xFF08111C, a));
			}
			Widgets.text(font, TextUtil.trim(font, this.label, (int) this.w - 16), this.x + 15, this.y + 1, Theme.text, a);
		}

		public boolean click(int mx, int my) {
			if (over(mx, my)) {
				this.on = !this.on;
				Widgets.click(this.on ? 1.1F : 0.9F);
				return true;
			}
			return false;
		}
	}

	/** Dark text on a colored button: no shadow, so it stays crisp. */
	public static void plainCentered(FontRenderer font, String text, float centerX, float y, int color) {
		font.drawString(text, centerX - font.getStringWidth(text) / 2.0F, y, color, false);
	}

	/** Time since the game started, for little animations. */
	public static long now() {
		return Minecraft.getSystemTime();
	}
}
