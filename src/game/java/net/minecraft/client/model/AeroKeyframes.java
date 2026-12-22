package net.minecraft.client.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Aero Client (Minecraft 1.20): a small keyframe animation player, like 1.20's
 * AnimationDefinition / KeyframeAnimations: each channel moves one part's
 * rotation (degrees), position (pixels, y up) or scale over time, linearly or
 * with Catmull-Rom curves. The frog's animations are Mojang's (the keyframes
 * of its frog.animation.json).
 */
public final class AeroKeyframes {
	public static final int ROTATION = 0, POSITION = 1, SCALE = 2;

	private AeroKeyframes() {
	}

	public static final class Channel {
		final String bone;
		final int target;
		final boolean catmull;
		final float[] times;
		final float[][] values;

		Channel(String bone, int target, boolean catmull, float[] times, float[][] values) {
			this.bone = bone;
			this.target = target;
			this.catmull = catmull;
			this.times = times;
			this.values = values;
		}

		/** The value at {@code t} seconds (holding the first and last keyframes outside them). */
		float[] sample(float t) {
			int n = this.times.length;

			if (t <= this.times[0] || n == 1) {
				return this.values[0];
			}

			if (t >= this.times[n - 1]) {
				return this.values[n - 1];
			}

			int i = 0;

			while (i < n - 2 && this.times[i + 1] < t) {
				++i;
			}

			float a = (t - this.times[i]) / Math.max(1.0E-6F, this.times[i + 1] - this.times[i]);
			float[] out = new float[3];

			for (int k = 0; k < 3; ++k) {
				float v1 = this.values[i][k], v2 = this.values[i + 1][k];

				if (this.catmull) {
					float v0 = this.values[Math.max(0, i - 1)][k], v3 = this.values[Math.min(n - 1, i + 2)][k];
					out[k] = 0.5F * (2.0F * v1 + (v2 - v0) * a + (2.0F * v0 - 5.0F * v1 + 4.0F * v2 - v3) * a * a
							+ (3.0F * v1 - v0 - 3.0F * v2 + v3) * a * a * a);
				} else {
					out[k] = v1 + (v2 - v1) * a;
				}
			}

			return out;
		}
	}

	public static final class Anim {
		public final float length;
		public final boolean loop;
		final Channel[] channels;

		Anim(float length, boolean loop, Channel... channels) {
			this.length = length;
			this.loop = loop;
			this.channels = channels;
		}
	}

	/** A model part an animation can move: its rest pose, and a scale. */
	public static final class Part extends ModelRenderer {
		float restX, restY, restZ, restRX, restRY, restRZ;
		public float scaleX = 1.0F, scaleY = 1.0F, scaleZ = 1.0F;

		public Part(ModelBase model, int u, int v) {
			super(model, u, v);
		}

		public Part rest(float x, float y, float z) {
			this.setRotationPoint(x, y, z);
			this.restX = x;
			this.restY = y;
			this.restZ = z;
			return this;
		}

		public void reset() {
			this.rotationPointX = this.restX;
			this.rotationPointY = this.restY;
			this.rotationPointZ = this.restZ;
			this.rotateAngleX = this.restRX;
			this.rotateAngleY = this.restRY;
			this.rotateAngleZ = this.restRZ;
			this.scaleX = this.scaleY = this.scaleZ = 1.0F;
		}

