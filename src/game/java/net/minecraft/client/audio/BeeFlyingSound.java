package net.minecraft.client.audio;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.passive.EntityBee;
import net.minecraft.init.AeroSounds;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): the buzzing that follows a bee (1.20's
 * BeeFlyingSoundInstance and BeeAggressiveSoundInstance). Louder and higher
 * the faster it flies, quiet when it sits still; it switches to the angry
 * loop while the bee is angry, and back.
 */
public class BeeFlyingSound extends MovingSound {
	private final EntityBee bee;
	private final boolean aggressive;
	private boolean switched;

	public BeeFlyingSound(EntityBee bee, boolean aggressive) {
		super(aggressive ? AeroSounds.BEE_LOOP_AGGRESSIVE : AeroSounds.BEE_LOOP, SoundCategory.NEUTRAL);
		this.bee = bee;
		this.aggressive = aggressive;
		this.xPosF = (float) bee.posX;
		this.yPosF = (float) bee.posY;
		this.zPosF = (float) bee.posZ;
		this.repeat = true;
		this.repeatDelay = 0;
		this.volume = 0.0F;
	}

	/** Starts the right loop for a bee that just appeared on the client. */
	public static void start(EntityBee bee) {
		if (!bee.isSilent()) {
			Minecraft.getMinecraft().getSoundHandler().playSound(new BeeFlyingSound(bee, bee.isAngry()));
		}
	}

	public void update() {
		boolean switchNow = this.aggressive ? !this.bee.isAngry() : this.bee.isAngry();

		if (switchNow && !this.donePlaying && !this.switched) {
			this.switched = true;
			// queued, not played right away: this runs while the sound manager goes through its sounds
			Minecraft.getMinecraft().getSoundHandler().playDelayedSound(new BeeFlyingSound(this.bee, !this.aggressive), 0);
		}

		if (!this.bee.isDead && !this.switched) {
			this.xPosF = (float) this.bee.posX;
			this.yPosF = (float) this.bee.posY;
			this.zPosF = (float) this.bee.posZ;
			float speed = MathHelper.sqrt(this.bee.motionX * this.bee.motionX + this.bee.motionZ * this.bee.motionZ);
			float min = this.aggressive ? 0.8F : 0.0F;
			float max = 1.2F;

			if (speed >= 0.01F) {
				float t = MathHelper.clamp(speed, min, max);
				this.pitch = min + t * (max - min);
				this.volume = MathHelper.clamp(speed, 0.0F, 0.5F) * 1.2F;
			} else {
				this.pitch = 0.0F;
				this.volume = 0.0F;
			}
		} else {
			this.donePlaying = true;
		}
	}
}
