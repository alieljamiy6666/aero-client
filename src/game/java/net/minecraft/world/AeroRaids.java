package net.minecraft.world;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.AeroRaider;
import net.minecraft.entity.monster.EntityEvoker;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntityPillager;
import net.minecraft.entity.monster.EntityRavager;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroPotions;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Aero Client (Minecraft 1.20): raids, kept per world (1.20's Raids saved
 * data, "raids"), with each {@link Raid} being 1.20's Raid: a player with Bad
 * Omen walks into a village, and after a horn the village is attacked by waves
 * of pillagers, vindicators, ravagers, witches and evokers (3, 5 or 7 waves by
 * difficulty, plus a bonus wave for Bad Omen II and up) under a red boss bar.
 * Winning gives Hero of the Village; losing makes the raiders celebrate.
 *
 * <p>Also 1.20's PatrolSpawner ({@link #spawnPatrol}): pillager patrols in the
 * daytime from day 5 on, away from villages.
 *
 * <p>"In a village" is 1.20's: near beds, bells or job blocks villagers have
 * claimed ({@link AeroPoi}).
 */
public class AeroRaids extends WorldSavedData {
	public static final String NAME = "raids";

	private final Map<Integer, Raid> raidMap = new LinkedHashMap<Integer, Raid>();
	private World world;
	private int nextAvailableId = 1;
	private int tick;

	public AeroRaids(String name) {
		super(name);
	}

	/** This world's raids (an empty, never saved set on the client and outside the overworld). */
	public static AeroRaids get(World world) {
		if (world.aeroRaids == null) {
			AeroRaids r = null;

			if (!world.isRemote && world.provider.getDimensionType() == DimensionType.OVERWORLD
					&& world.getMapStorage() != null) {
				r = (AeroRaids) world.getMapStorage().getOrLoadData(AeroRaids.class, NAME);

				if (r == null) {
					r = new AeroRaids(NAME);
					world.getMapStorage().setData(NAME, r);
				}
			}

			if (r == null) {
				r = new AeroRaids(NAME + "_none");
			}

			r.world = world;

			for (Raid raid : r.raidMap.values()) {
				raid.world = world;
			}

			world.aeroRaids = r;
		}

		return world.aeroRaids;
	}

	private boolean active() {
		return this.world != null && !this.world.isRemote && NAME.equals(this.mapName);
	}

	public static boolean raidsDisabled(World w) {
		return w.getGameRules().hasRule("disableRaids") && w.getGameRules().getBoolean("disableRaids");
	}

	public void tick() {
		if (!this.active()) {
			return;
		}

		++this.tick;
		Iterator<Raid> it = this.raidMap.values().iterator();

		while (it.hasNext()) {
			Raid raid = it.next();

			if (raidsDisabled(this.world)) {
				raid.stop();
			}

			if (raid.isStopped()) {
				it.remove();
				this.markDirty();
			} else {
				raid.tick();
			}
		}

		if (this.tick % 200 == 0) {
			this.markDirty();
		}
	}

	@Nullable
	public Raid get(int id) {
		return this.raidMap.get(Integer.valueOf(id));
	}

	public Collection<Raid> all() {
		return this.raidMap.values();
	}

	/** 1.20's Raids.canJoinRaid. */
	public static boolean canJoinRaid(EntityMob raider, Raid raid) {
		return raider != null && raid != null && raider.isEntityAlive() && raider.aeroCanJoinRaid
				&& raider.getAge() <= 2400 && raider.world == raid.world;
	}

	/** 1.20's Raids.createOrExtendRaid: a Bad Omen player in a village. */
	@Nullable
	public Raid createOrExtendRaid(EntityPlayerMP player) {
		if (!this.active() || player.isSpectator() || raidsDisabled(this.world)) {
			return null;
		}

		// (1.20: the centre is the middle of the claimed beds, bells and job blocks within 64 blocks)
		BlockPos pos = new BlockPos(player);
		List<AeroPoi.Record> pois = AeroPoi.get(this.world).inRange(AeroPoi.VILLAGE, pos, 64, AeroPoi.Occupancy.IS_OCCUPIED);
		BlockPos center = pos;

		if (!pois.isEmpty()) {
			double x = 0.0D, y = 0.0D, z = 0.0D;

			for (AeroPoi.Record r : pois) {
				x += r.pos.getX();
				y += r.pos.getY();
				z += r.pos.getZ();
			}

			int n = pois.size();
			center = new BlockPos(x / n, y / n, z / n);
		}
		Raid raid = this.getOrCreateRaid(center);
		boolean fresh = false;

		if (!raid.isStarted() && !this.raidMap.containsKey(Integer.valueOf(raid.id))) {
			this.raidMap.put(Integer.valueOf(raid.id), raid);
			fresh = true;
		}

		if (!raid.isStarted() || raid.badOmenLevel < raid.getMaxBadOmenLevel()) {
			raid.absorbBadOmen(player);
		} else {
			player.removePotionEffect(AeroPotions.BAD_OMEN);
		}

		this.markDirty();
		return raid;
	}

