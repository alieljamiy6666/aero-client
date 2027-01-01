package net.minecraft.entity.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's SmoothSwimmingLookControl. The head
 * (and the pitch) turns toward what the mob looks at, the body follows when
 * the head turns more than {@code maxYRotFromCenter} degrees, and the pitch
 * levels out when it has nowhere to go.
 */
public class AeroSmoothSwimLookHelper extends EntityLookHelper {
	private final EntityLiving mob;
	private final int maxYRotFromCenter;
	private int lookAtCooldown;
	private double lx, ly, lz;
	private float yawSpeed = 10.0F, pitchSpeed = 1.0F;

	public AeroSmoothSwimLookHelper(EntityLiving mob, int maxYRotFromCenter) {
		super(mob);
		this.mob = mob;
		this.maxYRotFromCenter = maxYRotFromCenter;
	}

	public void setLookPositionWithEntity(Entity entityIn, float deltaYaw, float deltaPitch) {
		double y = entityIn instanceof EntityLivingBase ? entityIn.posY + (double) entityIn.getEyeHeight()
				: (entityIn.getEntityBoundingBox().minY + entityIn.getEntityBoundingBox().maxY) / 2.0D;
		this.setLookPosition(entityIn.posX, y, entityIn.posZ, deltaYaw, deltaPitch);
	}

	public void setLookPosition(double x, double y, double z, float deltaYaw, float deltaPitch) {
		super.setLookPosition(x, y, z, deltaYaw, deltaPitch);
		this.lx = x;
		this.ly = y;
		this.lz = z;
		this.yawSpeed = deltaYaw;
		this.pitchSpeed = deltaPitch;
		this.lookAtCooldown = 2;
	}

	public void onUpdateLook() {
		EntityLiving m = this.mob;

		if (this.lookAtCooldown > 0) {
			--this.lookAtCooldown;
			double d0 = this.lx - m.posX;
			double d1 = this.ly - (m.posY + (double) m.getEyeHeight());
			double d2 = this.lz - m.posZ;
			double h = Math.sqrt(d0 * d0 + d2 * d2);

			if (Math.abs(d0) > 9.999999747378752E-6D || Math.abs(d2) > 9.999999747378752E-6D) {
				float yaw = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
				m.rotationYawHead = towards(m.rotationYawHead, yaw + 20.0F, this.yawSpeed);
			}

			if (Math.abs(d1) > 9.999999747378752E-6D || h > 9.999999747378752E-6D) {
				float pitch = (float) (-(MathHelper.atan2(d1, h) * (180D / Math.PI)));
				m.rotationPitch = towards(m.rotationPitch, pitch + 10.0F, this.pitchSpeed);
			}
		} else {
			if (m.getNavigator().noPath()) {
				m.rotationPitch = towards(m.rotationPitch, 0.0F, 5.0F);
			}

			m.rotationYawHead = towards(m.rotationYawHead, m.renderYawOffset, this.yawSpeed);
		}

		float f = MathHelper.wrapDegrees(m.rotationYawHead - m.renderYawOffset);

		if (f < (float) (-this.maxYRotFromCenter)) {
			m.renderYawOffset -= 4.0F;
		} else if (f > (float) this.maxYRotFromCenter) {
			m.renderYawOffset += 4.0F;
		}
	}

	private static float towards(float from, float to, float max) {
		float f = MathHelper.wrapDegrees(to - from);
		return from + MathHelper.clamp(f, -max, max);
	}
}
