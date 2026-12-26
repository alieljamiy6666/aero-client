package net.minecraft.entity.passive;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.INpc;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityAIWatchClosest2;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntityEvoker;
import net.minecraft.entity.monster.EntityIllusionIllager;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.PotionTypes;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.stats.StatList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the wandering trader. It comes now and then
 * to a player (or the bell of a village near one) with two trader llamas on
 * leads, sells 5 of 1.20's common trades and 1 rare one for emeralds (they
 * don't restock), drinks a potion of invisibility at night and milk in the
 * morning, keeps away from zombies and illagers, and leaves after 40 minutes
 * (48,000 ticks; its llamas go with it).
 */
public class EntityWanderingTrader extends EntityAgeable implements INpc, IMerchant {
	private int despawnDelay;
	@Nullable
	private BlockPos wanderTarget;
	@Nullable
	private EntityPlayer customer;
	@Nullable
	private MerchantRecipeList offers;
	/** ticks left drinking (the potion or milk in its hand) */
	private int drinkingTicks;

	public EntityWanderingTrader(World worldIn) {
		super(worldIn);
		this.setSize(0.6F, 1.95F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new AITrade());
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityZombie.class, 8.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityEvoker.class, 12.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityVindicator.class, 8.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityVex.class, 8.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, net.minecraft.entity.monster.EntityPillager.class, 15.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, EntityIllusionIllager.class, 12.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIAvoidEntity(this, net.minecraft.entity.monster.EntityZoglin.class, 10.0F, 0.5D, 0.5D));
		this.tasks.addTask(1, new EntityAIPanic(this, 0.5D));
		this.tasks.addTask(2, new AIWanderToTarget(this, 2.0D, 0.35D));
		this.tasks.addTask(4, new EntityAIMoveTowardsRestriction(this, 0.35D));
		this.tasks.addTask(8, new EntityAIWanderAvoidWater(this, 0.35D));
		this.tasks.addTask(9, new EntityAIWatchClosest2(this, EntityPlayer.class, 3.0F, 1.0F));
		this.tasks.addTask(10, new EntityAIWatchClosest(this, EntityLiving.class, 8.0F));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.7D);
	}

	@Nullable
	public EntityAgeable createChild(EntityAgeable ageable) {
		return null;
	}

	public boolean isChild() {
		return false;
	}

	protected boolean canDespawn() {
		return false;
	}

	public float getEyeHeight() {
		return 1.62F;
	}

	// ---------------------------------------------------------------- trading

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack held = player.getHeldItem(hand);

		if (held.getItem() == Items.NAME_TAG) {
			held.interactWithEntity(player, this, hand);
			return true;
		} else if (held.getItem() != Items.SPAWN_EGG && this.isEntityAlive() && !this.isTrading()) {
			if (hand == EnumHand.MAIN_HAND) {
				player.addStat(StatList.TALKED_TO_VILLAGER);
			}

			if (this.getRecipes(player).isEmpty()) {
				// (1.20: it shakes its head)
				if (hand == EnumHand.MAIN_HAND && !this.world.isRemote) {
					this.playSound(AeroSounds.WANDERING_TRADER_NO, this.getSoundVolume(), this.getSoundPitch());
				}

				return true;
			}

			if (!this.world.isRemote) {
				this.setCustomer(player);
				player.displayVillagerTradeGui(this);
			}

			return true;
		}

		return super.processInteract(player, hand);
	}

	public void setCustomer(@Nullable EntityPlayer player) {
		this.customer = player;
	}

	@Nullable
	public EntityPlayer getCustomer() {
		return this.customer;
	}

	public boolean isTrading() {
		return this.customer != null;
	}

	public MerchantRecipeList getRecipes(EntityPlayer player) {
		if (this.offers == null) {
			this.offers = new MerchantRecipeList();

			if (!this.world.isRemote) {
				addOffers(this.offers, this.rand);
			}
		}

		return this.offers;
	}

	public void setRecipes(MerchantRecipeList recipeList) {
		this.offers = recipeList;
	}

	public void useRecipe(MerchantRecipe recipe) {
		recipe.incrementToolUses();
		this.livingSoundTime = -this.getTalkInterval();
		this.playSound(AeroSounds.WANDERING_TRADER_YES, this.getSoundVolume(), this.getSoundPitch());

		if (recipe.getRewardsExp()) {
			this.world.spawnEntityInWorld(new EntityXPOrb(this.world, this.posX, this.posY + 0.5D, this.posZ,
					3 + this.rand.nextInt(4)));
		}
	}

	public void verifySellingItem(ItemStack stack) {
		if (!this.world.isRemote && this.livingSoundTime > -this.getTalkInterval() + 20) {
			this.livingSoundTime = -this.getTalkInterval();
			this.playSound(stack.func_190926_b() ? AeroSounds.WANDERING_TRADER_NO : AeroSounds.WANDERING_TRADER_YES,
					this.getSoundVolume(), this.getSoundPitch());
		}
	}

	public World func_190670_t_() {
		return this.world;
	}

	public BlockPos func_190671_u_() {
		return new BlockPos(this);
	}

	/**
	 * 1.20's trades: {item, metadata, emeralds, count, max uses}. The first list
	 * is the common one (5 are picked), the second the rare one (1 is picked).
	 */
	private static final Object[][] COMMON = { { "sea_pickle", 0, 2, 1, 5 }, { "slime_ball", 0, 4, 1, 5 },
			{ "glowstone", 0, 2, 1, 5 }, { "nautilus_shell", 0, 5, 1, 5 }, { "tallgrass", 2, 1, 1, 12 },
			{ "reeds", 0, 1, 1, 8 }, { "pumpkin", 0, 1, 1, 4 }, { "kelp", 0, 3, 1, 12 }, { "cactus", 0, 3, 1, 8 },
			{ "yellow_flower", 0, 1, 1, 12 }, { "red_flower", 0, 1, 1, 12 }, { "red_flower", 1, 1, 1, 8 },
			{ "red_flower", 2, 1, 1, 12 }, { "red_flower", 3, 1, 1, 12 }, { "red_flower", 4, 1, 1, 12 },
			{ "red_flower", 5, 1, 1, 12 }, { "red_flower", 6, 1, 1, 12 }, { "red_flower", 7, 1, 1, 12 },
			{ "red_flower", 8, 1, 1, 12 }, { "cornflower", 0, 1, 1, 12 }, { "lily_of_the_valley", 0, 1, 1, 7 },
			{ "wheat_seeds", 0, 1, 1, 12 }, { "beetroot_seeds", 0, 1, 1, 12 }, { "pumpkin_seeds", 0, 1, 1, 12 },
			{ "melon_seeds", 0, 1, 1, 12 }, { "sapling", 4, 5, 1, 8 }, { "sapling", 2, 5, 1, 8 },
			{ "sapling", 5, 5, 1, 8 }, { "sapling", 3, 5, 1, 8 }, { "sapling", 0, 5, 1, 8 }, { "sapling", 1, 5, 1, 8 },
			{ "cherry_sapling", 0, 5, 1, 8 }, { "mangrove_propagule", 0, 5, 1, 8 },
			// the 16 dyes (1.12's dye item for the ones it has; Aero's own for 1.14's white, blue, brown and black)
			{ "dye", 1, 1, 3, 12 }, { "white_dye", 0, 1, 3, 12 }, { "blue_dye", 0, 1, 3, 12 }, { "dye", 9, 1, 3, 12 },
			{ "black_dye", 0, 1, 3, 12 }, { "dye", 2, 1, 3, 12 }, { "dye", 7, 1, 3, 12 }, { "dye", 13, 1, 3, 12 },
			{ "dye", 11, 1, 3, 12 }, { "dye", 8, 1, 3, 12 }, { "dye", 5, 1, 3, 12 }, { "dye", 12, 1, 3, 12 },
			{ "dye", 10, 1, 3, 12 }, { "dye", 14, 1, 3, 12 }, { "brown_dye", 0, 1, 3, 12 }, { "dye", 6, 1, 3, 12 },
			{ "brain_coral_block", 0, 3, 1, 8 }, { "bubble_coral_block", 0, 3, 1, 8 }, { "fire_coral_block", 0, 3, 1, 8 },
			{ "horn_coral_block", 0, 3, 1, 8 }, { "tube_coral_block", 0, 3, 1, 8 }, { "vine", 0, 1, 1, 12 },
			{ "brown_mushroom", 0, 1, 1, 12 }, { "red_mushroom", 0, 1, 1, 12 }, { "waterlily", 0, 1, 2, 5 },
			{ "small_dripleaf", 0, 1, 2, 5 }, { "sand", 0, 1, 8, 8 }, { "sand", 1, 1, 4, 6 },
			{ "pointed_dripstone", 0, 1, 2, 5 }, { "rooted_dirt", 0, 1, 2, 5 }, { "moss_block", 0, 1, 2, 5 } };
	private static final Object[][] RARE = { { "tropical_fish_bucket", 0, 5, 1, 4 }, { "pufferfish_bucket", 0, 5, 1, 4 },
			{ "packed_ice", 0, 3, 1, 6 }, { "blue_ice", 0, 6, 1, 6 }, { "gunpowder", 0, 1, 1, 8 }, { "dirt", 2, 3, 3, 6 } };

	@Nullable
	private static MerchantRecipe offer(Object[] t) {
		Item item = Item.getByNameOrId((String) t[0]);

		if (item == null || item == Items.AIR) {
			Block b = Block.getBlockFromName((String) t[0]);
			item = b == null ? null : Item.getItemFromBlock(b);
		}

		if (item == null || item == Items.AIR) {
			return null;
		}

		return new MerchantRecipe(new ItemStack(Items.EMERALD, (Integer) t[2]), ItemStack.field_190927_a,
				new ItemStack(item, (Integer) t[3], (Integer) t[1]), 0, (Integer) t[4]);
	}

	/** 5 different common trades and 1 rare one. */
	public static void addOffers(MerchantRecipeList list, EaglercraftRandom rand) {
		List<Integer> picks = new ArrayList<Integer>();

		for (int i = 0; i < COMMON.length; ++i) {
			picks.add(Integer.valueOf(i));
		}

		for (int n = 0; n < 5 && !picks.isEmpty(); ++n) {
			MerchantRecipe r = offer(COMMON[picks.remove(rand.nextInt(picks.size())).intValue()]);

			if (r != null) {
				list.add(r);
			}
		}

		MerchantRecipe rare = offer(RARE[rand.nextInt(RARE.length)]);

		if (rare != null) {
			list.add(rare);
		}
	}

	// ---------------------------------------------------------------- living

	public int getDespawnDelay() {
		return this.despawnDelay;
	}

	public void setDespawnDelay(int ticks) {
		this.despawnDelay = ticks;
	}

	@Nullable
	public BlockPos getWanderTarget() {
		return this.wanderTarget;
	}

	public void setWanderTarget(@Nullable BlockPos pos) {
		this.wanderTarget = pos;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (!this.world.isRemote) {
			this.tickDrinking();

			// it leaves when its time is up (not while trading)
			if (this.despawnDelay > 0 && !this.isTrading() && --this.despawnDelay == 0) {
				this.setDead();
			}
		}
	}

	/** At night it drinks invisibility (1.20's UseItemGoal), in the day milk once it's invisible. */
	private void tickDrinking() {
		if (this.drinkingTicks > 0) {
			if (--this.drinkingTicks % 4 == 0 && this.drinkingTicks > 0) {
				ItemStack held = this.getHeldItemMainhand();
				this.playSound(held.getItem() == Items.MILK_BUCKET ? AeroSounds.WANDERING_TRADER_DRINK_MILK
						: AeroSounds.WANDERING_TRADER_DRINK_POTION, 0.5F, this.world.rand.nextFloat() * 0.1F + 0.9F);
			}

			if (this.drinkingTicks == 0) {
				ItemStack held = this.getHeldItemMainhand();

				if (held.getItem() == Items.MILK_BUCKET) {
					this.clearActivePotions();
					this.playSound(AeroSounds.WANDERING_TRADER_REAPPEARED, 1.0F, 1.0F);
				} else {
					this.addPotionEffect(new PotionEffect(MobEffects.INVISIBILITY, 3600));
					this.playSound(AeroSounds.WANDERING_TRADER_DISAPPEARED, 1.0F, 1.0F);
				}

				this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ItemStack.field_190927_a);
			}

			return;
		}

		if (this.isTrading()) {
			return;
		}

		boolean night = !this.world.isDaytime();

		if (night && !this.isInvisible() && !this.isPotionActive(MobEffects.INVISIBILITY)) {
			this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND,
					PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.INVISIBILITY));
			this.drinkingTicks = 32;
		} else if (!night && this.isPotionActive(MobEffects.INVISIBILITY)) {
			this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.MILK_BUCKET));
			this.drinkingTicks = 32;
		}
	}

	public void onDeath(DamageSource cause) {
		super.onDeath(cause);
		this.setCustomer(null);
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("DespawnDelay", this.despawnDelay);

		if (this.wanderTarget != null) {
			NBTTagCompound t = new NBTTagCompound();
			t.setInteger("X", this.wanderTarget.getX());
			t.setInteger("Y", this.wanderTarget.getY());
			t.setInteger("Z", this.wanderTarget.getZ());
			compound.setTag("WanderTarget", t);
		}

		if (this.offers != null) {
			compound.setTag("Offers", this.offers.getRecipiesAsTags());
		}
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.despawnDelay = compound.getInteger("DespawnDelay");

		if (compound.hasKey("WanderTarget", 10)) {
			NBTTagCompound t = compound.getCompoundTag("WanderTarget");
			this.wanderTarget = new BlockPos(t.getInteger("X"), t.getInteger("Y"), t.getInteger("Z"));
		}

		if (compound.hasKey("Offers", 10)) {
			this.offers = new MerchantRecipeList(compound.getCompoundTag("Offers"));
		}

		this.setGrowingAge(0);
	}

	// ---------------------------------------------------------------- sounds

	protected SoundEvent getAmbientSound() {
		return this.isTrading() ? AeroSounds.WANDERING_TRADER_TRADE : AeroSounds.WANDERING_TRADER_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.WANDERING_TRADER_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.WANDERING_TRADER_DEATH;
	}

	// ---------------------------------------------------------------- AI

	/** Stands still facing the player it trades with. */
	class AITrade extends EntityAIBase {
		AITrade() {
			this.setMutexBits(5);
		}

		public boolean shouldExecute() {
			EntityPlayer p = EntityWanderingTrader.this.customer;
			return p != null && EntityWanderingTrader.this.isEntityAlive() && !EntityWanderingTrader.this.isInWater()
					&& EntityWanderingTrader.this.onGround && EntityWanderingTrader.this.getDistanceSqToEntity(p) <= 16.0D
					&& p.openContainer != null;
		}

		public void startExecuting() {
			EntityWanderingTrader.this.getNavigator().clearPathEntity();
		}

		public void updateTask() {
			EntityPlayer p = EntityWanderingTrader.this.customer;

			if (p != null) {
				EntityWanderingTrader.this.getLookHelper().setLookPositionWithEntity(p, 30.0F, 30.0F);
			}
		}

		public void resetTask() {
			EntityWanderingTrader.this.setCustomer(null);
		}
	}

	/** 1.20's WanderToPositionGoal: heads for its target (10 blocks at a time) when farther than 2 blocks. */
	static class AIWanderToTarget extends EntityAIBase {
		private final EntityWanderingTrader trader;
		private final double stopDistance, speed;

		AIWanderToTarget(EntityWanderingTrader trader, double stopDistance, double speed) {
			this.trader = trader;
			this.stopDistance = stopDistance;
			this.speed = speed;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			BlockPos t = this.trader.wanderTarget;
			return t != null && this.trader.getDistanceSq(t) > this.stopDistance * this.stopDistance;
		}

		public void resetTask() {
			this.trader.wanderTarget = null;
			this.trader.getNavigator().clearPathEntity();
		}

		public void updateTask() {
			BlockPos t = this.trader.wanderTarget;

			if (t != null && this.trader.getNavigator().noPath()) {
				Vec3d to = new Vec3d(t.getX() + 0.5D, t.getY(), t.getZ() + 0.5D);
				Vec3d at = new Vec3d(this.trader.posX, this.trader.posY, this.trader.posZ);

				if (at.squareDistanceTo(to) > 100.0D) {
					Vec3d dir = to.subtract(at).normalize();
					to = at.addVector(dir.xCoord * 10.0D, 0.0D, dir.zCoord * 10.0D);
					Vec3d r = RandomPositionGenerator.findRandomTargetBlockTowards(this.trader, 10, 7, to);

					if (r != null) {
						to = r;
					}
				}

				this.trader.getNavigator().tryMoveToXYZ(to.xCoord, to.yCoord, to.zCoord, this.speed);
			}
		}
	}

	// ---------------------------------------------------------------- the spawner (1.20's WanderingTraderSpawner)

	/**
	 * Every 1200 ticks; once a day (24,000 ticks) it tries, with a chance that
	 * grows 25% -> 50% -> 75% each failed day, and then 1 in 10: a trader at a
	 * free spot within 48 blocks of a random player (or the bell of a village
	 * near one), with two trader llamas. Returns the trader, or null.
	 */
	@Nullable
	public static EntityWanderingTrader spawnerTick(net.minecraft.world.WorldServer world) {
		if (world.getGameRules().hasRule("doTraderSpawning") && !world.getGameRules().getBoolean("doTraderSpawning")) {
			return null;
		}

		net.minecraft.world.AeroRaids data = net.minecraft.world.AeroRaids.get(world);

		if (--data.traderTickDelay > 0) {
			return null;
		}

		data.traderTickDelay = 1200;
		data.traderSpawnDelay -= 1200;
		data.markDirty();

		if (data.traderSpawnDelay > 0) {
			return null;
		}

		data.traderSpawnDelay = 24000;
		int chance = data.traderSpawnChance;
		data.traderSpawnChance = MathHelper.clamp(chance + 25, 25, 75);

		if (world.rand.nextInt(100) > chance) {
			return null;
		}

		EntityWanderingTrader t = spawnNear(world, null, false);

		if (t != null) {
			data.traderSpawnChance = 25;
		}

		return t;
	}

	/** The trader and its llamas near a random player ({@code forced}: that player, no 1-in-10). */
	@Nullable
	public static EntityWanderingTrader spawnNear(World world, @Nullable EntityPlayer forced, boolean always) {
		EntityPlayer player = forced;

		if (player == null) {
			List<EntityPlayer> players = new ArrayList<EntityPlayer>();

			for (EntityPlayer p : world.playerEntities) {
				if (p.isEntityAlive() && !p.isSpectator()) {
					players.add(p);
				}
			}

			if (players.isEmpty()) {
				return null;
			}

			player = players.get(world.rand.nextInt(players.size()));
		}

		if (!always && world.rand.nextInt(10) != 0) {
			return null;
		}

		BlockPos at = new BlockPos(player);
		BlockPos target = at;
		net.minecraft.world.AeroPoi.Record bell = null;
		double best = Double.MAX_VALUE;

		for (net.minecraft.world.AeroPoi.Record r : net.minecraft.world.AeroPoi.get(world).inRange(
				ty -> ty == net.minecraft.world.AeroPoi.Type.MEETING, at, 48, net.minecraft.world.AeroPoi.Occupancy.ANY)) {
			double d = r.pos.distanceSq(at);

			if (d < best) {
				best = d;
				bell = r;
			}
		}

		if (bell != null) {
			target = bell.pos;
		}

		BlockPos spot = findSpot(world, target, 48);

		if (spot == null) {
			return null;
		}

		EntityWanderingTrader trader = new EntityWanderingTrader(world);
		trader.setLocationAndAngles(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
		trader.onInitialSpawn(world.getDifficultyForLocation(spot), null);
		world.spawnEntityInWorld(trader);

		for (int i = 0; i < 2; ++i) {
			BlockPos l = findSpot(world, new BlockPos(trader), 4);

			if (l != null) {
				EntityTraderLlama llama = new EntityTraderLlama(world);
				llama.setLocationAndAngles(l.getX() + 0.5D, l.getY(), l.getZ() + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
				llama.onInitialSpawn(world.getDifficultyForLocation(l), null);
				llama.setGrowingAge(0);
				world.spawnEntityInWorld(llama);
				llama.setLeashedToEntity(trader, true);
			}
		}

		trader.setDespawnDelay(48000);
		trader.setWanderTarget(target);
		trader.setHomePosAndDistance(target, 16);
		return trader;
	}

	/** 1.20's hasEnoughSpace: nothing solid in the 2x3x2 blocks from here. */
	private static boolean hasEnoughSpace(World world, BlockPos p) {
		for (int x = 0; x <= 1; ++x) {
			for (int y = 0; y <= 2; ++y) {
				for (int z = 0; z <= 1; ++z) {
					BlockPos q = p.add(x, y, z);

					if (world.getBlockState(q).getCollisionBoundingBox(world, q) != Block.NULL_AABB) {
						return false;
					}
				}
			}
		}

		return true;
	}

	/** 1.20's findSpawnPositionNear: 10 tries at the ground within {@code range}, with room. */
	@Nullable
	private static BlockPos findSpot(World world, BlockPos around, int range) {
		for (int i = 0; i < 10; ++i) {
			int x = around.getX() + world.rand.nextInt(range * 2) - range;
			int z = around.getZ() + world.rand.nextInt(range * 2) - range;
			BlockPos p = world.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z));

			if (net.minecraft.world.WorldEntitySpawner.canCreatureTypeSpawnAtLocation(EntityLiving.SpawnPlacementType.ON_GROUND,
					world, p) && hasEnoughSpace(world, p) && !world.getBlockState(p).getMaterial().isLiquid()
					&& !world.getBlockState(p.down()).getMaterial().isLiquid()) {
				return p;
			}
		}

		return null;
	}
}
