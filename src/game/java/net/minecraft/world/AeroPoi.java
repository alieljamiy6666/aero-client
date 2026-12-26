package net.minecraft.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.google.common.base.Predicate;

import net.minecraft.block.AeroBlocks;
import net.minecraft.block.AeroBlocks11;
import net.minecraft.block.AeroBlocks11b;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Aero Client (Minecraft 1.20): points of interest, 1.20's PoiManager for the
 * village ones. Beds (their heads), bells and job blocks are kept here as they
 * are placed and broken, each with its tickets (one villager per bed and job
 * block, 32 per bell). A villager claims one by taking a ticket.
 *
 * <p>Like 1.20, a village is not its doors: a 16-block section holding a
 * claimed bed, bell or job block is a village centre, and a place is "in a
 * village" when it is at most one section from one ({@link #isVillage}).
 * Raids, zombie sieges, cats, iron golems and breeding go by this.
 *
 * <p>Kept per dimension in the world's saved data ("aero_poi"). Chunks saved
 * before this existed are looked through once when they load.
 */
public class AeroPoi extends WorldSavedData {
	public static final String NAME = "aero_poi";

	/** 1.20's POI types (the village ones), each with its tickets and, for job sites, its 1.12 job. */
	public enum Type {
		HOME("home", 1, 1, -1, 0), MEETING("meeting", 32, 6, -1, 0), ARMORER("armorer", 1, 1, 3, 1),
		BUTCHER("butcher", 1, 1, 4, 1), CARTOGRAPHER("cartographer", 1, 1, 1, 2), CLERIC("cleric", 1, 1, 2, 1),
		FARMER("farmer", 1, 1, 0, 1), FISHERMAN("fisherman", 1, 1, 0, 2), FLETCHER("fletcher", 1, 1, 0, 4),
		LEATHERWORKER("leatherworker", 1, 1, 4, 2), LIBRARIAN("librarian", 1, 1, 1, 1), MASON("mason", 1, 1, 7, 1),
		SHEPHERD("shepherd", 1, 1, 0, 3), TOOLSMITH("toolsmith", 1, 1, 3, 3), WEAPONSMITH("weaponsmith", 1, 1, 3, 2);

		public final String name;
		public final int maxTickets;
		/** How close a villager has to be to it (1.20's validRange). */
		public final int validRange;
		/** The 1.12 profession and career this job site gives (-1 for beds and bells). */
		public final int profession, career;

		Type(String name, int maxTickets, int validRange, int profession, int career) {
			this.name = name;
			this.maxTickets = maxTickets;
			this.validRange = validRange;
			this.profession = profession;
			this.career = career;
		}

		public boolean isJobSite() {
			return this.profession >= 0;
		}

		/** The job site type for a 1.12 profession and career, or null. */
		@Nullable
		public static Type jobSiteFor(int profession, int career) {
			for (Type t : values()) {
				if (t.profession == profession && t.career == career) {
					return t;
				}
			}

			return null;
		}

		@Nullable
		static Type byName(String name) {
			for (Type t : values()) {
				if (t.name.equals(name)) {
					return t;
				}
			}

			return null;
		}
	}

	public enum Occupancy {
		ANY, HAS_SPACE, IS_OCCUPIED;

		boolean test(Record r) {
			return this == ANY || (this == HAS_SPACE ? r.freeTickets > 0 : r.freeTickets < r.type.maxTickets);
		}
	}

	public static final class Record {
		public final BlockPos pos;
		public final Type type;
		int freeTickets;

		Record(BlockPos pos, Type type, int freeTickets) {
			this.pos = pos;
			this.type = type;
			this.freeTickets = freeTickets;
		}

		public int getFreeTickets() {
			return this.freeTickets;
		}

		public boolean isOccupied() {
			return this.freeTickets < this.type.maxTickets;
		}
	}

	private final Map<BlockPos, Record> byPos = new HashMap<BlockPos, Record>();
	private final Map<Long, List<Record>> bySection = new HashMap<Long, List<Record>>();
	private World world;

	public AeroPoi(String name) {
		super(name);
	}

	/** This world's points of interest (an empty, never saved set on the client). */
	public static AeroPoi get(World world) {
		if (world.aeroPoi == null) {
			AeroPoi p = null;

			if (!world.isRemote && world.getMapStorage() != null) {
				String name = NAME + world.provider.getDimensionType().getSuffix();
				p = (AeroPoi) world.getMapStorage().getOrLoadData(AeroPoi.class, name);

				if (p == null) {
					p = new AeroPoi(name);
					world.getMapStorage().setData(name, p);
				}
			}

			if (p == null) {
				p = new AeroPoi(NAME + "_client");
			}

			p.world = world;
			world.aeroPoi = p;
		}

		return world.aeroPoi;
	}

	// ---------------------------------------------------------------- blocks

	private static boolean[] poiBlocks;

