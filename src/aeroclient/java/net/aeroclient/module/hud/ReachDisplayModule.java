package net.aeroclient.module.hud;

import net.aeroclient.event.AttackEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Shows how far away your last hit landed, in blocks, measured from your eyes
 * to the spot you hit (normal reach is up to 3 blocks). It only reads your own
 * hits; it doesn't change your reach.
 */
public class ReachDisplayModule extends TextHudModule {

	private final NumberSetting keep = add(new NumberSetting("Show For (seconds)",
			"How long the last hit stays on screen before it says \"-\" again.", 3, 1, 10, 1));

	private double lastReach = -1.0D;
	private long lastHitAt;

	public ReachDisplayModule() {
		super("Reach Display", "Shows how far away your last hit landed.", 0, Anchor.MIDDLE_LEFT, 0.008F, 0.12F);
		listen(AttackEvent.class, e -> measure(e.getTarget()));
	}

	private void measure(Entity target) {
		if (this.mc.player == null || target == null) {
			return;
		}
		Vec3d eyes = this.mc.player.getPositionEyes(1.0F);
		RayTraceResult over = this.mc.objectMouseOver;
		Vec3d hit;
		if (over != null && over.entityHit == target && over.hitVec != null) {
			hit = over.hitVec;
		} else {
			// the nearest point of the target's box
			AxisAlignedBB box = target.getEntityBoundingBox();
			hit = new Vec3d(clamp(eyes.xCoord, box.minX, box.maxX), clamp(eyes.yCoord, box.minY, box.maxY),
					clamp(eyes.zCoord, box.minZ, box.maxZ));
		}
		this.lastReach = eyes.distanceTo(hit);
		this.lastHitAt = System.currentTimeMillis();
	}

	private static double clamp(double v, double lo, double hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	@Override
	protected long refreshInterval() {
		return 100L;
	}

	@Override
	protected void refresh() {
		boolean fresh = this.lastReach >= 0.0D
				&& System.currentTimeMillis() - this.lastHitAt < this.keep.get() * 1000.0D;
		String text = isPreview() ? "2.87" : (fresh ? twoDecimals(this.lastReach) : "-");
		setLine(0, "Reach: ", text, Theme.text);
		setLineCount(1);
	}
}
