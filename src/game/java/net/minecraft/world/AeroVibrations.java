package net.minecraft.world;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Aero Client (Minecraft 1.20): vibrations (1.20's game events), heard by sculk
 * sensors, sculk shriekers and the warden.
 * <p>
 * Whatever happens (a step, a block placed or broken, a door opened, an item
 * eaten, a mob hurt, an explosion...) is recorded with its frequency (1 to 15,
 * as in 1.20). Each tick the listeners look at what was recorded the tick
 * before: the closest one in range that isn't behind wool travels to them (a
 * tick per block, with its particle) and then sets them off. Sneaking hides
 * steps, landing and shooting; anything to do with wool or carpet (breaking or
 * placing it, walking on it, a wool item landing) makes no vibration.
 */
public final class AeroVibrations {
	public static final int STEP = 1, SWIM = 1, FLAP = 1;
	public static final int PROJECTILE_LAND = 2, HIT_GROUND = 2, SPLASH = 2;
	public static final int ITEM_INTERACT_FINISH = 3, PROJECTILE_SHOOT = 3, INSTRUMENT_PLAY = 3;
	public static final int ENTITY_ACTION = 4, ELYTRA_GLIDE = 4, UNEQUIP = 4;
	public static final int DISMOUNT = 5, EQUIP = 5;
	public static final int ENTITY_INTERACT = 6, SHEAR = 6, ENTITY_MOUNT = 6;
	public static final int ENTITY_DAMAGE = 7;
	public static final int DRINK = 8, EAT = 8;
	public static final int CONTAINER_CLOSE = 9, BLOCK_CLOSE = 9, BLOCK_DEACTIVATE = 9, BLOCK_DETACH = 9;
	public static final int CONTAINER_OPEN = 10, BLOCK_OPEN = 10, BLOCK_ACTIVATE = 10, BLOCK_ATTACH = 10, PRIME_FUSE = 10,
			NOTE_BLOCK_PLAY = 10;
	public static final int BLOCK_CHANGE = 11;
	public static final int BLOCK_DESTROY = 12, FLUID_PICKUP = 12;
	public static final int BLOCK_PLACE = 13, FLUID_PLACE = 13;
	public static final int ENTITY_PLACE = 14, LIGHTNING_STRIKE = 14, TELEPORT = 14;
	public static final int ENTITY_DIE = 15, EXPLODE = 15;
	/** Not vibrations sensors hear: a sculk sensor clicking (for shriekers) and a shriek (for wardens). */
	public static final int SENSOR_CLICK = -1, SHRIEK = -2;

	/** Kinds that sneaking hides (1.20's ignore_vibrations_sneaking). */
	private static final int SNEAK_STEP = 1, SNEAK_LAND = 2, SNEAK_SHOOT = 3;

	public static final class Event {
		public final double x, y, z;
		public final BlockPos pos;
		public final int frequency;
		@Nullable
		public final Entity source, owner;

		/** Aero Client (Minecraft 1.20): made sneaking, so not heard (but listeners count it for Sneak 100). */
		public boolean sneaky;