		/** (1.20's ModelPart: translate, rotate, then scale) */
		public void render(float scale) {
			if (this.scaleX == 1.0F && this.scaleY == 1.0F && this.scaleZ == 1.0F) {
				super.render(scale);
				return;
			}

			if (this.isHidden || !this.showModel || this.scaleX == 0.0F && this.scaleY == 0.0F && this.scaleZ == 0.0F) {
				return;
			}

			float px = this.rotationPointX, py = this.rotationPointY, pz = this.rotationPointZ;
			float rx = this.rotateAngleX, ry = this.rotateAngleY, rz = this.rotateAngleZ;
			net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
			net.lax1dude.eaglercraft.opengl.GlStateManager.translate(px * scale, py * scale, pz * scale);

			if (rz != 0.0F) {
				net.lax1dude.eaglercraft.opengl.GlStateManager.rotate(rz * (180F / (float) Math.PI), 0.0F, 0.0F, 1.0F);
			}

			if (ry != 0.0F) {
				net.lax1dude.eaglercraft.opengl.GlStateManager.rotate(ry * (180F / (float) Math.PI), 0.0F, 1.0F, 0.0F);
			}

			if (rx != 0.0F) {
				net.lax1dude.eaglercraft.opengl.GlStateManager.rotate(rx * (180F / (float) Math.PI), 1.0F, 0.0F, 0.0F);
			}

			net.lax1dude.eaglercraft.opengl.GlStateManager.scale(this.scaleX, this.scaleY, this.scaleZ);
			this.rotationPointX = this.rotationPointY = this.rotationPointZ = 0.0F;
			this.rotateAngleX = this.rotateAngleY = this.rotateAngleZ = 0.0F;
			super.render(scale);
			this.rotationPointX = px;
			this.rotationPointY = py;
			this.rotationPointZ = pz;
			this.rotateAngleX = rx;
			this.rotateAngleY = ry;
			this.rotateAngleZ = rz;
			net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
		}
	}

	/**
	 * Plays {@code anim} at {@code seconds} on {@code parts}, scaled by
	 * {@code amount} (1.20's animateWalk fades walking in with speed).
	 */
	public static void apply(Map<String, Part> parts, Anim anim, float seconds, float amount) {
		float t = anim.loop ? seconds % anim.length : seconds;

		for (Channel c : anim.channels) {
			Part p = parts.get(c.bone);

			if (p == null) {
				continue;
			}

			float[] v = c.sample(t);

			switch (c.target) {
			case ROTATION:
				p.rotateAngleX += v[0] * amount * ((float) Math.PI / 180F);
				p.rotateAngleY += v[1] * amount * ((float) Math.PI / 180F);
				p.rotateAngleZ += v[2] * amount * ((float) Math.PI / 180F);
				break;
			case POSITION:
				p.rotationPointX += v[0] * amount;
				p.rotationPointY -= v[1] * amount;
				p.rotationPointZ += v[2] * amount;
				break;
			default:
				p.scaleX += (v[0] - 1.0F) * amount;
				p.scaleY += (v[1] - 1.0F) * amount;
				p.scaleZ += (v[2] - 1.0F) * amount;
				break;
			}
		}
	}

	// ------------------------------------------------------------------ the frog's animations (Mojang's keyframes)

