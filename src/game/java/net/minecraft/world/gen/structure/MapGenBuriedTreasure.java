package net.minecraft.world.gen.structure;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.BlockSandStone;
import net.minecraft.block.BlockStone;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.template.TemplateManager;

/**
 * Aero Client (Minecraft 1.20): buried treasure. 1 beach chunk in 100 (1.20's
 * legacy_type_2 frequency, salt 10387320) has a chest buried under the sand at
 * x 9, z 9 of the chunk, on the first stone or sandstone below the floor, with
 * 1.20's buried_treasure loot (always a heart of the sea). Treasure maps from
 * shipwrecks and ocean ruins point at it.
 */
public class MapGenBuriedTreasure extends MapGenStructure {
	public MapGenBuriedTreasure(boolean scramble) {
		super(scramble);
	}

	public String getStructureName() {
		return "Buried_Treasure";
	}

	/** 1.20: every chunk with a 1% chance (its own random from the seed and salt 10387320), on a beach. */
	static boolean isStart(World world, int chunkX, int chunkZ) {
		long seed = (long) chunkX * 341873128712L + (long) chunkZ * 132897987541L + world.getSeed() + 10387320L;

		if (new EaglercraftRandom(seed).nextFloat() >= 0.01F) {
			return false;
		}

		Biome b = world.getBiomeProvider().getBiome(new BlockPos((chunkX << 4) + 7, 64, (chunkZ << 4) + 7));
		return AeroOceanStructures.isBeach(b);
	}

	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		return isStart(this.worldObj, chunkX, chunkZ);
	}

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new Start(chunkX, chunkZ);
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;

		for (int r = 0; r <= 50; ++r) {
			BlockPos best = null;
			double bestD = Double.MAX_VALUE;

			for (int x = -r; x <= r; ++x) {
				for (int z = -r; z <= r; ++z) {
					if (Math.abs(x) != r && Math.abs(z) != r) {
						continue;
					}

					if (isStart(worldIn, cx + x, cz + z)) {
						BlockPos p = new BlockPos(((cx + x) << 4) + 9, 90, ((cz + z) << 4) + 9);
						double d = p.distanceSq(pos.getX(), p.getY(), pos.getZ());

						if (d < bestD) {
							bestD = d;
							best = p;
						}
					}
				}
			}

			if (best != null) {
				return best;
			}
		}

		return null;
	}

	public static class Start extends StructureStart {
		public Start() {
		}

		public Start(int chunkX, int chunkZ) {
			super(chunkX, chunkZ);
			this.components.add(new Piece(new BlockPos((chunkX << 4) + 9, 90, (chunkZ << 4) + 9)));
			this.updateBoundingBox();
		}
	}

	public static class Piece extends StructureComponent {
		public Piece() {
		}

		Piece(BlockPos pos) {
			super(0);
			this.boundingBox = new StructureBoundingBox(pos.getX(), 0, pos.getZ(), pos.getX(), 255, pos.getZ());
		}

		protected void writeStructureToNBT(NBTTagCompound tag) {
		}

		protected void readStructureFromNBT(NBTTagCompound tag, TemplateManager manager) {
		}

		private static boolean isLiquid(IBlockState s) {
			return s.getMaterial().isLiquid();
		}

		/** 1.20's base: plain sandstone, stone, andesite, granite or diorite. */
		private static boolean isBase(IBlockState s) {
			return s == Blocks.SANDSTONE.getDefaultState() || s.getBlock() == Blocks.STONE
					&& (s.getValue(BlockStone.VARIANT) == BlockStone.EnumType.STONE
							|| s.getValue(BlockStone.VARIANT) == BlockStone.EnumType.ANDESITE
							|| s.getValue(BlockStone.VARIANT) == BlockStone.EnumType.GRANITE
							|| s.getValue(BlockStone.VARIANT) == BlockStone.EnumType.DIORITE);
		}

		/** 1.20's BuriedTreasurePieces.postProcess. */
		public boolean addComponentParts(World world, EaglercraftRandom rand, StructureBoundingBox chunkBox) {
			int x = this.boundingBox.minX, z = this.boundingBox.minZ;

			if (!chunkBox.isVecInside(new BlockPos(x, 64, z))) {
				return true;
			}

			// OCEAN_FLOOR_WG: above the highest block that isn't air or liquid
			int y = world.getHeight(x, z);

			while (y > 0) {
				IBlockState s = world.getBlockState(new BlockPos(x, y - 1, z));

				if (s.getMaterial() != Material.AIR && !isLiquid(s)) {
					break;
				}

				--y;
			}

			BlockPos at = new BlockPos(x, y, z);

			while (at.getY() > 0) {
				IBlockState here = world.getBlockState(at);
				IBlockState below = world.getBlockState(at.down());

				if (isBase(below)) {
					IBlockState cover = here.getMaterial() != Material.AIR && !isLiquid(here) ? here
							: Blocks.SAND.getDefaultState();

					for (EnumFacing f : EnumFacing.values()) {
						BlockPos side = at.offset(f);
						IBlockState s = world.getBlockState(side);

						if (s.getMaterial() == Material.AIR || isLiquid(s)) {
							IBlockState under = world.getBlockState(side.down());

							if ((under.getMaterial() == Material.AIR || isLiquid(under)) && f != EnumFacing.UP) {
								world.setBlockState(side, below, 3);
							} else {
								world.setBlockState(side, cover, 3);
							}
						}
					}

					this.boundingBox = new StructureBoundingBox(at, at);
					return this.func_191080_a(world, chunkBox, rand, at, new ResourceLocation("chests/buried_treasure"),
							(IBlockState) null);
				}

				at = at.down();
			}

			return false;
		}
	}
}
