package net.minecraft.entity.ai;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's SmoothSwimmingMoveControl. In water the
 * mob turns its yaw by up to {@code maxTurnY} degrees a tick and its pitch
 * (within {@code maxTurnX} degrees of level, 5 degrees a tick) toward where it
 * goes, and swims along its pitch; on land it moves at a fraction of its speed,
 * slower while turning. With {@code applyGravity} it floats up a little in
 * water (its travel sinks it again). It only moves while it has a path.
 */
public class AeroSmoothSwimMoveHelper extends EntityMoveHelper {
	private final int maxTurnX;
	private final int maxTurnY;
	private final float inWaterSpeedModifier;
	private final float outsideWaterSpeedModifier;
	private final boolean applyGravity;

	public AeroSmoothSwimMoveHelper(EntityLiving mob, int maxTurnX, int maxTurnY, float inWaterSpeedModifier,
			float outsideWaterSpeedModifier, boolean applyGravity) {
		super(mob);
		this.maxTurnX = maxTurnX;
		this.maxTurnY = maxTurnY;
		this.inWaterSpeedModifier = inWaterSpeedModifier;
		this.outsideWaterSpeedModifier = outsideWaterSpeedModifier;
		this.applyGravity = applyGravity;
	}

	public void onUpdateMoveHelper() {
		if (this.applyGravity && this.entity.isInWater()) {
			this.entity.motionY += 0.005D;
		}

		if (this.action == EntityMoveHelper.Action.MOVE_TO && !this.entity.getNavigator().noPath()) {
			double d0 = this.posX - this.entity.posX;
			double d1 = this.posY - this.entity.posY;
			double d2 = this.posZ - this.entity.posZ;
			double d3 = d0 * d0 + d1 * d1 + d2 * d2;

			if (d3 < 2.500000277905201E-7D) {
				this.entity.func_191989_p(0.0F);
			} else {
				float f = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
				this.entity.rotationYaw = this.limitAngle(this.entity.rotationYaw, f, (float) this.maxTurnY);
				this.entity.renderYawOffset = this.entity.rotationYaw;
				this.entity.rotationYawHead = this.entity.rotationYaw;
				float f1 = (float) (this.speed
						* this.entity.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());

				if (this.entity.isInWater()) {
					this.entity.setAIMoveSpeed(f1 * this.inWaterSpeedModifier);
					double d4 = Math.sqrt(d0 * d0 + d2 * d2);

					if (Math.abs(d1) > 9.999999747378752E-6D || Math.abs(d4) > 9.999999747378752E-6D) {
						float f3 = -((float) (MathHelper.atan2(d1, d4) * (180D / Math.PI)));
						f3 = MathHelper.clamp(MathHelper.wrapDegrees(f3), (float) (-this.maxTurnX), (float) this.maxTurnX);
						this.entity.rotationPitch = this.limitAngle(this.entity.rotationPitch, f3, 5.0F);
					}

					float f6 = MathHelper.cos(this.entity.rotationPitch * 0.017453292F);
					float f4 = MathHelper.sin(this.entity.rotationPitch * 0.017453292F);
					this.entity.func_191989_p(f6 * f1);
					this.entity.setMoveForward(-f4 * f1);
				} else {
					float f5 = Math.abs(MathHelper.wrapDegrees(this.entity.rotationYaw - f));
					float turning = 1.0F - MathHelper.clamp((f5 - 10.0F) / 50.0F, 0.0F, 1.0F);
					this.entity.setAIMoveSpeed(f1 * this.outsideWaterSpeedModifier * turning);
				}
			}
		} else {
			this.entity.setAIMoveSpeed(0.0F);
			this.entity.setMoveStrafing(0.0F);
			this.entity.setMoveForward(0.0F);
			this.entity.func_191989_p(0.0F);
		}
	}
}
