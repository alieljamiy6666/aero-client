package net.minecraft.advancements;

import java.util.List;

import net.minecraft.advancements.critereon.AeroEventTrigger;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemSpyglass;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Aero Client (Minecraft 1.20 batch 16): the checks 1.20 makes on a player
 * every tick for its advancements (using_item with looking_at, location with
 * stepping_on, fall_from_height, ride_entity_in_lava, started_riding), done
 * here and fired as events (see AeroEventTrigger).
 */
public final class AeroAdvancements {
	/** 1.20's heights scaled to 1.12's world (319 -> 255, -59 -> 5). */
	public static final double TOP = 255.0D, BOTTOM = 5.0D;

	private AeroAdvancements() {
	}

	public static void tick(EntityPlayerMP p) {
		// using_item: a spyglass looking at a parrot, a ghast or the ender dragon
		if (p.isHandActive() && p.getActiveItemStack().getItem() instanceof ItemSpyglass) {
			Entity seen = lookingAt(p, 100.0D);

			if (seen != null) {
				ResourceLocation id = EntityList.func_191301_a(seen);
				String n = id == null ? "" : id.getResourcePath();

				if (n.equals("parrot") || n.equals("ghast") || n.equals("ender_dragon")) {
					AeroEventTrigger.fire(p, "adventure/spyglass_at_" + n);
				}
			}
		}

		// location (1.20 checks it every 20 ticks): on powder snow in leather boots
		if (p.ticksExisted % 20 == 0 && net.minecraft.block.AeroBlocks11b.POWDER_SNOW != null
				&& p.getItemStackFromSlot(EntityEquipmentSlot.FEET).getItem() == Items.LEATHER_BOOTS
				&& p.world.getBlockState(new BlockPos(p.posX, p.posY - 0.2D, p.posZ)).getBlock() == net.minecraft.block.AeroBlocks11b.POWDER_SNOW) {
			AeroEventTrigger.fire(p, "adventure/walk_on_powder_snow_with_leather_boots");
		}

		// fall_from_height: from the top of the world to the bottom
		// (flying, riding, swimming or gliding isn't a fall, as in 1.20)
		if (p.capabilities.isFlying || p.isRiding() || p.isInWater() || p.isElytraFlying()) {
			p.aeroFallStartY = Double.NaN;
		} else if (p.fallDistance > 0.0F && Double.isNaN(p.aeroFallStartY)) {
			p.aeroFallStartY = p.posY + p.fallDistance;
		} else if (!Double.isNaN(p.aeroFallStartY) && p.posY > p.aeroFallStartY) {
			p.aeroFallStartY = p.posY; // moved up in the air (a teleport): the fall starts from here
		}

		if (p.onGround || p.fallDistance <= 0.0F) {
			if (!Double.isNaN(p.aeroFallStartY) && p.onGround && p.aeroFallStartY >= TOP && p.posY <= BOTTOM
					&& p.aeroFallStartY - p.posY >= TOP - BOTTOM) {
				AeroEventTrigger.fire(p, "adventure/fall_from_world_height");
			}

			p.aeroFallStartY = Double.NaN;
		}

		// ride_entity_in_lava: a strider carrying the player 50 blocks through the overworld's lava
		Entity v = p.getRidingEntity();

		if (v instanceof net.minecraft.entity.passive.EntityStrider && p.dimension == 0 && v.isInLava()) {
			if (p.aeroLavaRideStart == null) {
				p.aeroLavaRideStart = new Vec3d(v.posX, v.posY, v.posZ);
			} else {
				double dx = v.posX - p.aeroLavaRideStart.xCoord, dz = v.posZ - p.aeroLavaRideStart.zCoord;

				if (dx * dx + dz * dz >= 2500.0D) {
					AeroEventTrigger.fire(p, "nether/ride_strider_in_overworld_lava");
				}
			}
		} else {
			p.aeroLavaRideStart = null;
		}

		// started_riding: getting into a boat a goat is already in
		if (v != p.aeroLastVehicle) {
			if (v instanceof EntityBoat) {
				for (Entity e : v.getPassengers()) {
					if (e instanceof net.minecraft.entity.passive.EntityGoat) {
						AeroEventTrigger.fire(p, "husbandry/ride_a_boat_with_a_goat");
					}
				}
			}

			p.aeroLastVehicle = v;
		}
	}