	private static boolean isPoiBlock(Block b) {
		if (poiBlocks == null) {
			boolean[] a = new boolean[4096];

			for (Block x : Block.REGISTRY) {
				if (typeOf(x.getDefaultState()) != null || x instanceof BlockBed) {
					int id = Block.getIdFromBlock(x);

					if (id >= 0 && id < a.length) {
						a[id] = true;
					}
				}
			}

			poiBlocks = a;
		}

		int id = Block.getIdFromBlock(b);
		return id >= 0 && id < poiBlocks.length && poiBlocks[id];
	}

	/** The POI type a block state is (a bed only by its head), or null. */
	@Nullable
	public static Type typeOf(IBlockState s) {
		Block b = s.getBlock();

		if (b instanceof BlockBed) {
			return s.getValue(BlockBed.PART) == BlockBed.EnumPartType.HEAD ? Type.HOME : null;
		} else if (b == AeroBlocks11.BELL) {
			return Type.MEETING;
		} else if (b == AeroBlocks11.BLAST_FURNACE) {
			return Type.ARMORER;
		} else if (b == AeroBlocks11.SMOKER) {
			return Type.BUTCHER;
		} else if (b == AeroBlocks11.CARTOGRAPHY_TABLE) {
			return Type.CARTOGRAPHER;
		} else if (b == Blocks.BREWING_STAND) {
			return Type.CLERIC;
		} else if (b == AeroBlocks11.COMPOSTER) {
			return Type.FARMER;
		} else if (b == AeroBlocks11.BARREL) {
			return Type.FISHERMAN;
		} else if (b == AeroBlocks11.FLETCHING_TABLE) {
			return Type.FLETCHER;
		} else if (b == Blocks.CAULDRON || b == AeroBlocks11b.LAVA_CAULDRON || b == AeroBlocks11b.POWDER_SNOW_CAULDRON) {
			return Type.LEATHERWORKER;
		} else if (b == AeroBlocks11.LECTERN) {
			return Type.LIBRARIAN;
		} else if (b == AeroBlocks11.STONECUTTER) {
			return Type.MASON;
		} else if (b == AeroBlocks11.LOOM) {
			return Type.SHEPHERD;
		} else if (b == AeroBlocks.SMITHING_TABLE) {
			return Type.TOOLSMITH;
		} else if (b == AeroBlocks11.GRINDSTONE) {
			return Type.WEAPONSMITH;
		}

		return null;
	}

	/** Called by the server's chunks for every block change. */
	public static void onBlockChanged(World world, BlockPos pos, IBlockState old, IBlockState now) {
		if (world.isRemote || (!isPoiBlock(old.getBlock()) && !isPoiBlock(now.getBlock()))) {
			return;
		}

		Type was = typeOf(old);
		Type is = typeOf(now);

		if (was == is) {
			return;
		}

		AeroPoi p = get(world);

		if (was != null) {
			p.remove(pos);
		}

		if (is != null) {
			p.add(pos, is);
		}
	}

	/** Looks through a chunk saved before POIs were kept (once). */
	public void scanChunk(Chunk chunk) {
		ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
		int bx = chunk.xPosition << 4, bz = chunk.zPosition << 4;

		for (ExtendedBlockStorage s : storage) {
			if (s == null || s.isEmpty()) {
				continue;
			}

			int by = s.getYLocation();

			for (int y = 0; y < 16; ++y) {
				for (int z = 0; z < 16; ++z) {
					for (int x = 0; x < 16; ++x) {
						IBlockState st = s.get(x, y, z);

						if (isPoiBlock(st.getBlock())) {
							Type t = typeOf(st);

							if (t != null) {
								BlockPos p = new BlockPos(bx + x, by + y, bz + z);

								if (!this.byPos.containsKey(p)) {
									this.add(p, t);
								}
							}
						}
					}
				}
			}
		}
	}

	private static long sectionKey(int sx, int sy, int sz) {
		return ((long) sx & 0x3FFFFFL) << 42 | ((long) sz & 0x3FFFFFL) << 20 | ((long) sy & 0xFFFFFL);
	}

	private static long sectionKey(BlockPos p) {
		return sectionKey(p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4);
	}

	public void add(BlockPos pos, Type type) {
		this.remove(pos);
		Record r = new Record(new BlockPos(pos.getX(), pos.getY(), pos.getZ()), type, type.maxTickets);
		this.byPos.put(r.pos, r);
		long k = sectionKey(pos);
		List<Record> list = this.bySection.get(k);

		if (list == null) {
			list = new ArrayList<Record>(4);
			this.bySection.put(k, list);
		}

		list.add(r);
		this.markDirty();
	}

	public void remove(BlockPos pos) {
		Record r = this.byPos.remove(pos);

		if (r != null) {
			long k = sectionKey(pos);
			List<Record> list = this.bySection.get(k);

			if (list != null) {
				list.remove(r);

				if (list.isEmpty()) {
					this.bySection.remove(k);
				}
			}

			this.markDirty();
		}
	}

	@Nullable
	public Record get(BlockPos pos) {
		return this.byPos.get(pos);
	}

	/** Is there a POI of this type at pos? */
	public boolean exists(BlockPos pos, @Nullable Type type) {
		Record r = this.byPos.get(pos);
		return r != null && (type == null || r.type == type);
	}