	public static final Anim CROAK = new Anim(3.0F, false,
			new Channel("croaking_body", 1, false, new float[] { 0.0F, 0.375F, 0.4167F, 0.4583F, 2.9583F, 3.0F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 0.0F, 1.0F, 0.0F }, { 0.0F, 1.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("croaking_body", 2, false, new float[] { 0.0F, 0.375F, 0.4167F, 0.4583F, 0.5417F, 0.625F, 0.7083F, 2.25F, 2.3333F, 2.4167F, 2.5F, 2.5833F, 2.6667F, 2.875F, 2.9583F, 3.0F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 1.0F, 1.0F, 1.0F }, { 1.0F, 1.0F, 1.0F }, { 1.3F, 2.1F, 1.6F }, { 1.3F, 2.1F, 1.6F }, { 1.0F, 1.0F, 1.0F }, { 1.0F, 1.0F, 1.0F }, { 1.3F, 2.1F, 1.6F }, { 1.3F, 2.1F, 1.6F }, { 1.0F, 1.0F, 1.0F }, { 1.0F, 1.0F, 1.0F }, { 1.3F, 2.1F, 1.6F }, { 1.3F, 2.1F, 1.8F }, { 1.0F, 1.0F, 1.0F }, { 0.0F, 0.0F, 0.0F } }));
	public static final Anim WALK = new Anim(1.25F, true,
			new Channel("left_arm", 0, false, new float[] { 0.0F, 0.2917F, 0.625F, 0.7917F, 1.125F, 1.25F }, new float[][] { { 0.0F, -5.0F, 0.0F }, { 7.5F, -2.67F, -7.5F }, { 0.0F, 0.0F, 0.0F }, { 22.5F, 0.0F, 0.0F }, { -45.0F, 0.0F, 0.0F }, { 0.0F, -5.0F, 0.0F } }),
			new Channel("left_arm", 1, false, new float[] { 0.0F, 0.2917F, 0.625F, 0.9583F, 1.25F }, new float[][] { { 0.0F, 0.1F, -2.0F }, { -0.5F, -0.25F, -0.13F }, { -0.5F, 0.1F, 2.0F }, { 0.5F, 1.0F, -0.11F }, { 0.0F, 0.1F, -2.0F } }),
			new Channel("right_arm", 0, false, new float[] { 0.0F, 0.125F, 0.4583F, 0.625F, 0.9583F, 1.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 22.5F, 0.0F, 0.0F }, { -45.0F, 0.0F, 0.0F }, { 0.0F, 5.0F, 0.0F }, { 7.5F, 2.33F, 7.5F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("right_arm", 1, false, new float[] { 0.0F, 0.2917F, 0.625F, 0.9583F, 1.25F }, new float[][] { { 0.5F, 0.1F, 2.0F }, { -0.5F, 1.0F, 0.12F }, { 0.0F, 0.1F, -2.0F }, { 0.5F, -0.25F, -0.13F }, { 0.5F, 0.1F, 2.0F } }),
			new Channel("left_leg", 0, false, new float[] { 0.0F, 0.1667F, 0.2917F, 0.625F, 0.7917F, 1.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 45.0F, 0.0F, 0.0F }, { -45.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("left_leg", 1, false, new float[] { 0.0F, 0.1667F, 0.4583F, 0.7917F, 1.25F }, new float[][] { { 0.0F, 0.1F, 1.2F }, { 0.0F, 0.1F, 2.0F }, { 0.0F, 2.0F, 1.06F }, { 0.0F, 0.1F, -1.0F }, { 0.0F, 0.1F, 1.2F } }),
			new Channel("right_leg", 0, false, new float[] { 0.0F, 0.0417F, 0.1667F, 0.7917F, 0.9583F, 1.25F }, new float[][] { { -33.75F, 0.0F, 0.0F }, { -45.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 45.0F, 0.0F, 0.0F }, { -33.75F, 0.0F, 0.0F } }),
			new Channel("right_leg", 1, false, new float[] { 0.0F, 0.1667F, 0.7917F, 1.125F, 1.25F }, new float[][] { { 0.0F, 1.14F, 0.11F }, { 0.0F, 0.1F, -1.0F }, { 0.0F, 0.1F, 2.0F }, { 0.0F, 2.0F, 0.95F }, { 0.0F, 1.14F, 0.11F } }),
			new Channel("body", 0, false, new float[] { 0.0F, 0.2917F, 0.625F, 0.9583F, 1.25F }, new float[][] { { 0.0F, 5.0F, 0.0F }, { -7.5F, 0.33F, 7.5F }, { 0.0F, -5.0F, 0.0F }, { -7.5F, 0.33F, -7.5F }, { 0.0F, 5.0F, 0.0F } }));
	public static final Anim JUMP = new Anim(0.375F, false,
			new Channel("body", 0, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { -20.0F, 0.0F, 0.0F } }),
			new Channel("body", 1, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("left_arm", 0, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { -56.14F, 0.0F, 0.0F } }),
			new Channel("left_arm", 1, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 1.0F, 0.0F } }),
			new Channel("right_arm", 0, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { -56.14F, 0.0F, 0.0F } }),
			new Channel("right_arm", 1, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 1.0F, 0.0F } }),
			new Channel("left_leg", 0, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 45.0F, 0.0F, 0.0F } }),
			new Channel("left_leg", 1, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("right_leg", 0, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 45.0F, 0.0F, 0.0F } }),
			new Channel("right_leg", 1, false, new float[] { 0.0F, 0.25F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }));
	public static final Anim TONGUE = new Anim(0.5F, false,
			new Channel("head", 0, false, new float[] { 0.0F, 0.0833F, 0.4167F, 0.5F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { -60.0F, 0.0F, 0.0F }, { -60.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("head", 2, false, new float[] { 0.0F, 0.0833F, 0.4167F, 0.5F }, new float[][] { { 1.0F, 1.0F, 1.0F }, { 0.998F, 1.0F, 1.0F }, { 0.998F, 1.0F, 1.0F }, { 1.0F, 1.0F, 1.0F } }),
			new Channel("tongue", 0, false, new float[] { 0.0F, 0.0833F, 0.4167F, 0.5F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { -18.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("tongue", 2, false, new float[] { 0.0833F, 0.1667F, 0.4167F }, new float[][] { { 1.0F, 1.0F, 1.0F }, { 0.5F, 1.0F, 5.0F }, { 1.0F, 1.0F, 1.0F } }));
	public static final Anim SWIM = new Anim(1.04167F, true,
			new Channel("body", 0, true, new float[] { 0.0F, 0.3333F, 0.6667F, 1.0417F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { 10.0F, 0.0F, 0.0F }, { -10.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("left_arm", 0, true, new float[] { 0.0F, 0.4583F, 0.6667F, 0.875F, 0.9583F, 1.0417F }, new float[][] { { 90.0F, 22.5F, 0.0F }, { 45.0F, 22.5F, 0.0F }, { -22.5F, -22.5F, -22.5F }, { -45.0F, -22.5F, 0.0F }, { 22.5F, 0.0F, 22.5F }, { 90.0F, 22.5F, 0.0F } }),
			new Channel("left_arm", 1, true, new float[] { 0.0F, 0.4583F, 0.6667F, 0.875F, 0.9583F, 1.0417F }, new float[][] { { 0.0F, -0.64F, 2.0F }, { 0.0F, -0.64F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 0.0F, -0.27F, -1.14F }, { 0.0F, -1.45F, 0.43F }, { 0.0F, -0.64F, 2.0F } }),
			new Channel("right_arm", 0, true, new float[] { 0.0F, 0.4583F, 0.6667F, 0.875F, 0.9583F, 1.0417F }, new float[][] { { 90.0F, -22.5F, 0.0F }, { 45.0F, -22.5F, 0.0F }, { -22.5F, 22.5F, 22.5F }, { -45.0F, 22.5F, 0.0F }, { 22.5F, 0.0F, -22.5F }, { 90.0F, -22.5F, 0.0F } }),
			new Channel("right_arm", 1, true, new float[] { 0.0F, 0.4583F, 0.6667F, 0.875F, 0.9583F, 1.0417F }, new float[][] { { 0.0F, -0.64F, 2.0F }, { 0.0F, -0.64F, 0.0F }, { 0.0F, 0.0F, 0.0F }, { 0.0F, -0.27F, -1.14F }, { 0.0F, -1.45F, 0.43F }, { 0.0F, -0.64F, 2.0F } }),
			new Channel("left_leg", 0, true, new float[] { 0.0F, 0.25F, 0.4583F, 0.7917F, 0.9583F, 1.0417F }, new float[][] { { 90.0F, 0.0F, 0.0F }, { 90.0F, 0.0F, 0.0F }, { 67.5F, -45.0F, 0.0F }, { 90.0F, 45.0F, 0.0F }, { 90.0F, 0.0F, 0.0F }, { 90.0F, 0.0F, 0.0F } }),
			new Channel("left_leg", 1, true, new float[] { 0.0F, 0.25F, 0.4583F, 0.7917F, 0.9583F, 1.0417F }, new float[][] { { -2.5F, 0.0F, 1.0F }, { -2.0F, 0.0F, 1.0F }, { 1.0F, -2.0F, -1.0F }, { 0.58F, 0.0F, -2.83F }, { -2.5F, 0.0F, 1.0F }, { -2.5F, 0.0F, 1.0F } }),
			new Channel("right_leg", 0, true, new float[] { 0.0F, 0.25F, 0.4583F, 0.7917F, 0.9583F, 1.0417F }, new float[][] { { 90.0F, 0.0F, 0.0F }, { 90.0F, 0.0F, 0.0F }, { 67.5F, 45.0F, 0.0F }, { 90.0F, -45.0F, 0.0F }, { 90.0F, 0.0F, 0.0F }, { 90.0F, 0.0F, 0.0F } }),
			new Channel("right_leg", 1, true, new float[] { 0.0F, 0.25F, 0.4583F, 0.7917F, 0.9583F, 1.0417F }, new float[][] { { 2.5F, 0.0F, 1.0F }, { 2.0F, 0.0F, 1.0F }, { -1.0F, -2.0F, -1.0F }, { -0.58F, 0.0F, -2.83F }, { 2.5F, 0.0F, 1.0F }, { 2.5F, 0.0F, 1.0F } }));
	public static final Anim IDLE_WATER = new Anim(3.0F, true,
			new Channel("body", 0, true, new float[] { 0.0F, 1.625F, 3.0F }, new float[][] { { 0.0F, 0.0F, 0.0F }, { -10.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F } }),
			new Channel("left_arm", 0, true, new float[] { 0.0F, 2.2083F, 3.0F }, new float[][] { { 0.0F, 0.0F, -22.5F }, { 0.0F, 0.0F, -45.0F }, { 0.0F, 0.0F, -22.5F } }),
			new Channel("left_arm", 1, true, new float[] { 0.0F, 2.2083F, 3.0F }, new float[][] { { -1.0F, 0.0F, 0.0F }, { -1.0F, -0.5F, 0.0F }, { -1.0F, 0.0F, 0.0F } }),
			new Channel("right_arm", 0, true, new float[] { 0.0F, 2.2083F, 3.0F }, new float[][] { { 0.0F, 0.0F, 22.5F }, { 0.0F, 0.0F, 45.0F }, { 0.0F, 0.0F, 22.5F } }),
			new Channel("right_arm", 1, true, new float[] { 0.0F, 2.2083F, 3.0F }, new float[][] { { 1.0F, 0.0F, 0.0F }, { 1.0F, -0.5F, 0.0F }, { 1.0F, 0.0F, 0.0F } }),
			new Channel("left_leg", 0, true, new float[] { 0.0F, 1.0F, 3.0F }, new float[][] { { 22.5F, -22.5F, 0.0F }, { 22.5F, -22.5F, -45.0F }, { 22.5F, -22.5F, 0.0F } }),
			new Channel("left_leg", 1, true, new float[] { 0.0F, 1.0F, 3.0F }, new float[][] { { 0.0F, 0.0F, 1.0F }, { 0.0F, -1.0F, 1.0F }, { 0.0F, 0.0F, 1.0F } }),
			new Channel("right_leg", 0, true, new float[] { 0.0F, 1.0F, 3.0F }, new float[][] { { 22.5F, 22.5F, 0.0F }, { 22.5F, 22.5F, 45.0F }, { 22.5F, 22.5F, 0.0F } }),
			new Channel("right_leg", 1, true, new float[] { 0.0F, 1.0F, 3.0F }, new float[][] { { 0.0F, 0.0F, 1.0F }, { 0.0F, -1.0F, 1.0F }, { 0.0F, 0.0F, 1.0F } }));

}