	private Raid getOrCreateRaid(BlockPos pos) {
		Raid raid = this.getRaidAt(pos);
		return raid != null ? raid : new Raid(this.nextAvailableId++, this.world, pos);
	}

	/** 1.20's ServerLevel.getRaidAt: the closest raid whose centre is within 96 blocks. */
	@Nullable
	public Raid getRaidAt(BlockPos pos) {
		Raid best = null;
		double bestD = 9216.0D;

		for (Raid raid : this.raidMap.values()) {
			double d = raid.center.distanceSq(pos);

			if (raid.isActive() && d < bestD) {
				best = raid;
				bestD = d;
			}
		}

		return best;
	}

	/** (batch 14) 1.20's WanderingTraderSpawner's state, saved with the raids: see EntityWanderingTrader */
	public int traderTickDelay = 1200, traderSpawnDelay = 24000, traderSpawnChance = 25;

	public void readFromNBT(NBTTagCompound nbt) {
		this.nextAvailableId = Math.max(1, nbt.getInteger("NextAvailableID"));
		if (nbt.hasKey("WanderingTraderSpawnDelay", 99)) {
			this.traderSpawnDelay = nbt.getInteger("WanderingTraderSpawnDelay");
			this.traderSpawnChance = nbt.getInteger("WanderingTraderSpawnChance");
		}
		this.tick = nbt.getInteger("Tick");
		NBTTagList list = nbt.getTagList("Raids", 10);

		for (int i = 0; i < list.tagCount(); ++i) {
			Raid raid = new Raid(this.world, list.getCompoundTagAt(i));
			this.raidMap.put(Integer.valueOf(raid.id), raid);
		}
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		compound.setInteger("NextAvailableID", this.nextAvailableId);
		compound.setInteger("WanderingTraderSpawnDelay", this.traderSpawnDelay);
		compound.setInteger("WanderingTraderSpawnChance", this.traderSpawnChance);
		compound.setInteger("Tick", this.tick);
		NBTTagList list = new NBTTagList();

		for (Raid raid : this.raidMap.values()) {
			NBTTagCompound t = new NBTTagCompound();
			raid.save(t);
			list.appendTag(t);
		}

		compound.setTag("Raids", list);
		return compound;
	}

	// ---------------------------------------------------------------- villages

	/** 1.20's ServerLevel.isVillage: within a section of claimed beds, bells or job blocks. */
	public static boolean isVillage(World w, BlockPos pos) {
		return AeroPoi.isVillage(w, pos);
	}

	// ---------------------------------------------------------------- Bad Omen

	/** 1.20's BadOmenMobEffect.applyEffectTick: every tick for a Bad Omen player. */
	public static void badOmenTick(EntityLivingBase entity) {
		if (entity instanceof EntityPlayerMP && !((EntityPlayerMP) entity).isSpectator()) {
			World w = entity.world;

			if (w.getDifficulty() != EnumDifficulty.PEACEFUL && isVillage(w, new BlockPos(entity))) {
				get(w).createOrExtendRaid((EntityPlayerMP) entity);
			}
		}
	}

	/** 1.20's Raid.getLeaderBannerInstance: the ominous banner. */
	public static ItemStack ominousBanner() {
		NBTTagList patterns = new NBTTagList();
		addPattern(patterns, "mr", EnumDyeColor.CYAN);
		addPattern(patterns, "bs", EnumDyeColor.SILVER);
		addPattern(patterns, "cs", EnumDyeColor.GRAY);
		addPattern(patterns, "bo", EnumDyeColor.SILVER);
		addPattern(patterns, "ms", EnumDyeColor.BLACK);
		addPattern(patterns, "hh", EnumDyeColor.SILVER);
		addPattern(patterns, "mc", EnumDyeColor.SILVER);
		addPattern(patterns, "bo", EnumDyeColor.BLACK);
		ItemStack stack = net.minecraft.item.ItemBanner.func_190910_a(EnumDyeColor.WHITE, patterns);
		stack.func_190924_f("block.minecraft.ominous_banner"); // (the name, from the lang file, in gold)
		stack.getTagCompound().setInteger("HideFlags", 32);
		return stack;
	}

	private static void addPattern(NBTTagList list, String pattern, EnumDyeColor color) {
		NBTTagCompound t = new NBTTagCompound();
		t.setString("Pattern", pattern);
		t.setInteger("Color", color.getDyeDamage());
		list.appendTag(t);
	}

	public static boolean isOminousBanner(ItemStack stack) {
		return !stack.func_190926_b() && stack.getItem() == Items.BANNER && stack.hasTagCompound()
				&& "block.minecraft.ominous_banner".equals(stack.getTagCompound().getCompoundTag("display").getString("LocName"));
	}

	// ---------------------------------------------------------------- patrols (1.20's PatrolSpawner)

	private static int patrolNextTick;