		Event(double x, double y, double z, int frequency, Entity source, Entity owner) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.pos = new BlockPos(x, y, z);
			this.frequency = frequency;
			this.source = source;
			this.owner = owner;
		}
	}

	/** Something that hears vibrations (keeps one {@link Travelling} at a time). */
	public interface Listener {
		Vec3d aeroListenPos();

		int aeroListenRange();

		boolean aeroCanHear(World world, Event e);

		void aeroHear(World world, Event e, float distance);

		/** 1.20's canTriggerAvoidVibration: sculk sensors and wardens (not shriekers). */
		default boolean aeroCanTriggerAvoidVibration() {
			return false;
		}
	}

	/** A vibration on its way to a listener. */
	public static final class Travelling {
		public final Event event;
		public final float distance;
		public int ticksLeft;

		Travelling(Event event, float distance) {
			this.event = event;
			this.distance = distance;
			this.ticksLeft = MathHelper.floor(distance);
		}
	}

	private AeroVibrations() {
	}

	static void nextTick(World world) {
		List<Event> l = world.aeroVibrationsPrev;
		world.aeroVibrationsPrev = world.aeroVibrations;
		l.clear();
		world.aeroVibrations = l;
	}

	public static void emit(World world, Entity source, int frequency) {
		if (source != null) {
			emit(world, source.posX, source.posY, source.posZ, frequency, source, null);
		}
	}

	public static void emit(World world, BlockPos pos, int frequency, @Nullable Entity source, @Nullable IBlockState affected) {
		if (affected != null && dampens(affected.getBlock())) {
			return;
		}

		emit(world, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, frequency, source, null);
	}

	/** Records a vibration (on the server; nothing on the client). */
	public static void emit(World world, double x, double y, double z, int frequency, @Nullable Entity source,
			@Nullable IBlockState affected) {
		if (world == null || world.isRemote || world.aeroVibrations.size() >= 512) {
			return;
		}

		if (affected != null && dampens(affected.getBlock())) {
			return;
		}

		Entity owner = null;

		if (source != null) {
			if (source instanceof EntityPlayer && ((EntityPlayer) source).isSpectator()) {
				return;
			}

			int sneak = sneakKind(frequency);

			if (sneak != 0 && source.isSneaking() && !(source instanceof EntityItem)) {
				// (1.20: a listener that would have heard it gives the player Sneak 100)
				if (source instanceof EntityPlayer) {
					Event e = new Event(x, y, z, frequency, source, source);
					e.sneaky = true;
					world.aeroVibrations.add(e);
				}

				return;
			}

			if (source instanceof EntityItem && dampensItem(((EntityItem) source).getEntityItem())) {
				return;
			}

			owner = ownerOf(source);
		}

		world.aeroVibrations.add(new Event(x, y, z, frequency, source, owner));
	}

	private static int sneakKind(int f) {
		return f == STEP ? SNEAK_STEP : f == HIT_GROUND ? SNEAK_LAND : f == PROJECTILE_SHOOT ? SNEAK_SHOOT : 0;
	}

	/** The one who threw or shot a projectile (or null). */
	@Nullable
	public static Entity ownerOf(Entity e) {
		if (e instanceof EntityArrow) {
			return ((EntityArrow) e).shootingEntity;
		}

		if (e instanceof EntityThrowable) {
			return ((EntityThrowable) e).getThrower();
		}

		if (e instanceof EntityFireball) {
			return ((EntityFireball) e).shootingEntity;
		}

		return null;
	}

	/** 1.20's dampens_vibrations: wool and carpets. */
	public static boolean dampens(Block b) {
		return b == Blocks.WOOL || b == Blocks.CARPET;
	}

	private static boolean dampensItem(ItemStack s) {
		Item i = s.getItem();
		return i == Item.getItemFromBlock(Blocks.WOOL) || i == Item.getItemFromBlock(Blocks.CARPET);
	}

	/**
	 * Lets {@code l} (with no vibration on its way yet) pick the closest
	 * vibration from last tick it can hear, and sends it on its way (with its
	 * particle). Returns it, or null.
	 */
	@Nullable
	public static Travelling listen(World world, Listener l) {
		List<Event> events = world.aeroVibrationsPrev;

		if (events.isEmpty()) {
			return null;
		}

		Vec3d at = l.aeroListenPos();
		double range = l.aeroListenRange();
		Event best = null;
		double bestD = Double.MAX_VALUE;

		for (int i = 0, n = events.size(); i < n; i++) {
			Event e = events.get(i);
			double dx = e.x - at.xCoord, dy = e.y - at.yCoord, dz = e.z - at.zCoord;
			double d = dx * dx + dy * dy + dz * dz;

			if (e.sneaky) {
				// Aero Client (Minecraft 1.20): Sneak 100, a vibration this listener would have heard
				if (l.aeroCanTriggerAvoidVibration() && d <= range * range && l.aeroCanHear(world, e)
						&& !occluded(world, e.x, e.y, e.z, at.xCoord, at.yCoord, at.zCoord)) {
					net.minecraft.advancements.critereon.AeroEventTrigger.fire((EntityPlayer) e.source, "adventure/avoid_vibration");
				}

				continue;
			}

			if (d > range * range || d >= bestD) {
				continue;
			}

			if (!l.aeroCanHear(world, e) || occluded(world, e.x, e.y, e.z, at.xCoord, at.yCoord, at.zCoord)) {
				continue;
			}

			best = e;
			bestD = d;
		}

		if (best == null) {
			return null;
		}

		Travelling t = new Travelling(best, (float) Math.sqrt(bestD));

		if (world instanceof WorldServer) {
			// the vibration particle: from where it happened to the listener
			int ticks = Math.max(1, t.ticksLeft);
			((WorldServer) world).spawnParticle(EnumParticleTypes.VIBRATION, true, best.x, best.y, best.z, 1, 0.0D, 0.0D,
					0.0D, 0.0D, MathHelper.floor(at.xCoord * 16.0D), MathHelper.floor(at.yCoord * 16.0D),
					MathHelper.floor(at.zCoord * 16.0D), ticks);
		}

		return t;
	}

	/**
	 * Ticks a vibration on its way: when it arrives (and the listener can still
	 * hear it) the listener gets it. Returns what's still on its way (null when
	 * done).
	 */
	@Nullable
	public static Travelling tick(World world, Listener l, @Nullable Travelling t) {
		if (t == null) {
			return listen(world, l);
		}

		if (--t.ticksLeft > 0) {
			return t;
		}

		l.aeroHear(world, t.event, t.distance);
		return null;
	}

	/**
	 * Sends a vibration on its way to {@code l} at once (a sculk sensor stepped
	 * on), with its particle.
	 */
	public static Travelling force(World world, Listener l, double x, double y, double z, int frequency, Entity source) {
		Event e = new Event(x, y, z, frequency, source, source == null ? null : ownerOf(source));
		Vec3d at = l.aeroListenPos();
		double dx = x - at.xCoord, dy = y - at.yCoord, dz = z - at.zCoord;
		Travelling t = new Travelling(e, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));

		if (world instanceof WorldServer) {
			((WorldServer) world).spawnParticle(EnumParticleTypes.VIBRATION, true, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D,
					MathHelper.floor(at.xCoord * 16.0D), MathHelper.floor(at.yCoord * 16.0D),
					MathHelper.floor(at.zCoord * 16.0D), Math.max(1, t.ticksLeft));
		}

		return t;
	}

	/**
	 * After a player used a block or an item on one (on the server): a block
	 * placed (13), or the clicked block opened (10), closed (9) or changed (11).
	 */
	public static void afterUse(World world, Entity player, BlockPos pos, IBlockState before, BlockPos side,
			IBlockState beforeSide) {
		IBlockState now = actual(world, pos), nowSide = actual(world, side);

		if (now != before) {
			if (now.getBlock() == before.getBlock()) {
				emit(world, pos, openClose(before, now), player, now);
			} else if (now.getMaterial() != net.minecraft.block.material.Material.AIR
					&& before.getMaterial().isReplaceable()) {
				// (placed where tall grass, snow or water was)
				emit(world, pos, BLOCK_PLACE, player, now);
			} else {
				// (tilled, stripped, made a path, a cake eaten...)
				emit(world, pos, BLOCK_CHANGE, player, now.getMaterial() == net.minecraft.block.material.Material.AIR ? before : now);
			}
		} else if (nowSide != beforeSide && nowSide.getMaterial() != net.minecraft.block.material.Material.AIR) {
			emit(world, side, BLOCK_PLACE, player, nowSide);
		}
	}

	public static IBlockState actual(World world, BlockPos pos) {
		IBlockState s = world.getBlockState(pos);

		try {
			return s.getActualState(world, pos);
		} catch (RuntimeException e) {
			return s;
		}
	}

	private static int openClose(IBlockState before, IBlockState now) {
		for (net.minecraft.block.properties.IProperty<?> p : now.getPropertyNames()) {
			String n = p.getName();

			if (("open".equals(n) || "powered".equals(n)) && p.getValueClass() == Boolean.class) {
				Object a = before.getValue(p), b = now.getValue(p);

				if (!a.equals(b)) {
					return Boolean.TRUE.equals(b) ? BLOCK_OPEN : BLOCK_CLOSE;
				}
			}
		}

		return BLOCK_CHANGE;
	}

	/** Whether wool is in the way (1.20 checks the line between the two blocks' middles). */
	public static boolean occluded(World world, double x0, double y0, double z0, double x1, double y1, double z1) {
		int bx = MathHelper.floor(x0), by = MathHelper.floor(y0), bz = MathHelper.floor(z0);
		int ex = MathHelper.floor(x1), ey = MathHelper.floor(y1), ez = MathHelper.floor(z1);
		double sx = bx + 0.5D, sy = by + 0.5D, sz = bz + 0.5D;
		double dx = ex + 0.5D - sx, dy = ey + 0.5D - sy, dz = ez + 0.5D - sz;
		int stepX = dx > 0 ? 1 : dx < 0 ? -1 : 0, stepY = dy > 0 ? 1 : dy < 0 ? -1 : 0, stepZ = dz > 0 ? 1 : dz < 0 ? -1 : 0;
		double tdx = stepX == 0 ? Double.MAX_VALUE : Math.abs(1.0D / dx), tdy = stepY == 0 ? Double.MAX_VALUE : Math.abs(1.0D / dy),
				tdz = stepZ == 0 ? Double.MAX_VALUE : Math.abs(1.0D / dz);
		double tmx = stepX == 0 ? Double.MAX_VALUE : tdx * 0.5D, tmy = stepY == 0 ? Double.MAX_VALUE : tdy * 0.5D,
				tmz = stepZ == 0 ? Double.MAX_VALUE : tdz * 0.5D;
		int x = bx, y = by, z = bz;

		for (int guard = 0; guard < 200; guard++) {
			if (world.getBlockState(new BlockPos(x, y, z)).getBlock() == Blocks.WOOL) {
				return true;
			}

			if (x == ex && y == ey && z == ez) {
				return false;
			}

			if (tmx < tmy && tmx < tmz) {
				x += stepX;
				tmx += tdx;
			} else if (tmy < tmz) {
				y += stepY;
				tmy += tdy;
			} else {
				z += stepZ;
				tmz += tdz;
			}
		}

		return false;
	}

	/** 1.20's redstone strength for a vibration {@code distance} away in a range of {@code range}. */
	public static int power(float distance, int range) {
		double d = 15.0D / range;
		return Math.max(1, 15 - MathHelper.floor(d * distance));
	}

	/**
	 * The player behind a vibration (for shriekers): the player, the player
	 * riding it, or who threw or shot it.
	 */
	@Nullable
	public static EntityPlayer playerOf(@Nullable Entity e) {
		if (e instanceof EntityPlayer) {
			return (EntityPlayer) e;
		}

		if (e == null) {
			return null;
		}

		Entity p = e.getControllingPassenger();

		if (p instanceof EntityPlayer) {
			return (EntityPlayer) p;
		}

		Entity o = ownerOf(e);

		if (o instanceof EntityPlayer) {
			return (EntityPlayer) o;
		}

		if (e instanceof EntityItem) {
			String thrower = ((EntityItem) e).getThrower();
			return thrower == null ? null : e.world.getPlayerEntityByName(thrower);
		}

		return null;
	}

	/** Whether a living thing makes vibrations wardens care about (not wardens, armor stands, spectators...). */
	public static boolean isLivingSource(@Nullable Entity e) {
		return e instanceof EntityLivingBase;
	}
}
