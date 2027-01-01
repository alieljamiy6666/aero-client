package net.minecraft.entity.display;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.19.4's display entities (block,
 * item and text displays), made with /summon and changed with /entitydata
 * (1.20's /data), with 1.20.1's NBT: transformation (a 4x4 matrix, or
 * translation, left_rotation, scale, right_rotation; rotations as
 * quaternions or angle and axis), interpolation_duration and
 * interpolation_delay (start_interpolation), billboard (fixed, vertical,
 * horizontal, center), brightness ({block, sky}), view_range, shadow_radius,
 * shadow_strength, width and height (culling), glow_color_override. They
 * don't move, collide or take damage; they're drawn by RenderDisplay.
 */
public abstract class EntityDisplay extends Entity {
	/** What the client draws, as NBT (see {@link #state()}). */
	private static final DataParameter<NBTTagCompound> STATE = EntityDataManager.<NBTTagCompound>createKey(6, DataSerializers.field_192734_n);
	public static final String[] BILLBOARDS = { "fixed", "vertical", "horizontal", "center" };

	public Transform transformation = new Transform();
	public int interpolationDuration, interpolationDelay;
	/** Bumped when interpolation_delay (start_interpolation) is set, so the client restarts its interpolation. */
	private int interpolationStarts;
	public int billboard;
	/** The brightness override: block << 4 | sky, or -1. */
	public int brightness = -1;
	public float viewRange = 1.0F, shadowRadius, shadowStrength = 1.0F, displayWidth, displayHeight;
	public int glowColorOverride = -1;

	// client: what's drawn, interpolated
	public Transform from = new Transform(), to = new Transform();
	public float fromShadowRadius, toShadowRadius, fromShadowStrength = 1.0F, toShadowStrength = 1.0F;
	public int clientTicks, interpolationStart, clientDuration;
	private int lastStarts = -1;
	private boolean hasState, pushed;

	public EntityDisplay(World worldIn) {
		super(worldIn);
		this.noClip = true;
		this.setNoGravity(true);
		this.setSize(0.0F, 0.0F);
	}

	protected void entityInit() {
		this.dataManager.register(STATE, new NBTTagCompound());
	}

	public void onUpdate() {
		// (1.20: displays don't move; the client counts ticks for interpolation)
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;
		this.prevRotationYaw = this.rotationYaw;
		this.prevRotationPitch = this.rotationPitch;
		++this.clientTicks;

		if (!this.world.isRemote && !this.pushed) {
			this.pushState();
		}
	}

	public boolean canBeCollidedWith() {
		return false;
	}

	public boolean canBePushed() {
		return false;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		return false;
	}

	public boolean isImmuneToExplosions() {
		return true;
	}

	/** 1.20: seen out to 64 blocks times view_range (and the entity distance setting). */
	public boolean isInRangeToRenderDist(double distance) {
		double d = 64.0D * (double) this.viewRange * getRenderDistanceWeight();
		return distance < d * d;
	}

	/** (1.20.1 displays don't glide between positions: they jump) */
	public void setPositionAndRotationDirect(double x, double y, double z, float yaw, float pitch, int posRotationIncrements, boolean teleport) {
		this.setPosition(x, y, z);
		this.setRotation(yaw, pitch);
	}

	/** For culling: width x height around the entity (0 = never culled). */
	public AxisAlignedBB getRenderBoundingBox() {
		float w = this.displayWidth / 2.0F;
		return new AxisAlignedBB(this.posX - w, this.posY, this.posZ - w, this.posX + w, this.posY + this.displayHeight, this.posZ + w);
	}

	// ---------------------------------------------------------------- NBT (1.20.1's)

	protected void readEntityFromNBT(NBTTagCompound tag) {
		if (tag.hasKey("transformation")) {
			Transform t = Transform.read(tag.getTag("transformation"));

			if (t != null) {
				this.transformation = t;
			}
		}

		if (tag.hasKey("interpolation_duration", 99)) {
			this.interpolationDuration = tag.getInteger("interpolation_duration");
		}

		for (String k : new String[] { "interpolation_delay", "start_interpolation" }) {
			if (tag.hasKey(k, 99)) {
				this.interpolationDelay = tag.getInteger(k);
				++this.interpolationStarts;
			}
		}

		if (tag.hasKey("billboard", 8)) {
			String b = tag.getString("billboard");

			for (int i = 0; i < BILLBOARDS.length; ++i) {
				if (BILLBOARDS[i].equals(b)) {
					this.billboard = i;
				}
			}
		}

		if (tag.hasKey("brightness", 10)) {
			NBTTagCompound b = tag.getCompoundTag("brightness");
			this.brightness = Math.max(0, Math.min(15, b.getInteger("block"))) << 4 | Math.max(0, Math.min(15, b.getInteger("sky")));
		} else if (tag.hasKey("brightness")) {
			this.brightness = -1;
		}

		if (tag.hasKey("view_range", 99)) {
			this.viewRange = tag.getFloat("view_range");
		}

		if (tag.hasKey("shadow_radius", 99)) {
			this.shadowRadius = Math.max(0.0F, Math.min(64.0F, tag.getFloat("shadow_radius")));
		}

		if (tag.hasKey("shadow_strength", 99)) {
			this.shadowStrength = tag.getFloat("shadow_strength");
		}

		if (tag.hasKey("width", 99)) {
			this.displayWidth = tag.getFloat("width");
		}

		if (tag.hasKey("height", 99)) {
			this.displayHeight = tag.getFloat("height");
		}

		if (tag.hasKey("glow_color_override", 99)) {
			this.glowColorOverride = tag.getInteger("glow_color_override");
		}

		this.readDisplay(tag);
		this.pushState();
	}

	protected void writeEntityToNBT(NBTTagCompound tag) {
		tag.setTag("transformation", this.transformation.write());
		tag.setInteger("interpolation_duration", this.interpolationDuration);
		tag.setInteger("interpolation_delay", this.interpolationDelay);
		tag.setString("billboard", BILLBOARDS[this.billboard]);

		if (this.brightness >= 0) {
			NBTTagCompound b = new NBTTagCompound();
			b.setInteger("block", this.brightness >> 4);
			b.setInteger("sky", this.brightness & 15);
			tag.setTag("brightness", b);
		}

		tag.setFloat("view_range", this.viewRange);
		tag.setFloat("shadow_radius", this.shadowRadius);
		tag.setFloat("shadow_strength", this.shadowStrength);
		tag.setFloat("width", this.displayWidth);
		tag.setFloat("height", this.displayHeight);
		tag.setInteger("glow_color_override", this.glowColorOverride);
		this.writeDisplay(tag);
	}

	/** The kind's own 1.20 NBT (block_state, item, text...). */
	protected abstract void readDisplay(NBTTagCompound tag);

	protected abstract void writeDisplay(NBTTagCompound tag);

	/** The kind's own drawing state, for the client. */
	protected abstract void writeClientState(NBTTagCompound s);

	protected abstract void readClientState(NBTTagCompound s);

	// ---------------------------------------------------------------- to the client

	protected void pushState() {
		if (this.world.isRemote) {
			return;
		}

		NBTTagCompound s = new NBTTagCompound();
		s.setTag("t", this.transformation.write());
		s.setInteger("dur", this.interpolationDuration);
		s.setInteger("delay", this.interpolationDelay);
		s.setInteger("starts", this.interpolationStarts);
		s.setByte("bb", (byte) this.billboard);
		s.setInteger("light", this.brightness);
		s.setFloat("view", this.viewRange);
		s.setFloat("sr", this.shadowRadius);
		s.setFloat("ss", this.shadowStrength);
		s.setFloat("w", this.displayWidth);
		s.setFloat("h", this.displayHeight);
		s.setInteger("glow", this.glowColorOverride);
		this.writeClientState(s);
		this.dataManager.set(STATE, s);
		this.pushed = true;
	}

	public void notifyDataManagerChange(DataParameter<?> key) {
		super.notifyDataManagerChange(key);

		if (STATE.equals(key) && this.world.isRemote) {
			NBTTagCompound s = this.dataManager.get(STATE);

			if (s.hasNoTags()) {
				return;
			}

			float progress = this.progress(0.0F);
			Transform now = Transform.lerp(this.from, this.to, progress);
			float sr = this.fromShadowRadius + (this.toShadowRadius - this.fromShadowRadius) * progress;
			float ss = this.fromShadowStrength + (this.toShadowStrength - this.fromShadowStrength) * progress;
			Transform t = Transform.read(s.getTag("t"));
			this.interpolationDuration = this.clientDuration = s.getInteger("dur");
			int starts = s.getInteger("starts");

			if (starts != this.lastStarts) {
				// (1.20: setting interpolation_delay starts the interpolation that many ticks from now)
				this.interpolationStart = this.clientTicks + s.getInteger("delay");
				this.lastStarts = starts;
			}

			boolean first = !this.hasState;
			this.hasState = true;

			if (this.clientDuration > 0 && !first) {
				this.from = now;
				this.fromShadowRadius = sr;
				this.fromShadowStrength = ss;
			} else {
				this.from = t;
				this.fromShadowRadius = s.getFloat("sr");
				this.fromShadowStrength = s.getFloat("ss");
			}

			this.to = t == null ? new Transform() : t;
			this.toShadowRadius = s.getFloat("sr");
			this.toShadowStrength = s.getFloat("ss");
			this.billboard = s.getByte("bb");
			this.brightness = s.getInteger("light");
			this.viewRange = s.getFloat("view");
			this.displayWidth = s.getFloat("w");
			this.displayHeight = s.getFloat("h");
			this.glowColorOverride = s.getInteger("glow");
			this.ignoreFrustumCheck = this.displayWidth == 0.0F || this.displayHeight == 0.0F; // (1.20: no culling then)
			this.readClientState(s);
		}
	}

	/** How far the interpolation is (1.20.1's calculateInterpolationProgress). */
	public float progress(float partialTicks) {
		if (this.clientDuration <= 0) {
			return 1.0F;
		}

		float f = ((float) (this.clientTicks - this.interpolationStart) + partialTicks) / (float) this.clientDuration;
		return f < 0.0F ? 0.0F : f > 1.0F ? 1.0F : f;
	}

	// ---------------------------------------------------------------- transformations

	/** 1.20's com.mojang.math.Transformation: a matrix, or translation x left rotation x scale x right rotation. */
	public static class Transform {
		public float[] t = { 0.0F, 0.0F, 0.0F }, l = { 0.0F, 0.0F, 0.0F, 1.0F }, s = { 1.0F, 1.0F, 1.0F }, r = { 0.0F, 0.0F, 0.0F, 1.0F };
		/** Given as a matrix (row-major), or null. */
		public float[] matrix;

		static float num(NBTBase b) {
			// (any number: 1, 1b, 1.0f, 1.0d...)
			if (b == null || b.getId() < 1 || b.getId() > 6) {
				return 0.0F;
			}

			try {
				return Float.parseFloat(b.toString().replaceAll("[bBsSlLfFdD]$", ""));
			} catch (NumberFormatException e) {
				return 0.0F;
			}
		}

		static float[] floats(NBTBase b, int n) {
			if (!(b instanceof NBTTagList) || ((NBTTagList) b).tagCount() != n) {
				return null;
			}

			float[] f = new float[n];

			for (int i = 0; i < n; ++i) {
				f[i] = num(((NBTTagList) b).get(i));
			}

			return f;
		}

		/** A quaternion [x, y, z, w], or {angle, axis: [x, y, z]}. */
		static float[] rotation(NBTBase b) {
			if (b instanceof NBTTagCompound) {
				NBTTagCompound c = (NBTTagCompound) b;
				float[] axis = floats(c.getTag("axis"), 3);

				if (axis == null) {
					return null;
				}

				float len = (float) Math.sqrt(axis[0] * axis[0] + axis[1] * axis[1] + axis[2] * axis[2]);
				float a = c.getFloat("angle") / 2.0F, sn = len == 0.0F ? 0.0F : (float) Math.sin(a) / len;
				return new float[] { axis[0] * sn, axis[1] * sn, axis[2] * sn, (float) Math.cos(a) };
			}

			float[] q = floats(b, 4);
			return q == null ? null : normalize(q);
		}

		static float[] normalize(float[] q) {
			float n = (float) Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]);
			return n == 0.0F ? new float[] { 0.0F, 0.0F, 0.0F, 1.0F } : new float[] { q[0] / n, q[1] / n, q[2] / n, q[3] / n };
		}

		public static Transform read(NBTBase b) {
			Transform x = new Transform();

			if (b instanceof NBTTagList) {
				float[] m = floats(b, 16);

				if (m == null) {
					return null;
				}

				x.matrix = m;
				return x;
			}

			if (!(b instanceof NBTTagCompound)) {
				return null;
			}

			NBTTagCompound c = (NBTTagCompound) b;
			float[] t = floats(c.getTag("translation"), 3), s = floats(c.getTag("scale"), 3);
			float[] l = rotation(c.getTag("left_rotation")), r = rotation(c.getTag("right_rotation"));

			if (t == null || s == null || l == null || r == null) {
				return null; // (1.20 needs all four)
			}

			x.t = t;
			x.s = s;
			x.l = l;
			x.r = r;
			return x;
		}

		static NBTTagList list(float... f) {
			NBTTagList l = new NBTTagList();

			for (float v : f) {
				l.appendTag(new NBTTagFloat(v));
			}

			return l;
		}

		public NBTBase write() {
			if (this.matrix != null) {
				return list(this.matrix);
			}

			NBTTagCompound c = new NBTTagCompound();
			c.setTag("translation", list(this.t));
			c.setTag("left_rotation", list(this.l));
			c.setTag("scale", list(this.s));
			c.setTag("right_rotation", list(this.r));
			return c;
		}

		static float[] rot(float[] q) {
			float x = q[0], y = q[1], z = q[2], w = q[3];
			return new float[] { 1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 0,
					2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w), 0,
					2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y), 0, 0, 0, 0, 1 };
		}

		static float[] mul(float[] a, float[] b) {
			float[] o = new float[16];

			for (int i = 0; i < 4; ++i) {
				for (int j = 0; j < 4; ++j) {
					float v = 0.0F;

					for (int k = 0; k < 4; ++k) {
						v += a[i * 4 + k] * b[k * 4 + j];
					}

					o[i * 4 + j] = v;
				}
			}

			return o;
		}

		/** Row-major 4x4. */
		public float[] toMatrix() {
			if (this.matrix != null) {
				return this.matrix;
			}

			float[] t = { 1, 0, 0, this.t[0], 0, 1, 0, this.t[1], 0, 0, 1, this.t[2], 0, 0, 0, 1 };
			float[] s = { this.s[0], 0, 0, 0, 0, this.s[1], 0, 0, 0, 0, this.s[2], 0, 0, 0, 0, 1 };
			return mul(mul(mul(t, rot(this.l)), s), rot(this.r));
		}

		/** For GlStateManager.multMatrix (column-major). */
		public float[] toGl() {
			float[] m = this.toMatrix(), o = new float[16];

			for (int r = 0; r < 4; ++r) {
				for (int c = 0; c < 4; ++c) {
					o[c * 4 + r] = m[r * 4 + c];
				}
			}

			return o;
		}

		static float[] lerp(float[] a, float[] b, float f) {
			float[] o = new float[a.length];

			for (int i = 0; i < a.length; ++i) {
				o[i] = a[i] + (b[i] - a[i]) * f;
			}

			return o;
		}

		static float[] slerp(float[] a, float[] b, float f) {
			float dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3];
			float[] bb = dot < 0.0F ? new float[] { -b[0], -b[1], -b[2], -b[3] } : b;
			dot = Math.abs(dot);

			if (dot > 0.9995F) {
				return normalize(lerp(a, bb, f));
			}

			double th = Math.acos(dot), sn = Math.sin(th);
			float wa = (float) (Math.sin((1.0F - f) * th) / sn), wb = (float) (Math.sin(f * th) / sn);
			return new float[] { a[0] * wa + bb[0] * wb, a[1] * wa + bb[1] * wb, a[2] * wa + bb[2] * wb, a[3] * wa + bb[3] * wb };
		}

		/** Between two transformations (1.20: the parts in turn; matrices element by element). */
		public static Transform lerp(Transform a, Transform b, float f) {
			if (f >= 1.0F || a == null) {
				return b;
			}

			if (f <= 0.0F) {
				return a;
			}

			Transform x = new Transform();

			if (a.matrix != null || b.matrix != null) {
				x.matrix = lerp(a.toMatrix(), b.toMatrix(), f);
				return x;
			}

			x.t = lerp(a.t, b.t, f);
			x.s = lerp(a.s, b.s, f);
			x.l = slerp(a.l, b.l, f);
			x.r = slerp(a.r, b.r, f);
			return x;
		}
	}
}
