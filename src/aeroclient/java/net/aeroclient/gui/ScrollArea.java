package net.aeroclient.gui;

import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.Minecraft;

/**
 * A box whose contents scroll: smooth mouse-wheel scrolling, a rounded
 * scrollbar you can drag, and clipping so nothing draws outside the box.
 *
 * Use: {@link #setBounds}, {@link #setContentHeight}, then draw between
 * {@link #begin()} and {@link #end}, shifting everything up by {@link #offset()}.
 */
public final class ScrollArea {

	private static final float STEP = 26.0F, BAR_W = 4.0F;

	private float x, y, w, h;
	private float contentH;
	private float target, current;
	private boolean dragging;
	private float dragStartY, dragStartTarget;
	private long lastFrame;

	public void setBounds(float x, float y, float w, float h) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		clamp();
	}

	public void setContentHeight(float contentHeight) {
		this.contentH = contentHeight;
		clamp();
	}

	/** How far the contents are scrolled, in GUI pixels. */
	public float offset() {
		return Math.round(this.current);
	}

	public float maxScroll() {
		return Math.max(0.0F, this.contentH - this.h);
	}

	public boolean contains(float mx, float my) {
		return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
	}

	/** Mouse wheel: positive scrolls up. */
	public void scroll(int wheel) {
		if (wheel != 0) {
			this.target += wheel > 0 ? -STEP : STEP;
			clamp();
		}
	}

	public void scrollTo(float y) {
		this.target = y;
		clamp();
	}

	private void clamp() {
		this.target = Math.max(0.0F, Math.min(maxScroll(), this.target));
	}

	/** Starts drawing the contents (clipped to the box). */
	public void begin() {
		long now = Minecraft.getSystemTime();
		float dt = this.lastFrame == 0L ? 1.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
		this.lastFrame = now;
		this.current += (this.target - this.current) * Math.min(1.0F, dt * 16.0F);
		if (Math.abs(this.target - this.current) < 0.2F) {
			this.current = this.target;
		}
		RenderUtil.pushClip(this.x, this.y, this.x + this.w, this.y + this.h);
	}

	/** Stops clipping and draws the scrollbar (only when there's more to see). */
	public void end(float alpha, int mouseX, int mouseY) {
		RenderUtil.popClip();
		if (maxScroll() <= 0.0F) {
			return;
		}
		float trackX = this.x + this.w - BAR_W - 1;
		float handleH = Math.max(16.0F, this.h * this.h / this.contentH);
		float handleY = this.y + (this.h - handleH) * (this.current / maxScroll());
		boolean over = this.dragging || (mouseX >= trackX - 3 && mouseX < trackX + BAR_W + 2 && mouseY >= this.y
				&& mouseY < this.y + this.h);
		RenderUtil.pill(trackX, this.y, BAR_W, this.h, Theme.withAlpha(0xFFFFFFFF, 0.08F * alpha));
		RenderUtil.pill(trackX, handleY, BAR_W, handleH,
				over ? Theme.withAlpha(Theme.accentLight, alpha) : Theme.withAlpha(0xFFFFFFFF, 0.4F * alpha));
	}

	/** Returns true if the click grabbed the scrollbar. */
	public boolean mouseClicked(int mouseX, int mouseY) {
		float trackX = this.x + this.w - BAR_W - 1;
		if (maxScroll() > 0.0F && mouseX >= trackX - 3 && mouseX < trackX + BAR_W + 2 && mouseY >= this.y
				&& mouseY < this.y + this.h) {
			this.dragging = true;
			this.dragStartY = mouseY;
			this.dragStartTarget = this.target;
			return true;
		}
		return false;
	}

	public void mouseDragged(int mouseY) {
		if (this.dragging) {
			float handleH = Math.max(16.0F, this.h * this.h / this.contentH);
			float perPixel = maxScroll() / Math.max(1.0F, this.h - handleH);
			this.target = this.dragStartTarget + (mouseY - this.dragStartY) * perPixel;
			clamp();
			this.current = this.target;
		}
	}

	public void mouseReleased() {
		this.dragging = false;
	}
}
