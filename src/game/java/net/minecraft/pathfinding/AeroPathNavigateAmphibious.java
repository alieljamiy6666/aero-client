package net.minecraft.pathfinding;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): 1.20's AmphibiousPathNavigation, for axolotls
 * and frogs. Paths go through water in three dimensions and over land, so the
 * mob can swim across a lake, climb out and walk on (1.12 only had separate
 * walking and swimming navigators, so these mobs never left the water on their
 * own).
 */
public class AeroPathNavigateAmphibious extends PathNavigateGround {
	public AeroPathNavigateAmphibious(EntityLiving entity, World world, boolean prefersShallowSwimming) {
		super(entity, world);
		((AeroAmphibiousNodeProcessor) this.nodeProcessor).prefersShallowSwimming = prefersShallowSwimming;
	}

	protected PathFinder getPathFinder() {
		this.nodeProcessor = new AeroAmphibiousNodeProcessor(false);
		this.nodeProcessor.setCanEnterDoors(true);
		PathFinder finder = new PathFinder(this.nodeProcessor);
		finder.aeroModernSearch = true;
		return finder;
	}

	/** It can always steer: swimming, walking or falling into water. */
	protected boolean canNavigate() {
		return true;
	}

	protected Vec3d getEntityPosition() {
		return new Vec3d(this.theEntity.posX, this.theEntity.posY + (double) this.theEntity.height * 0.5D,
				this.theEntity.posZ);
	}

	protected void pathFollow() {
		if (!this.theEntity.isInWater()) {
			super.pathFollow();
			return;
		}

		// (in water: like the swimming navigator, in three dimensions)
		Vec3d here = this.getEntityPosition();
		float f = Math.max(this.theEntity.width * this.theEntity.width, 0.36F);

		if (here.squareDistanceTo(this.currentPath.getVectorFromIndex(this.theEntity,
				this.currentPath.getCurrentPathIndex())) < (double) f) {
			this.currentPath.incrementPathIndex();
		}

		for (int j = Math.min(this.currentPath.getCurrentPathIndex() + 6, this.currentPath.getCurrentPathLength() - 1); j > this.currentPath
				.getCurrentPathIndex(); --j) {
			Vec3d next = this.currentPath.getVectorFromIndex(this.theEntity, j);

			if (next.squareDistanceTo(here) <= 36.0D && this.isClearUnderWater(here, next)) {
				this.currentPath.setCurrentPathIndex(j);
				break;
			}
		}

		this.checkForStuck(here);
	}

	/** Whether the mob can swim straight from {@code a} to {@code b} (both under water, nothing between). */
	private boolean isClearUnderWater(Vec3d a, Vec3d b) {
		BlockPos bp = new BlockPos(b.xCoord, b.yCoord + 0.1D, b.zCoord);

		if (this.worldObj.getBlockState(bp).getMaterial() != Material.WATER) {
			return false; // (a point on land: follow the path there)
		}

		RayTraceResult r = this.worldObj.rayTraceBlocks(a,
				new Vec3d(b.xCoord, b.yCoord + (double) this.theEntity.height * 0.5D, b.zCoord), false, true, false);
		return r == null || r.typeOfHit == RayTraceResult.Type.MISS;
	}

	protected boolean isDirectPathBetweenPoints(Vec3d posVec31, Vec3d posVec32, int sizeX, int sizeY, int sizeZ) {
		// (1.20: no shortcuts on land; under water only a clear straight line)
		return this.theEntity.isInWater() && this.isClearUnderWater(posVec31, posVec32);
	}

	public boolean canEntityStandOnPos(BlockPos pos) {
		return this.worldObj.getBlockState(pos.down()).getMaterial() != Material.AIR;
	}

	/**
	 * 1.20's stuck check scales with the mob's speed (a quarter of how far it
	 * would get in 5 seconds), so slow walkers like baby turtles on sand don't
	 * give up their path every 5 seconds.
	 */
	protected double aeroStuckDistanceSq() {
		float speed = this.theEntity.getAIMoveSpeed();
		float f = speed >= 1.0F ? speed : speed * speed;
		float g = f * 100.0F * 0.25F;
		return (double) (g * g);
	}

	public void setCanSwim(boolean canSwim) {
	}
}