	/**
	 * Every 10-11 minutes, from day 5 on, in the daytime, a 1 in 5 chance of a
	 * pillager patrol (a captain and 0 to ~4 more by local difficulty) 24-47
	 * blocks away from a random player who isn't near a village.
	 */
	public static int spawnPatrol(World world) {
		if (!world.getGameRules().getBoolean("doMobSpawning")
				|| world.getGameRules().hasRule("doPatrolSpawning") && !world.getGameRules().getBoolean("doPatrolSpawning")) {
			return 0;
		}

		EaglercraftRandom r = world.rand;

		if (--patrolNextTick > 0) {
			return 0;
		}

		patrolNextTick += 12000 + r.nextInt(1200);
		long day = world.getWorldTime() / 24000L;

		if (day < 5L || !world.isDaytime() || r.nextInt(5) != 0) {
			return 0;
		}

		return spawnPatrolNear(world, r, null);
	}

	/** The patrol itself (the harness calls this for a given player). */
	public static int spawnPatrolNear(World world, EaglercraftRandom r, @Nullable EntityPlayer forced) {
		int n = world.playerEntities.size();

		if (n < 1) {
			return 0;
		}

		EntityPlayer player = forced != null ? forced : world.playerEntities.get(r.nextInt(n));

		if (player.isSpectator() || AeroPoi.isCloseToVillage(world, new BlockPos(player), 2)) {
			return 0; // (1.20: not within 2 sections of a village)
		}

		int dx = (24 + r.nextInt(24)) * (r.nextBoolean() ? -1 : 1);
		int dz = (24 + r.nextInt(24)) * (r.nextBoolean() ? -1 : 1);
		BlockPos start = new BlockPos(player).add(dx, 0, dz);
		int mx = start.getX(), mz = start.getZ();

		if (!world.isAreaLoaded(start.add(-10, 0, -10), start.add(10, 0, 10))) {
			return 0;
		}

		Biome b = world.getBiome(start);

		if (b == net.minecraft.init.Biomes.MUSHROOM_ISLAND || b == net.minecraft.init.Biomes.MUSHROOM_ISLAND_SHORE) {
			return 0;
		}

		int count = 0;
		int members = (int) Math.ceil(world.getDifficultyForLocation(start).getAdditionalDifficulty()) + 1;

		for (int i = 0; i < members; ++i) {
			++count;
			BlockPos m = world.getTopSolidOrLiquidBlock(new BlockPos(mx, 0, mz));

			if (i == 0) {
				if (!spawnPatrolMember(world, m, r, true)) {
					break;
				}
			} else {
				spawnPatrolMember(world, m, r, false);
			}

			mx += r.nextInt(5) - r.nextInt(5);
			mz += r.nextInt(5) - r.nextInt(5);
		}

		return count;
	}

