package net.minecraft.pathfinding;

import javax.annotation.Nullable;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;

/**
 * Aero Client (Minecraft 1.20): 1.20's SwimNodeEvaluator. Like 1.12's swimming
 * paths, plus diagonal steps through open water, and (for dolphins,
 * {@code allowBreaching}) the air right above the water, so a dolphin short of
 * air can plan a path up to the surface to breathe (1.12's paths stayed under
 * water, so it never came up).
 */
public class AeroSwimNodeProcessor extends NodeProcessor {
	private final boolean allowBreaching;

	public AeroSwimNodeProcessor(boolean allowBreaching) {
		this.allowBreaching = allowBreaching;
	}

	public PathPoint getStart() {
		return this.openPoint(MathHelper.floor(this.entity.getEntityBoundingBox().minX),
				MathHelper.floor(this.entity.getEntityBoundingBox().minY + 0.5D),
				MathHelper.floor(this.entity.getEntityBoundingBox().minZ));
	}

	public PathPoint getPathPointToCoords(double x, double y, double z) {
		return this.openPoint(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
	}

	public int findPathOptions(PathPoint[] pathOptions, PathPoint currentPoint, PathPoint targetPoint, float maxDistance) {
		int i = 0;
		PathPoint[] sides = new PathPoint[6];

		for (EnumFacing f : EnumFacing.values()) {
			PathPoint p = this.acceptedPoint(currentPoint.xCoord + f.getFrontOffsetX(), currentPoint.yCoord + f.getFrontOffsetY(),
					currentPoint.zCoord + f.getFrontOffsetZ());
			sides[f.ordinal()] = p;

			if (this.valid(p, targetPoint, maxDistance)) {
				pathOptions[i++] = p;
			}
		}

		// (1.20: diagonal steps when both sides are open)
		for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
			EnumFacing g = f.rotateY();
			PathPoint p = this.acceptedPoint(currentPoint.xCoord + f.getFrontOffsetX() + g.getFrontOffsetX(), currentPoint.yCoord,
					currentPoint.zCoord + f.getFrontOffsetZ() + g.getFrontOffsetZ());
			PathPoint a = sides[f.ordinal()], b = sides[g.ordinal()];

			if (this.valid(p, targetPoint, maxDistance) && a != null && a.costMalus >= 0.0F && b != null && b.costMalus >= 0.0F
					&& i < pathOptions.length) {
				pathOptions[i++] = p;
			}
		}

		return i;
	}

	private boolean valid(@Nullable PathPoint p, PathPoint target, float maxDistance) {
		return p != null && !p.visited && p.distanceTo(target) < maxDistance;
	}

	@Nullable
	private PathPoint acceptedPoint(int x, int y, int z) {
		PathNodeType t = this.isFree(x, y, z);

		if (this.allowBreaching && t == PathNodeType.BREACH || t == PathNodeType.WATER) {
			float f = this.entity.getPathPriority(t);

			if (f >= 0.0F) {
				PathPoint p = this.openPoint(x, y, z);
				p.nodeType = t;
				p.costMalus = Math.max(p.costMalus, f);

				if (!isWater(this.blockaccess, new BlockPos(x, y, z))) {
					p.costMalus += 8.0F;
				}

				return p;
			}
		}

		return null;
	}

	public PathNodeType getPathNodeType(IBlockAccess blockaccessIn, int x, int y, int z, EntityLiving entitylivingIn,
			int xSize, int ySize, int zSize, boolean canBreakDoorsIn, boolean canEnterDoorsIn) {
		return PathNodeType.WATER;
	}

	public PathNodeType getPathNodeType(IBlockAccess blockaccessIn, int x, int y, int z) {
		return PathNodeType.WATER;
	}

	/** Whether the block is water (or holds water and doesn't get in the way: seagrass, kelp, coral...). */
	static boolean isWater(IBlockAccess world, BlockPos pos) {
		IBlockState s = world.getBlockState(pos);
		return s.getMaterial() == Material.WATER || net.minecraft.block.AeroWaterlogging.isWaterlogged(s)
				&& s.getCollisionBoundingBox(world, pos) == net.minecraft.block.Block.NULL_AABB;
	}

	/** 1.20: WATER when the mob fits in water there; BREACH for air with water right below. */
	private PathNodeType isFree(int x, int y, int z) {
		BlockPos pos = new BlockPos();

		for (int i = x; i < x + this.entitySizeX; ++i) {
			for (int j = y; j < y + this.entitySizeY; ++j) {
				for (int k = z; k < z + this.entitySizeZ; ++k) {
					pos.setPos(i, j, k);
					IBlockState s = this.blockaccess.getBlockState(pos);

					if (s.getMaterial() == Material.AIR && isWater(this.blockaccess, pos.down())) {
						return PathNodeType.BREACH;
					}

					if (!isWater(this.blockaccess, pos)) {
						return PathNodeType.BLOCKED;
					}
				}
			}
		}

		return PathNodeType.WATER;
	}
}
