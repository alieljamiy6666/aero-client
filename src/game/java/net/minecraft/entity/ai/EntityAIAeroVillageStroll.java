package net.minecraft.entity.ai;

import javax.annotation.Nullable;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.AeroPoi;

/**
 * Aero Client (Minecraft 1.20): a villager's stroll stays by its village
 * (1.20's VillageBoundRandomStroll). In the village it walks anywhere within
 * 10 blocks; outside it heads for the closest village section within two
 * sections (and, with none, walks anywhere).
 */
public class EntityAIAeroVillageStroll extends EntityAIWanderAvoidWater {
	public EntityAIAeroVillageStroll(EntityCreature creature, double speed) {
		super(creature, speed);
	}

	@Nullable
	protected Vec3d func_190864_f() {
		BlockPos pos = new BlockPos(this.entity);

		if (this.entity.world.isRemote || this.entity.isInWater() || AeroPoi.isVillage(this.entity.world, pos)) {
			return super.func_190864_f();
		}

		AeroPoi poi = AeroPoi.get(this.entity.world);
		int sx = pos.getX() >> 4, sy = pos.getY() >> 4, sz = pos.getZ() >> 4;
		int here = poi.sectionsToVillage(pos);
		int best = here;
		BlockPos target = null;

		for (int x = sx - 2; x <= sx + 2; ++x) {
			for (int y = Math.max(0, sy - 2); y <= Math.min(15, sy + 2); ++y) {
				for (int z = sz - 2; z <= sz + 2; ++z) {
					BlockPos c = new BlockPos((x << 4) + 8, (y << 4) + 8, (z << 4) + 8);
					int d = poi.sectionsToVillage(c);

					if (d < best) {
						best = d;
						target = c;
					}
				}
			}
		}

		if (target != null) {
			Vec3d v = RandomPositionGenerator.findRandomTargetBlockTowards(this.entity, 10, 7,
					new Vec3d(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D));

			if (v != null) {
				return v;
			}
		}

		return super.func_190864_f();
	}
}
