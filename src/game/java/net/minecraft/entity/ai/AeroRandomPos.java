package net.minecraft.entity.ai;

import javax.annotation.Nullable;

import com.google.common.base.Predicate;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.entity.EntityCreature;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Aero Client (Minecraft 1.20): 1.20's DefaultRandomPos.getPosTowards, used by
 * turtles going home or travelling and by dolphins leading to treasure: 10
 * random spots within {@code xz} blocks (and {@code y} up or down), in the
 * direction of the target (within {@code maxAngle} radians either side), and
 * the one the mob likes best ({@link EntityCreature#getBlockPathWeight}) of
 * those it accepts.
 */
public final class AeroRandomPos {
	private AeroRandomPos() {
	}

	@Nullable
	public static Vec3d towards(EntityCreature mob, int xz, int y, Vec3d target, double maxAngle,
			Predicate<BlockPos> accept) {
		EaglercraftRandom r = mob.getRNG();
		double dx = target.xCoord - mob.posX;
		double dz = target.zCoord - mob.posZ;
		double dir = MathHelper.atan2(dz, dx) - (Math.PI / 2D);
		BlockPos best = null;
		float bestWeight = Float.NEGATIVE_INFINITY;
		BlockPos here = new BlockPos(mob);

		for (int i = 0; i < 10; ++i) {
			// (1.20's generateRandomDirectionWithinRadians)
			double a = dir + (double) (2.0F * r.nextFloat() - 1.0F) * maxAngle;
			double d = Math.sqrt(r.nextDouble()) * (double) MathHelper.SQRT_2 * (double) xz;
			double ox = -d * Math.sin(a);
			double oz = d * Math.cos(a);

			if (Math.abs(ox) > (double) xz || Math.abs(oz) > (double) xz) {
				continue;
			}

			int oy = r.nextInt(2 * y + 1) - y;
			BlockPos p = here.add(ox, (double) oy, oz);

			if (p.getY() < 0 || p.getY() > 255 || !accept.apply(p)) {
				continue;
			}

			float w = mob.getBlockPathWeight(p);

			if (w > bestWeight) {
				bestWeight = w;
				best = p;
			}
		}

		return best == null ? null : new Vec3d((double) best.getX() + 0.5D, (double) best.getY(), (double) best.getZ() + 0.5D);
	}
}