	/** Takes a ticket (claims it); false if it's gone or full. */
	public boolean take(BlockPos pos) {
		Record r = this.byPos.get(pos);

		if (r == null || r.freeTickets <= 0) {
			return false;
		}

		--r.freeTickets;
		this.markDirty();
		return true;
	}

	/** Gives a ticket back. */
	public boolean release(BlockPos pos) {
		Record r = this.byPos.get(pos);

		if (r == null || r.freeTickets >= r.type.maxTickets) {
			return false;
		}

		++r.freeTickets;
		this.markDirty();
		return true;
	}

	/** The POIs (of these types and occupancy) within radius blocks of center. */
	public List<Record> inRange(Predicate<Type> types, BlockPos center, int radius, Occupancy occ) {
		List<Record> out = new ArrayList<Record>();
		int r = (radius >> 4) + 1;
		int sx = center.getX() >> 4, sy = center.getY() >> 4, sz = center.getZ() >> 4;
		double max = (double) radius * (double) radius;

		for (int x = sx - r; x <= sx + r; ++x) {
			for (int z = sz - r; z <= sz + r; ++z) {
				for (int y = Math.max(0, sy - r); y <= Math.min(15, sy + r); ++y) {
					List<Record> list = this.bySection.get(sectionKey(x, y, z));

					if (list != null) {
						for (Record rec : list) {
							if (types.apply(rec.type) && occ.test(rec) && rec.pos.distanceSq(center) <= max) {
								out.add(rec);
							}
						}
					}
				}
			}
		}

		return out;
	}

	/** Those in range, closest first. */
	public List<Record> closestFirst(Predicate<Type> types, BlockPos center, int radius, Occupancy occ) {
		List<Record> list = this.inRange(types, center, radius, occ);
		final BlockPos c = center;
		java.util.Collections.sort(list, (a, b) -> Double.compare(a.pos.distanceSq(c), b.pos.distanceSq(c)));
		return list;
	}

	public int count(Predicate<Type> types, BlockPos center, int radius, Occupancy occ) {
		return this.inRange(types, center, radius, occ).size();
	}

	// ---------------------------------------------------------------- villages

	public static final Predicate<Type> VILLAGE = t -> true;
	public static final Predicate<Type> JOB_SITE = t -> t.isJobSite();

	/** 1.20's PoiManager.isVillageCenter: a section with a claimed village POI. */
	public boolean isVillageCenter(int sx, int sy, int sz) {
		List<Record> list = this.bySection.get(sectionKey(sx, sy, sz));

		if (list != null) {
			for (Record r : list) {
				if (r.isOccupied()) {
					return true;
				}
			}
		}

		return false;
	}

	/** 1.20's sectionsToVillage: sections (at most 6) from pos to the nearest village centre. */
	public int sectionsToVillage(BlockPos pos) {
		int sx = pos.getX() >> 4, sy = pos.getY() >> 4, sz = pos.getZ() >> 4;

		for (int d = 0; d <= 6; ++d) {
			for (int x = -d; x <= d; ++x) {
				for (int z = -d; z <= d; ++z) {
					for (int y = -d; y <= d; ++y) {
						if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) != d) {
							continue;
						}

						int yy = sy + y;

						if (yy >= 0 && yy < 16 && this.isVillageCenter(sx + x, yy, sz + z)) {
							return d;
						}
					}
				}
			}
		}

		return 7;
	}

	/** 1.20's ServerLevel.isVillage: within one section of a village centre. */
	public static boolean isVillage(World world, BlockPos pos) {
		return !world.isRemote && get(world).sectionsToVillage(pos) <= 1;
	}

	/** 1.20's ServerLevel.isCloseToVillage. */
	public static boolean isCloseToVillage(World world, BlockPos pos, int sections) {
		return sections <= 6 && !world.isRemote && get(world).sectionsToVillage(pos) <= sections;
	}

	// ---------------------------------------------------------------- saving

	public void readFromNBT(NBTTagCompound nbt) {
		this.byPos.clear();
		this.bySection.clear();
		NBTTagList list = nbt.getTagList("Records", 10);

		for (int i = 0; i < list.tagCount(); ++i) {
			NBTTagCompound t = list.getCompoundTagAt(i);
			Type type = Type.byName(t.getString("type"));

			if (type != null) {
				BlockPos p = new BlockPos(t.getInteger("x"), t.getInteger("y"), t.getInteger("z"));
				this.add(p, type);
				this.byPos.get(p).freeTickets = Math.max(0, Math.min(type.maxTickets, t.getInteger("free_tickets")));
			}
		}
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		NBTTagList list = new NBTTagList();

		for (Record r : this.byPos.values()) {
			NBTTagCompound t = new NBTTagCompound();
			t.setInteger("x", r.pos.getX());
			t.setInteger("y", r.pos.getY());
			t.setInteger("z", r.pos.getZ());
			t.setString("type", r.type.name);
			t.setInteger("free_tickets", r.freeTickets);
			list.appendTag(t);
		}

		compound.setTag("Records", list);
		return compound;
	}

	/** All of them (for the harness). */
	public java.util.Collection<Record> all() {
		return this.byPos.values();
	}
}