	private static boolean spawnPatrolMember(World world, BlockPos pos, EaglercraftRandom r, boolean leader) {
		IBlockState s = world.getBlockState(pos);

		if (s.isNormalCube() || s.getMaterial().isLiquid() || world.getBlockState(pos.up()).isNormalCube()
				|| world.getLightFor(EnumSkyBlock.BLOCK, pos) > 8 || !world.getBlockState(pos.down()).isFullyOpaque()) {
			return false;
		}

		EntityPillager p = new EntityPillager(world);

		if (leader) {
			p.aeroPatrolLeader = true;
			AeroRaider.findPatrolTarget(p);
		}

		p.setPosition(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
		p.aeroSpawnType = AeroRaider.SPAWN_PATROL;
		p.onInitialSpawn(world.getDifficultyForLocation(pos), null);
		world.spawnEntityInWorld(p);
		return true;
	}

	// ================================================================ a raid

	public enum Status {
		ONGOING, VICTORY, LOSS, STOPPED;
	}

	/** The raiders of each wave: how many of each kind (before the random extras). */
	enum RaiderType {
		VINDICATOR(new int[] { 0, 0, 2, 0, 1, 4, 2, 5 }), EVOKER(new int[] { 0, 0, 0, 0, 0, 1, 1, 2 }),
		PILLAGER(new int[] { 0, 4, 3, 3, 4, 4, 4, 2 }), WITCH(new int[] { 0, 0, 0, 0, 3, 0, 0, 1 }),
		RAVAGER(new int[] { 0, 0, 0, 1, 0, 1, 0, 2 });

		final int[] spawnsPerWave;

		RaiderType(int[] spawns) {
			this.spawnsPerWave = spawns;
		}

		EntityMob create(World w) {
			switch (this) {
			case VINDICATOR:
				return new EntityVindicator(w);
			case EVOKER:
				return new EntityEvoker(w);
			case PILLAGER:
				return new EntityPillager(w);
			case WITCH:
				return new EntityWitch(w);
			default:
				return new EntityRavager(w);
			}
		}
	}

	public static class Raid {
		final int id;
		World world;
		BlockPos center;
		boolean started, active;
		long ticksActive;
		float totalHealth;
		int badOmenLevel, groupsSpawned, postRaidTicks, raidCooldownTicks, celebrationTicks;
		final int numGroups;
		Status status;
		BlockPos waveSpawnPos;
		final Map<Integer, EntityMob> groupToLeader = new HashMap<Integer, EntityMob>();
		final Map<Integer, Set<EntityMob>> groupRaiders = new HashMap<Integer, Set<EntityMob>>();
		final Set<EaglercraftUUID> heroes = new HashSet<EaglercraftUUID>();
		final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("event.minecraft.raid"),
				BossInfo.Color.RED, BossInfo.Overlay.NOTCHED_10);
		final EaglercraftRandom random = new EaglercraftRandom();

		Raid(int id, World world, BlockPos center) {
			this.id = id;
			this.world = world;
			this.active = true;
			this.raidCooldownTicks = 300;
			this.bar.setPercent(0.0F);
			this.center = center;
			this.numGroups = getNumGroups(world.getDifficulty());
			this.status = Status.ONGOING;
		}

		Raid(World world, NBTTagCompound t) {
			this.world = world;
			this.id = t.getInteger("Id");
			this.started = t.getBoolean("Started");
			this.active = t.getBoolean("Active");
			this.ticksActive = t.getLong("TicksActive");
			this.badOmenLevel = t.getInteger("BadOmenLevel");
			this.groupsSpawned = t.getInteger("GroupsSpawned");
			this.raidCooldownTicks = t.getInteger("PreRaidTicks");
			this.postRaidTicks = t.getInteger("PostRaidTicks");
			this.totalHealth = t.getFloat("TotalHealth");
			this.center = new BlockPos(t.getInteger("CX"), t.getInteger("CY"), t.getInteger("CZ"));
			this.numGroups = t.getInteger("NumGroups");
			Status st = Status.STOPPED;

			for (Status s : Status.values()) {
				if (s.name().equalsIgnoreCase(t.getString("Status"))) {
					st = s;
				}
			}

			this.status = st;
			NBTTagList hl = t.getTagList("HeroesOfTheVillage", 10);

			for (int i = 0; i < hl.tagCount(); ++i) {
				NBTTagCompound h = hl.getCompoundTagAt(i);
				this.heroes.add(new EaglercraftUUID(h.getLong("M"), h.getLong("L")));
			}
		}

		void save(NBTTagCompound t) {
			t.setInteger("Id", this.id);
			t.setBoolean("Started", this.started);
			t.setBoolean("Active", this.active);
			t.setLong("TicksActive", this.ticksActive);
			t.setInteger("BadOmenLevel", this.badOmenLevel);
			t.setInteger("GroupsSpawned", this.groupsSpawned);
			t.setInteger("PreRaidTicks", this.raidCooldownTicks);
			t.setInteger("PostRaidTicks", this.postRaidTicks);
			t.setFloat("TotalHealth", this.totalHealth);
			t.setInteger("NumGroups", this.numGroups);
			t.setString("Status", this.status.name().toLowerCase());
			t.setInteger("CX", this.center.getX());
			t.setInteger("CY", this.center.getY());
			t.setInteger("CZ", this.center.getZ());
			NBTTagList hl = new NBTTagList();

			for (EaglercraftUUID u : this.heroes) {
				NBTTagCompound h = new NBTTagCompound();
				h.setLong("M", u.getMostSignificantBits());
				h.setLong("L", u.getLeastSignificantBits());
				hl.appendTag(h);
			}

			t.setTag("HeroesOfTheVillage", hl);
		}

		public int getId() {
			return this.id;
		}

		public BlockPos getCenter() {
			return this.center;
		}

		public Status getStatus() {
			return this.status;
		}

		public int getBadOmenLevel() {
			return this.badOmenLevel;
		}

		public int getGroupsSpawned() {
			return this.groupsSpawned;
		}

		public int getNumGroupsTotal() {
			return this.numGroups;
		}

		public BossInfoServer getBar() {
			return this.bar;
		}

		/** Test harness: no more waiting before the next wave (or the post-raid ticks). */
		public void aeroTestSkipWait() {
			if (this.raidCooldownTicks > 1) {
				this.raidCooldownTicks = 1;
			}
		}

		/** Test harness: end the raid as a loss (the raiders celebrate). */
		public void aeroTestLose() {
			this.status = Status.LOSS;
		}

		public boolean isOver() {
			return this.isVictory() || this.isLoss();
		}

		public boolean isBetweenWaves() {
			return this.groupsSpawned > 0 && this.getTotalRaidersAlive() == 0 && this.raidCooldownTicks > 0;
		}

		public boolean isStopped() {
			return this.status == Status.STOPPED;
		}

		public boolean isVictory() {
			return this.status == Status.VICTORY;
		}

		public boolean isLoss() {
			return this.status == Status.LOSS;
		}

		public boolean isStarted() {
			return this.started;
		}

		public boolean isActive() {
			return this.active;
		}

		public int getMaxBadOmenLevel() {
			return 5;
		}

		public void absorbBadOmen(EntityPlayer player) {
			PotionEffect e = player.getActivePotionEffect(AeroPotions.BAD_OMEN);

			if (e != null) {
				this.badOmenLevel += e.getAmplifier() + 1;
				this.badOmenLevel = MathHelper.clamp(this.badOmenLevel, 0, this.getMaxBadOmenLevel());
			}

			player.removePotionEffect(AeroPotions.BAD_OMEN);
		}

		public void stop() {
			this.active = false;
			this.bar.removeAllPlayers();
			this.status = Status.STOPPED;
		}

		private boolean validPlayer(EntityPlayerMP p) {
			return p.isEntityAlive() && get(this.world).getRaidAt(new BlockPos(p)) == this;
		}

		private void updatePlayers() {
			Set<EntityPlayerMP> had = new HashSet<EntityPlayerMP>(this.bar.getPlayers());
			List<EntityPlayerMP> now = new ArrayList<EntityPlayerMP>();

			for (EntityPlayer p : this.world.playerEntities) {
				if (p instanceof EntityPlayerMP && this.validPlayer((EntityPlayerMP) p)) {
					now.add((EntityPlayerMP) p);
				}
			}

			for (EntityPlayerMP p : now) {
				if (!had.contains(p)) {
					this.bar.addPlayer(p);
				}
			}

			for (EntityPlayerMP p : had) {
				if (!now.contains(p)) {
					this.bar.removePlayer(p);
				}
			}
		}

		public void tick() {
			if (this.isStopped()) {
				return;
			}

			if (this.status == Status.ONGOING) {
				boolean was = this.active;
				this.active = this.world.isBlockLoaded(this.center);

				if (this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
					this.stop();
					return;
				}

				if (was != this.active) {
					this.bar.setVisible(this.active);
				}

				if (!this.active) {
					return;
				}

				if (!isVillage(this.world, this.center)) {
					this.moveRaidCenterToNearbyVillage();
				}

				if (!isVillage(this.world, this.center)) {
					if (this.groupsSpawned > 0) {
						this.status = Status.LOSS;
					} else {
						this.stop();
					}
				}

				++this.ticksActive;

				if (this.ticksActive >= 48000L) {
					this.stop();
					return;
				}

				int alive = this.getTotalRaidersAlive();

				if (alive == 0 && this.hasMoreWaves()) {
					if (this.raidCooldownTicks <= 0) {
						if (this.raidCooldownTicks == 0 && this.groupsSpawned > 0) {
							this.raidCooldownTicks = 300;
							this.bar.setName(new TextComponentTranslation("event.minecraft.raid"));
							return;
						}
					} else {
						boolean have = this.waveSpawnPos != null;
						boolean find = !have && this.raidCooldownTicks % 5 == 0;

						if (have && !this.world.isBlockLoaded(this.waveSpawnPos)) {
							find = true;
						}

						if (find) {
							int j = 0;

							if (this.raidCooldownTicks < 100) {
								j = 1;
							} else if (this.raidCooldownTicks < 40) {
								j = 2;
							}

							this.waveSpawnPos = this.getValidSpawnPos(j);
						}

						if (this.raidCooldownTicks == 300 || this.raidCooldownTicks % 20 == 0) {
							this.updatePlayers();
						}

						--this.raidCooldownTicks;
						this.bar.setPercent(MathHelper.clamp((300 - this.raidCooldownTicks) / 300.0F, 0.0F, 1.0F));
					}
				}

				if (this.ticksActive % 20L == 0L) {
					this.updatePlayers();
					this.updateRaiders();

					if (alive > 0 && alive <= 2) {
						ITextComponent name = new TextComponentTranslation("event.minecraft.raid");
						name.appendSibling(new TextComponentString(" - "));
						name.appendSibling(new TextComponentTranslation("event.minecraft.raid.raiders_remaining",
								Integer.valueOf(alive)));
						this.bar.setName(name);
					} else {
						this.bar.setName(new TextComponentTranslation("event.minecraft.raid"));
					}
				}

				boolean horn = false;
				int tries = 0;

				while (this.shouldSpawnGroup()) {
					BlockPos at = this.waveSpawnPos != null ? this.waveSpawnPos : this.findRandomSpawnPos(tries, 20);

					if (at != null) {
						this.started = true;
						this.spawnGroup(at);

						if (!horn) {
							this.playSound(at);
							horn = true;
						}
					} else {
						++tries;
					}

					if (tries > 3) {
						this.stop();
						break;
					}
				}

				if (this.isStarted() && !this.hasMoreWaves() && alive == 0) {
					if (this.postRaidTicks < 40) {
						++this.postRaidTicks;
					} else {
						this.status = Status.VICTORY;

						for (EaglercraftUUID u : this.heroes) {
							Entity e = this.world instanceof WorldServer ? ((WorldServer) this.world).getEntityFromUuid(u) : null;

							if (e instanceof EntityLivingBase && !(e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator())) {
								((EntityLivingBase) e).addPotionEffect(new PotionEffect(AeroPotions.HERO_OF_THE_VILLAGE, 48000,
										this.badOmenLevel - 1, false, false));

								if (e instanceof EntityPlayer) {
									net.minecraft.advancements.critereon.AeroEventTrigger.fire((EntityPlayer) e, "adventure/hero_of_the_village"); // (1.20's raid_win)
								}
							}
						}
					}
				}

				get(this.world).markDirty();
			} else if (this.isOver()) {
				++this.celebrationTicks;

				if (this.celebrationTicks >= 600) {
					this.stop();
					return;
				}

				if (this.celebrationTicks % 20 == 0) {
					this.updatePlayers();
					this.bar.setVisible(true);
					ITextComponent name = new TextComponentTranslation("event.minecraft.raid");
					name.appendSibling(new TextComponentString(" - "));

					if (this.isVictory()) {
						this.bar.setPercent(0.0F);
						name.appendSibling(new TextComponentTranslation("event.minecraft.raid.victory"));
					} else {
						name.appendSibling(new TextComponentTranslation("event.minecraft.raid.defeat"));
					}

					this.bar.setName(name);
				}
			}
		}

		/** 1.20's moveRaidCenterToNearbyVillageSection: the closest section within 2 that is in the village. */
		private void moveRaidCenterToNearbyVillage() {
			int sx = this.center.getX() >> 4, sy = this.center.getY() >> 4, sz = this.center.getZ() >> 4;
			BlockPos best = null;
			double bestD = Double.MAX_VALUE;

			for (int x = sx - 2; x <= sx + 2; ++x) {
				for (int y = Math.max(0, sy - 2); y <= Math.min(15, sy + 2); ++y) {
					for (int z = sz - 2; z <= sz + 2; ++z) {
						BlockPos c = new BlockPos((x << 4) + 8, (y << 4) + 8, (z << 4) + 8);
						double d = c.distanceSq(this.center);

						if (d < bestD && isVillage(this.world, c)) {
							bestD = d;
							best = c;
						}
					}
				}
			}

			if (best != null) {
				this.center = best;
			}
		}

		private BlockPos getValidSpawnPos(int offsetMultiplier) {
			for (int i = 0; i < 3; ++i) {
				BlockPos p = this.findRandomSpawnPos(offsetMultiplier, 1);

				if (p != null) {
					return p;
				}
			}

			return null;
		}

		private boolean hasMoreWaves() {
			return this.hasBonusWave() ? !this.hasSpawnedBonusWave() : !this.isFinalWave();
		}

		private boolean isFinalWave() {
			return this.groupsSpawned == this.numGroups;
		}

		private boolean hasBonusWave() {
			return this.badOmenLevel > 1;
		}

		private boolean hasSpawnedBonusWave() {
			return this.groupsSpawned > this.numGroups;
		}

		private boolean shouldSpawnBonusGroup() {
			return this.isFinalWave() && this.getTotalRaidersAlive() == 0 && this.hasBonusWave();
		}

		/** Raiders gone, dead, too far (112+ blocks) or wandering outside the village too long leave the raid. */
		private void updateRaiders() {
			Set<EntityMob> leave = new HashSet<EntityMob>();

			for (Set<EntityMob> set : this.groupRaiders.values()) {
				for (EntityMob r : set) {
					BlockPos p = new BlockPos(r);

					if (!r.isDead && r.world == this.world && this.center.distanceSq(p) < 12544.0D) {
						if (r.ticksExisted > 600) {
							if (!this.world.loadedEntityList.contains(r)) {
								leave.add(r);
							}

							if (!isVillage(this.world, p) && r.getAge() > 2400) {
								++r.aeroTicksOutsideRaid;
							}

							if (r.aeroTicksOutsideRaid >= 30) {
								leave.add(r);
							}
						}
					} else {
						leave.add(r);
					}
				}
			}

			for (EntityMob r : leave) {
				this.removeFromRaid(r, true);
			}
		}

		/** The raid horn, heard by everyone within 64 blocks (or in the raid), 13 blocks off towards the raiders. */
		private void playSound(BlockPos pos) {
			Collection<EntityPlayerMP> inRaid = this.bar.getPlayers();

			for (EntityPlayer p : this.world.playerEntities) {
				if (!(p instanceof EntityPlayerMP)) {
					continue;
				}

				double dx = pos.getX() + 0.5D - p.posX, dz = pos.getZ() + 0.5D - p.posZ;
				double d0 = Math.sqrt(dx * dx + dz * dz);

				if (d0 <= 64.0D || inRaid.contains(p)) {
					double x = d0 < 1.0E-4D ? p.posX : p.posX + 13.0D / d0 * dx;
					double z = d0 < 1.0E-4D ? p.posZ : p.posZ + 13.0D / d0 * dz;
					((EntityPlayerMP) p).connection.sendPacket(new SPacketSoundEffect(AeroSounds.RAID_HORN,
							SoundCategory.NEUTRAL, x, p.posY, z, 64.0F, 1.0F));
				}
			}
		}

		private void spawnGroup(BlockPos pos) {
			boolean leaderSet = false;
			int wave = this.groupsSpawned + 1;
			this.totalHealth = 0.0F;
			DifficultyInstance di = this.world.getDifficultyForLocation(pos);
			boolean bonus = this.shouldSpawnBonusGroup();

			for (RaiderType type : RaiderType.values()) {
				int n = this.getDefaultNumSpawns(type, wave, bonus) + this.getPotentialBonusSpawns(type, wave, bonus);
				int ravagers = 0;

				for (int i = 0; i < n; ++i) {
					EntityMob raider = type.create(this.world);

					if (!leaderSet && AeroRaider.canBeLeader(raider)) {
						raider.aeroPatrolLeader = true;
						this.setLeader(wave, raider);
						leaderSet = true;
					}

					this.joinRaid(wave, raider, pos, false);

					if (type == RaiderType.RAVAGER) {
						EntityMob rider = null;

						if (wave == getNumGroups(EnumDifficulty.NORMAL)) {
							rider = new EntityPillager(this.world);
						} else if (wave >= getNumGroups(EnumDifficulty.HARD)) {
							rider = ravagers == 0 ? new EntityEvoker(this.world) : new EntityVindicator(this.world);
						}

						++ravagers;

						if (rider != null) {
							this.joinRaid(wave, rider, pos, false);
							rider.setLocationAndAngles(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 0.0F, 0.0F);
							rider.startRiding(raider);
						}
					}
				}
			}

			this.waveSpawnPos = null;
			++this.groupsSpawned;
			this.updateBossbar();
			get(this.world).markDirty();
		}

		/** A raider joins wave {@code wave}: placed and spawned at pos unless it's one that was recruited. */
		public void joinRaid(int wave, EntityMob raider, @Nullable BlockPos pos, boolean recruited) {
			if (this.addWaveMob(wave, raider, true)) {
				raider.aeroRaidId = this.id;
				raider.aeroWave = wave;
				raider.aeroCanJoinRaid = true;
				raider.aeroTicksOutsideRaid = 0;

				if (!recruited && pos != null) {
					raider.setLocationAndAngles(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D,
							this.random.nextFloat() * 360.0F, 0.0F);
					raider.aeroSpawnType = AeroRaider.SPAWN_EVENT;
					raider.onInitialSpawn(this.world.getDifficultyForLocation(pos), null);
					AeroRaider.applyRaidBuffs(raider, this, wave);
					raider.onGround = true;
					this.world.spawnEntityInWorld(raider);
				}
			}
		}

		public void updateBossbar() {
			this.bar.setPercent(this.totalHealth <= 0.0F ? 0.0F
					: MathHelper.clamp(this.getHealthOfLivingRaiders() / this.totalHealth, 0.0F, 1.0F));
		}

		public float getHealthOfLivingRaiders() {
			float f = 0.0F;

			for (Set<EntityMob> set : this.groupRaiders.values()) {
				for (EntityMob r : set) {
					f += r.getHealth();
				}
			}

			return f;
		}

		private boolean shouldSpawnGroup() {
			return this.raidCooldownTicks == 0 && (this.groupsSpawned < this.numGroups || this.shouldSpawnBonusGroup())
					&& this.getTotalRaidersAlive() == 0;
		}

		public int getTotalRaidersAlive() {
			int n = 0;

			for (Set<EntityMob> set : this.groupRaiders.values()) {
				n += set.size();
			}

			return n;
		}

		public List<EntityMob> getAllRaiders() {
			List<EntityMob> l = new ArrayList<EntityMob>();

			for (Set<EntityMob> set : this.groupRaiders.values()) {
				l.addAll(set);
			}

			return l;
		}

		public boolean contains(EntityMob raider) {
			Set<EntityMob> set = this.groupRaiders.get(Integer.valueOf(raider.aeroWave));
			return set != null && set.contains(raider);
		}

		public void removeFromRaid(EntityMob raider, boolean wanderedOff) {
			Set<EntityMob> set = this.groupRaiders.get(Integer.valueOf(raider.aeroWave));

			if (set != null && set.remove(raider)) {
				if (wanderedOff) {
					this.totalHealth -= raider.getHealth();
				}

				raider.aeroRaidId = 0;
				this.updateBossbar();
				get(this.world).markDirty();
			}
		}

		public boolean addWaveMob(int wave, EntityMob raider, boolean counted) {
			Set<EntityMob> set = this.groupRaiders.get(Integer.valueOf(wave));

			if (set == null) {
				set = new HashSet<EntityMob>();
				this.groupRaiders.put(Integer.valueOf(wave), set);
			}

			EntityMob old = null;

			for (EntityMob r : set) {
				if (r.getUniqueID().equals(raider.getUniqueID())) {
					old = r;
					break;
				}
			}

			if (old != null) {
				set.remove(old);
			}

			set.add(raider);

			if (counted) {
				this.totalHealth += raider.getHealth();
			}

			this.updateBossbar();
			get(this.world).markDirty();
			return true;
		}

		public void setLeader(int wave, EntityMob raider) {
			this.groupToLeader.put(Integer.valueOf(wave), raider);
			raider.setItemStackToSlot(EntityEquipmentSlot.HEAD, ominousBanner());
			raider.setDropChance(EntityEquipmentSlot.HEAD, 2.0F);
		}

		public void removeLeader(int wave) {
			this.groupToLeader.remove(Integer.valueOf(wave));
		}

		@Nullable
		public EntityMob getLeader(int wave) {
			return this.groupToLeader.get(Integer.valueOf(wave));
		}

		public void addHeroOfTheVillage(Entity e) {
			this.heroes.add(e.getUniqueID());
		}

		/** A spot 32 (or 64) blocks from the centre, out of the village unless late, on the ground. */
		@Nullable
		BlockPos findRandomSpawnPos(int offsetMultiplier, int maxTry) {
			int i = offsetMultiplier == 0 ? 2 : 2 - offsetMultiplier;

			for (int k = 0; k < maxTry; ++k) {
				float f = this.world.rand.nextFloat() * ((float) Math.PI * 2F);
				int x = this.center.getX() + MathHelper.floor(MathHelper.cos(f) * 32.0F * i) + this.world.rand.nextInt(5);
				int z = this.center.getZ() + MathHelper.floor(MathHelper.sin(f) * 32.0F * i) + this.world.rand.nextInt(5);
				BlockPos p = new BlockPos(x, 0, z);

				if (!this.world.isBlockLoaded(p)) {
					continue;
				}

				p = this.world.getHeight(p);

				if (!isVillage(this.world, p) || offsetMultiplier >= 2) {
					if (this.world.isAreaLoaded(p.add(-10, 0, -10), p.add(10, 0, 10)) && okForRavager(this.world, p)) {
						return p;
					}
				}
			}

			return null;
		}

		/** Room for a ravager (on the ground, not in liquid), or snow on the ground. */
		static boolean okForRavager(World w, BlockPos p) {
			IBlockState below = w.getBlockState(p.down());

			if (below.getMaterial().isLiquid()) {
				return false;
			}

			for (int dy = 0; dy < 3; ++dy) {
				if (w.getBlockState(p.up(dy)).getMaterial().blocksMovement()
						|| w.getBlockState(p.up(dy)).getMaterial().isLiquid()) {
					return false;
				}
			}

			return below.isFullyOpaque() || below.getBlock() == Blocks.SNOW_LAYER || below.getMaterial() == Material.CRAFTED_SNOW;
		}

		private int getDefaultNumSpawns(RaiderType type, int wave, boolean bonus) {
			int[] a = type.spawnsPerWave;
			int i = bonus ? this.numGroups : wave;
			return i >= 0 && i < a.length ? a[i] : 0;
		}

		private int getPotentialBonusSpawns(RaiderType type, int wave, boolean bonus) {
			EnumDifficulty d = this.world.getDifficulty();
			boolean easy = d == EnumDifficulty.EASY, normal = d == EnumDifficulty.NORMAL;
			int i;

			switch (type) {
			case WITCH:
				if (easy || wave <= 2 || wave == 4) {
					return 0;
				}

				i = 1;
				break;
			case PILLAGER:
			case VINDICATOR:
				i = easy ? this.random.nextInt(2) : normal ? 1 : 2;
				break;
			case RAVAGER:
				i = !easy && bonus ? 1 : 0;
				break;
			default:
				return 0;
			}

			return i > 0 ? this.random.nextInt(i + 1) : 0;
		}

		public static int getNumGroups(EnumDifficulty d) {
			switch (d) {
			case EASY:
				return 3;
			case NORMAL:
				return 5;
			case HARD:
				return 7;
			default:
				return 0;
			}
		}

		/** The chance that a raider's weapon is enchanted (by Bad Omen level). */
		public float getEnchantOdds() {
			int i = this.badOmenLevel;
			return i == 2 ? 0.1F : i == 3 ? 0.25F : i == 4 ? 0.5F : i == 5 ? 0.75F : 0.0F;
		}

		static Enchantment ench(String name) {
			return Enchantment.getEnchantmentByLocation(name);
		}

		static void enchant(ItemStack stack, Map<Enchantment, Integer> map) {
			Map<Enchantment, Integer> m = new LinkedHashMap<Enchantment, Integer>();

			for (Map.Entry<Enchantment, Integer> e : map.entrySet()) {
				if (e.getKey() != null) {
					m.put(e.getKey(), e.getValue());
				}
			}

			EnchantmentHelper.setEnchantments(m, stack);
		}
	}
}