	/**
	 * 1.20's placed_block criteria 1.12's can't express: The Power of Books (a
	 * chiseled bookshelf placed with a comparator reading it, or a comparator
	 * placed to read one).
	 */
	public static void placed(EntityPlayerMP p, BlockPos pos) {
		net.minecraft.block.state.IBlockState s = p.world.getBlockState(pos);
		net.minecraft.block.Block b = s.getBlock();

		if (b == net.minecraft.block.AeroBlocks.CHISELED_BOOKSHELF) {
			for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.Plane.HORIZONTAL) {
				net.minecraft.block.state.IBlockState c = p.world.getBlockState(pos.offset(f));

				if ((c.getBlock() == net.minecraft.init.Blocks.UNPOWERED_COMPARATOR || c.getBlock() == net.minecraft.init.Blocks.POWERED_COMPARATOR)
						&& c.getValue(net.minecraft.block.BlockHorizontal.FACING) == f.getOpposite()) {
					AeroEventTrigger.fire(p, "adventure/read_power_of_chiseled_bookshelf:chiseled_bookshelf");
				}
			}
		} else if (b == net.minecraft.init.Blocks.UNPOWERED_COMPARATOR || b == net.minecraft.init.Blocks.POWERED_COMPARATOR) {
			net.minecraft.util.EnumFacing f = s.getValue(net.minecraft.block.BlockHorizontal.FACING);

			if (p.world.getBlockState(pos.offset(f)).getBlock() == net.minecraft.block.AeroBlocks.CHISELED_BOOKSHELF) {
				AeroEventTrigger.fire(p, "adventure/read_power_of_chiseled_bookshelf:comparator");
			}
		}
	}

	/**
	 * 1.20's killed_by_crossbow: a pillager (Who's the Pillager Now?), two
	 * phantoms (Two Birds, One Arrow) or five kinds of mob (Arbalistic) killed
	 * by one crossbow arrow.
	 */
	public static void crossbowKills(EntityPlayerMP p, List<net.minecraft.entity.EntityLivingBase> killed) {
		java.util.Set<String> kinds = new java.util.HashSet<String>();
		int phantoms = 0;

		for (net.minecraft.entity.EntityLivingBase e : killed) {
			ResourceLocation id = EntityList.func_191301_a(e);
			String n = id == null ? e.getClass().getName() : id.getResourcePath();
			kinds.add(n);

			if (n.equals("pillager")) {
				AeroEventTrigger.fire(p, "adventure/whos_the_pillager_now");
			} else if (n.equals("phantom")) {
				++phantoms;
			}
		}

		if (phantoms >= 2) {
			AeroEventTrigger.fire(p, "adventure/two_birds_one_arrow");
		}

		if (kinds.size() >= 5) {
			AeroEventTrigger.fire(p, "adventure/arbalistic");
		}
	}

	/**
	 * 1.20's looking_at: the nearest entity on the line of sight within
	 * {@code range} (dragon parts are the dragon), that the player can see.
	 */
	public static Entity lookingAt(EntityPlayerMP p, double range) {
		Vec3d eye = p.getPositionEyes(1.0F);
		Vec3d look = p.getLook(1.0F);
		Vec3d end = eye.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range);
		AxisAlignedBB box = new AxisAlignedBB(eye.xCoord, eye.yCoord, eye.zCoord, end.xCoord, end.yCoord, end.zCoord).expand(1.0D, 1.0D, 1.0D);
		List<Entity> list = p.world.getEntitiesWithinAABBExcludingEntity(p, box);
		Entity best = null;
		double bestDist = Double.MAX_VALUE;

		for (Entity e : list) {
			if (e instanceof EntityPlayerMP && ((EntityPlayerMP) e).isSpectator()) {
				continue;
			}

			AxisAlignedBB bb = e.getEntityBoundingBox();
			RayTraceResult hit = bb.calculateIntercept(eye, end);
			double d = bb.isVecInside(eye) ? 0.0D : hit == null ? -1.0D : eye.squareDistanceTo(hit.hitVec);

			if (d >= 0.0D && d < bestDist) {
				best = e;
				bestDist = d;
			}
		}

		if (best instanceof MultiPartEntityPart && ((MultiPartEntityPart) best).entityDragonObj instanceof Entity) {
			best = (Entity) ((MultiPartEntityPart) best).entityDragonObj;
		}

		return best != null && p.canEntityBeSeen(best) ? best : null;
	}
}
