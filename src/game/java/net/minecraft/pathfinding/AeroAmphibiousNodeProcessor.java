package net.minecraft.pathfinding;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;

/**
 * Aero Client (Minecraft 1.20): 1.20's AmphibiousNodeEvaluator, for mobs that
 * swim and walk (axolotls, frogs). Like walking, plus swimming up and down
 * through water, so one path can cross a lake and climb out onto land. Water
 * costs nothing and land a little, so they keep to water when they can; water
 * next to a wall costs more, so they swim away from walls.
 */
public class AeroAmphibiousNodeProcessor extends WalkNodeProcessor {
	/** (frogs: deep water costs a little more) */
	boolean prefersShallowSwimming;
	private float oldWalkableCost;
	private float oldWaterBorderCost;

	public AeroAmphibiousNodeProcessor(boolean prefersShallowSwimming) {
		this.prefersShallowSwimming = prefersShallowSwimming;
	}

	public void initProcessor(IBlockAccess sourceIn, EntityLiving mob) {
		super.initProcessor(sourceIn, mob);
		mob.setPathPriority(PathNodeType.WATER, 0.0F);
		this.oldWalkableCost = mob.getPathPriority(PathNodeType.WALKABLE);
		mob.setPathPriority(PathNodeType.WALKABLE, 6.0F);
		this.oldWaterBorderCost = mob.getPathPriority(PathNodeType.WATER_BORDER);
		mob.setPathPriority(PathNodeType.WATER_BORDER, 4.0F);
	}

	public void postProcess() {
		this.entity.setPathPriority(PathNodeType.WALKABLE, this.oldWalkableCost);
		this.entity.setPathPriority(PathNodeType.WATER_BORDER, this.oldWaterBorderCost);
		super.postProcess();
	}

	public PathPoint getStart() {
		if (!this.entity.isInWater()) {
			return super.getStart();
		}

		AxisAlignedBB bb = this.entity.getEntityBoundingBox();
		return this.openPoint(MathHelper.floor(bb.minX), MathHelper.floor(bb.minY + 0.5D), MathHelper.floor(bb.minZ));
	}

	/** (1.12 hands in a block's centre, y + 0.5: the target is that block) */
	public PathPoint getPathPointToCoords(double x, double y, double z) {
		return this.openPoint(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
	}

	public int findPathOptions(PathPoint[] pathOptions, PathPoint currentPoint, PathPoint targetPoint, float maxDistance) {
		int i = super.findPathOptions(pathOptions, currentPoint, targetPoint, maxDistance);
		PathNodeType here = this.getPathNodeType(this.entity, currentPoint.xCoord, currentPoint.yCoord, currentPoint.zCoord);

		// (swimming up and down)
		if (here == PathNodeType.WATER || here == PathNodeType.WATER_BORDER) {
			for (EnumFacing f : new EnumFacing[] { EnumFacing.UP, EnumFacing.DOWN }) {
				PathPoint p = this.waterPoint(currentPoint.xCoord, currentPoint.yCoord + f.getFrontOffsetY(), currentPoint.zCoord);

				if (p != null && !p.visited && p.distanceTo(targetPoint) < maxDistance && i < pathOptions.length) {
					pathOptions[i++] = p;
				}
			}
		}

		for (int k = 0; k < i; ++k) {
			PathPoint p = pathOptions[k];

			if (p.nodeType == PathNodeType.WATER && this.prefersShallowSwimming
					&& p.yCoord < this.entity.world.getSeaLevel() - 10) {
				p.costMalus += 1.0F;
			}
		}

		return i;
	}

	private PathPoint waterPoint(int x, int y, int z) {
		PathNodeType t = this.getPathNodeType(this.entity, x, y, z);

		if (t != PathNodeType.WATER) {
			return null; // (1.20: straight up or down only away from walls)
		}

		float f = this.entity.getPathPriority(t);

		if (f < 0.0F) {
			return null;
		}

		PathPoint p = this.openPoint(x, y, z);
		p.nodeType = t;
		p.costMalus = Math.max(p.costMalus, f);
		return p;
	}

	public PathNodeType getPathNodeType(IBlockAccess blockaccessIn, int x, int y, int z) {
		PathNodeType t = this.getPathNodeTypeRaw(blockaccessIn, x, y, z);

		if (t == PathNodeType.WATER) {
			for (EnumFacing f : EnumFacing.values()) {
				if (this.getPathNodeTypeRaw(blockaccessIn, x + f.getFrontOffsetX(), y + f.getFrontOffsetY(),
						z + f.getFrontOffsetZ()) == PathNodeType.BLOCKED) {
					return PathNodeType.WATER_BORDER;
				}
			}

			return PathNodeType.WATER;
		}

		return super.getPathNodeType(blockaccessIn, x, y, z);
	}
}
