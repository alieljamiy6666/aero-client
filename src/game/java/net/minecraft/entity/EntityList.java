package net.minecraft.entity;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.item.EntityEnderEye;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.item.EntityExpBottle;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.item.EntityFireworkRocket;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.item.EntityMinecartChest;
import net.minecraft.entity.item.EntityMinecartCommandBlock;
import net.minecraft.entity.item.EntityMinecartEmpty;
import net.minecraft.entity.item.EntityMinecartFurnace;
import net.minecraft.entity.item.EntityMinecartHopper;
import net.minecraft.entity.item.EntityMinecartMobSpawner;
import net.minecraft.entity.item.EntityMinecartTNT;
import net.minecraft.entity.item.EntityPainting;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityElderGuardian;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityEndermite;
import net.minecraft.entity.monster.EntityEvoker;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityGiantZombie;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityIllusionIllager;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.monster.EntityShulker;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityDonkey;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.passive.EntityMule;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntitySkeletonHorse;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.passive.EntityZombieHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityDragonFireball;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.entity.projectile.EntityEvokerFangs;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.entity.projectile.EntityLlamaSpit;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntityShulkerBullet;
import net.minecraft.entity.projectile.EntitySmallFireball;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.entity.projectile.EntitySpectralArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.entity.projectile.EntityWitherSkull;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.stats.StatBase;
import net.minecraft.stats.StatList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.RegistryNamespaced;
import net.minecraft.world.World;
import net.peyton.eagler.minecraft.EntityConstructor;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class EntityList {
	public static final ResourceLocation field_191307_a = new ResourceLocation("lightning_bolt");
	private static final ResourceLocation field_191310_e = new ResourceLocation("player");
	private static final Logger LOGGER = LogManager.getLogger();
	public static final RegistryNamespaced<ResourceLocation, Class<? extends Entity>> field_191308_b = new RegistryNamespaced<ResourceLocation, Class<? extends Entity>>();
	public static final Map<ResourceLocation, EntityList.EntityEggInfo> ENTITY_EGGS = Maps.<ResourceLocation, EntityList.EntityEggInfo>newLinkedHashMap();
	public static final Set<ResourceLocation> field_191309_d = Sets.<ResourceLocation>newHashSet();
	private static final List<String> field_191311_g = Lists.<String>newArrayList();

	private static final Map<Class<? extends Entity>, EntityConstructor<? extends Entity>> classToConstructorMapping = Maps
			.newHashMap();

	@Nullable
	public static ResourceLocation func_191301_a(Entity p_191301_0_) {
		return func_191306_a(p_191301_0_.getClass());
	}

	@Nullable
	public static ResourceLocation func_191306_a(Class<? extends Entity> p_191306_0_) {
		return field_191308_b.getNameForObject(p_191306_0_);
	}

	@Nullable

	/**
	 * Gets the string representation of a specific entity.
	 */
	public static String getEntityString(Entity entityIn) {
		int i = field_191308_b.getIDForObject(entityIn.getClass());
		return i == -1 ? null : (String) field_191311_g.get(i);
	}

	@Nullable
	public static String func_191302_a(@Nullable ResourceLocation p_191302_0_) {
		int i = field_191308_b.getIDForObject(field_191308_b.getObject(p_191302_0_));
		return i == -1 ? null : (String) field_191311_g.get(i);
	}

	@Nullable
	public static Class<? extends Entity> getClassFromID(int entityID) {
		return (Class) field_191308_b.getObjectById(entityID);
	}

	@Nullable
	public static Class<? extends Entity> func_192839_a(String p_192839_0_) {
		return (Class) field_191308_b.getObject(new ResourceLocation(p_192839_0_));
	}

	@Nullable
	public static Entity func_191304_a(@Nullable Class<? extends Entity> p_191304_0_, World p_191304_1_) {
		Entity entity = null;

		if (p_191304_0_ == null) {
			return null;
		} else {
			try {
				EntityConstructor<? extends Entity> constructor = classToConstructorMapping.get(p_191304_0_);
				if (constructor != null) {
					entity = constructor.createEntity(p_191304_1_);
				}
			} catch (Exception exception) {
				exception.printStackTrace();
			}
		}

		return entity;
	}

	@Nullable

	/**
	 * Create a new instance of an entity in the world by using an entity ID.
	 */
	public static Entity createEntityByID(int entityID, World worldIn) {
		return func_191304_a(getClassFromID(entityID), worldIn);
	}

	@Nullable
	public static Entity createEntityByIDFromName(ResourceLocation name, World worldIn) {
		return func_191304_a(field_191308_b.getObject(name), worldIn);
	}

	public static Entity createEntityByClassUnsafe(Class<? extends Entity> entityClass, World worldIn) {
		EntityConstructor<? extends Entity> constructor = classToConstructorMapping.get(entityClass);
		if (constructor != null) {
			return constructor.createEntity(worldIn);
		}
		return null;
	}

	@Nullable

	/**
	 * create a new instance of an entity from NBT store
	 */
	public static Entity createEntityFromNBT(NBTTagCompound nbt, World worldIn) {
		ResourceLocation resourcelocation = new ResourceLocation(nbt.getString("id"));
		Entity entity = createEntityByIDFromName(resourcelocation, worldIn);

		if (entity == null) {
			LOGGER.warn("Skipping Entity with id {}", (Object) resourcelocation);
		} else {
			entity.readFromNBT(nbt);
		}

		return entity;
	}

	public static Set<ResourceLocation> getEntityNameList() {
		return field_191309_d;
	}

	public static boolean isStringEntityName(Entity entityIn, ResourceLocation entityName) {
		ResourceLocation resourcelocation = func_191306_a(entityIn.getClass());

		if (resourcelocation != null) {
			return resourcelocation.equals(entityName);
		} else if (entityIn instanceof EntityPlayer) {
			return field_191310_e.equals(entityName);
		} else {
			return entityIn instanceof EntityLightningBolt ? field_191307_a.equals(entityName) : false;
		}
	}

	public static boolean isStringValidEntityName(ResourceLocation entityName) {
		return field_191310_e.equals(entityName) || getEntityNameList().contains(entityName);
	}

	public static String func_192840_b() {
		StringBuilder stringbuilder = new StringBuilder();

		for (ResourceLocation resourcelocation : getEntityNameList()) {
			stringbuilder.append((Object) resourcelocation).append(", ");
		}

		stringbuilder.append((Object) field_191310_e);
		return stringbuilder.toString();
	}

	public static void init() {
		func_191303_a(1, "item", EntityItem.class, EntityItem::new, "Item");
		func_191303_a(2, "xp_orb", EntityXPOrb.class, EntityXPOrb::new, "XPOrb");
		func_191303_a(3, "area_effect_cloud", EntityAreaEffectCloud.class, EntityAreaEffectCloud::new,
				"AreaEffectCloud");
		func_191303_a(4, "elder_guardian", EntityElderGuardian.class, EntityElderGuardian::new, "ElderGuardian");
		func_191303_a(5, "wither_skeleton", EntityWitherSkeleton.class, EntityWitherSkeleton::new, "WitherSkeleton");
		func_191303_a(6, "stray", EntityStray.class, EntityStray::new, "Stray");
		func_191303_a(7, "egg", EntityEgg.class, EntityEgg::new, "ThrownEgg");
		func_191303_a(8, "leash_knot", EntityLeashKnot.class, EntityLeashKnot::new, "LeashKnot");
		func_191303_a(9, "painting", EntityPainting.class, EntityPainting::new, "Painting");
		func_191303_a(10, "arrow", EntityTippedArrow.class, EntityTippedArrow::new, "Arrow");
		func_191303_a(11, "snowball", EntitySnowball.class, EntitySnowball::new, "Snowball");
		func_191303_a(12, "fireball", EntityLargeFireball.class, EntityLargeFireball::new, "Fireball");
		func_191303_a(13, "small_fireball", EntitySmallFireball.class, EntitySmallFireball::new, "SmallFireball");
		func_191303_a(14, "ender_pearl", EntityEnderPearl.class, EntityEnderPearl::new, "ThrownEnderpearl");
		func_191303_a(15, "eye_of_ender_signal", EntityEnderEye.class, EntityEnderEye::new, "EyeOfEnderSignal");
		func_191303_a(16, "potion", EntityPotion.class, EntityPotion::new, "ThrownPotion");
		func_191303_a(17, "xp_bottle", EntityExpBottle.class, EntityExpBottle::new, "ThrownExpBottle");
		func_191303_a(18, "item_frame", EntityItemFrame.class, EntityItemFrame::new, "ItemFrame");
		func_191303_a(19, "wither_skull", EntityWitherSkull.class, EntityWitherSkull::new, "WitherSkull");
		func_191303_a(20, "tnt", EntityTNTPrimed.class, EntityTNTPrimed::new, "PrimedTnt");
		func_191303_a(21, "falling_block", EntityFallingBlock.class, EntityFallingBlock::new, "FallingSand");
		func_191303_a(22, "fireworks_rocket", EntityFireworkRocket.class, EntityFireworkRocket::new,
				"FireworksRocketEntity");
		func_191303_a(23, "husk", EntityHusk.class, EntityHusk::new, "Husk");
		func_191303_a(24, "spectral_arrow", EntitySpectralArrow.class, EntitySpectralArrow::new, "SpectralArrow");
		func_191303_a(25, "shulker_bullet", EntityShulkerBullet.class, EntityShulkerBullet::new, "ShulkerBullet");
		func_191303_a(26, "dragon_fireball", EntityDragonFireball.class, EntityDragonFireball::new, "DragonFireball");
		func_191303_a(27, "zombie_villager", EntityZombieVillager.class, EntityZombieVillager::new, "ZombieVillager");
		func_191303_a(28, "skeleton_horse", EntitySkeletonHorse.class, EntitySkeletonHorse::new, "SkeletonHorse");
		func_191303_a(29, "zombie_horse", EntityZombieHorse.class, EntityZombieHorse::new, "ZombieHorse");
		func_191303_a(30, "armor_stand", EntityArmorStand.class, EntityArmorStand::new, "ArmorStand");
		func_191303_a(31, "donkey", EntityDonkey.class, EntityDonkey::new, "Donkey");
		func_191303_a(32, "mule", EntityMule.class, EntityMule::new, "Mule");
		func_191303_a(33, "evocation_fangs", EntityEvokerFangs.class, EntityEvokerFangs::new, "EvocationFangs");
		func_191303_a(34, "evocation_illager", EntityEvoker.class, EntityEvoker::new, "EvocationIllager");
		func_191303_a(35, "vex", EntityVex.class, EntityVex::new, "Vex");
		func_191303_a(36, "vindication_illager", EntityVindicator.class, EntityVindicator::new, "VindicationIllager");
		func_191303_a(37, "illusion_illager", EntityIllusionIllager.class, EntityIllusionIllager::new,
				"IllusionIllager");
		func_191303_a(40, "commandblock_minecart", EntityMinecartCommandBlock.class, EntityMinecartCommandBlock::new,
				EntityMinecart.Type.COMMAND_BLOCK.getName());
		func_191303_a(41, "boat", EntityBoat.class, EntityBoat::new, "Boat");
		func_191303_a(42, "minecart", EntityMinecartEmpty.class, EntityMinecartEmpty::new,
				EntityMinecart.Type.RIDEABLE.getName());
		func_191303_a(43, "chest_minecart", EntityMinecartChest.class, EntityMinecartChest::new,
				EntityMinecart.Type.CHEST.getName());
		func_191303_a(44, "furnace_minecart", EntityMinecartFurnace.class, EntityMinecartFurnace::new,
				EntityMinecart.Type.FURNACE.getName());
		func_191303_a(45, "tnt_minecart", EntityMinecartTNT.class, EntityMinecartTNT::new,
				EntityMinecart.Type.TNT.getName());
		func_191303_a(46, "hopper_minecart", EntityMinecartHopper.class, EntityMinecartHopper::new,
				EntityMinecart.Type.HOPPER.getName());
		func_191303_a(47, "spawner_minecart", EntityMinecartMobSpawner.class, EntityMinecartMobSpawner::new,
				EntityMinecart.Type.SPAWNER.getName());
		func_191303_a(50, "creeper", EntityCreeper.class, EntityCreeper::new, "Creeper");
		func_191303_a(51, "skeleton", EntitySkeleton.class, EntitySkeleton::new, "Skeleton");
		func_191303_a(52, "spider", EntitySpider.class, EntitySpider::new, "Spider");
		func_191303_a(53, "giant", EntityGiantZombie.class, EntityGiantZombie::new, "Giant");
		func_191303_a(54, "zombie", EntityZombie.class, EntityZombie::new, "Zombie");
		func_191303_a(55, "slime", EntitySlime.class, EntitySlime::new, "Slime");
		func_191303_a(56, "ghast", EntityGhast.class, EntityGhast::new, "Ghast");
		func_191303_a(57, "zombie_pigman", EntityPigZombie.class, EntityPigZombie::new, "PigZombie");
		func_191303_a(58, "enderman", EntityEnderman.class, EntityEnderman::new, "Enderman");
		func_191303_a(59, "cave_spider", EntityCaveSpider.class, EntityCaveSpider::new, "CaveSpider");
		func_191303_a(60, "silverfish", EntitySilverfish.class, EntitySilverfish::new, "Silverfish");
		func_191303_a(61, "blaze", EntityBlaze.class, EntityBlaze::new, "Blaze");
		func_191303_a(62, "magma_cube", EntityMagmaCube.class, EntityMagmaCube::new, "LavaSlime");
		func_191303_a(63, "ender_dragon", EntityDragon.class, EntityDragon::new, "EnderDragon");
		func_191303_a(64, "wither", EntityWither.class, EntityWither::new, "WitherBoss");
		func_191303_a(65, "bat", EntityBat.class, EntityBat::new, "Bat");
		func_191303_a(66, "witch", EntityWitch.class, EntityWitch::new, "Witch");
		func_191303_a(67, "endermite", EntityEndermite.class, EntityEndermite::new, "Endermite");
		func_191303_a(68, "guardian", EntityGuardian.class, EntityGuardian::new, "Guardian");
		func_191303_a(69, "shulker", EntityShulker.class, EntityShulker::new, "Shulker");
		func_191303_a(90, "pig", EntityPig.class, EntityPig::new, "Pig");
		func_191303_a(91, "sheep", EntitySheep.class, EntitySheep::new, "Sheep");
		func_191303_a(92, "cow", EntityCow.class, EntityCow::new, "Cow");
		func_191303_a(93, "chicken", EntityChicken.class, EntityChicken::new, "Chicken");
		func_191303_a(94, "squid", EntitySquid.class, EntitySquid::new, "Squid");
		func_191303_a(95, "wolf", EntityWolf.class, EntityWolf::new, "Wolf");
		func_191303_a(96, "mooshroom", EntityMooshroom.class, EntityMooshroom::new, "MushroomCow");
		func_191303_a(97, "snowman", EntitySnowman.class, EntitySnowman::new, "SnowMan");
		func_191303_a(98, "ocelot", EntityOcelot.class, EntityOcelot::new, "Ozelot");
		func_191303_a(99, "villager_golem", EntityIronGolem.class, EntityIronGolem::new, "VillagerGolem");
		func_191303_a(100, "horse", EntityHorse.class, EntityHorse::new, "Horse");
		func_191303_a(101, "rabbit", EntityRabbit.class, EntityRabbit::new, "Rabbit");
		func_191303_a(102, "polar_bear", EntityPolarBear.class, EntityPolarBear::new, "PolarBear");
		func_191303_a(103, "llama", EntityLlama.class, EntityLlama::new, "Llama");
		func_191303_a(104, "llama_spit", EntityLlamaSpit.class, EntityLlamaSpit::new, "LlamaSpit");
		func_191303_a(105, "parrot", EntityParrot.class, EntityParrot::new, "Parrot");
		func_191303_a(120, "villager", EntityVillager.class, EntityVillager::new, "Villager");
		func_191303_a(200, "ender_crystal", EntityEnderCrystal.class, EntityEnderCrystal::new, "EnderCrystal");
		// Aero Client: invisible seat for 26.3 cushions (singleplayer only)
		func_191303_a(210, "cushion_seat", net.minecraft.entity.item.EntityCushionSeat.class,
				net.minecraft.entity.item.EntityCushionSeat::new, "CushionSeat");
		// Aero Client (Minecraft 1.20): the bee (singleplayer only)
		func_191303_a(211, "bee", net.minecraft.entity.passive.EntityBee.class,
				net.minecraft.entity.passive.EntityBee::new, "Bee");
		// Aero Client (Minecraft 1.20) batch 5 (singleplayer only)
		func_191303_a(212, "glow_squid", net.minecraft.entity.passive.EntityGlowSquid.class,
				net.minecraft.entity.passive.EntityGlowSquid::new, "GlowSquid");
		func_191303_a(213, "glow_item_frame", net.minecraft.entity.item.EntityGlowItemFrame.class,
				net.minecraft.entity.item.EntityGlowItemFrame::new, "GlowItemFrame");
		func_191303_a(214, "camel", net.minecraft.entity.passive.EntityCamel.class,
				net.minecraft.entity.passive.EntityCamel::new, "Camel");
		func_191303_a(215, "sniffer", net.minecraft.entity.passive.EntitySniffer.class,
				net.minecraft.entity.passive.EntitySniffer::new, "Sniffer");
		func_191303_a(216, "bamboo_raft", net.minecraft.entity.item.EntityBambooRaft.class,
				net.minecraft.entity.item.EntityBambooRaft::new, "BambooRaft");
		func_191303_a(217, "piglin", net.minecraft.entity.monster.EntityPiglin.class,
				net.minecraft.entity.monster.EntityPiglin::new, "Piglin");
		func_191303_a(218, "piglin_brute", net.minecraft.entity.monster.EntityPiglinBrute.class,
				net.minecraft.entity.monster.EntityPiglinBrute::new, "PiglinBrute");
		func_191303_a(219, "hoglin", net.minecraft.entity.monster.EntityHoglin.class,
				net.minecraft.entity.monster.EntityHoglin::new, "Hoglin");
		func_191303_a(220, "strider", net.minecraft.entity.passive.EntityStrider.class,
				net.minecraft.entity.passive.EntityStrider::new, "Strider");
		func_191303_a(221, "zoglin", net.minecraft.entity.monster.EntityZoglin.class,
				net.minecraft.entity.monster.EntityZoglin::new, "Zoglin");
		// (batch 8)
		func_191303_a(222, "axolotl", net.minecraft.entity.passive.EntityAxolotl.class,
				net.minecraft.entity.passive.EntityAxolotl::new, "Axolotl");
		func_191303_a(223, "tropical_fish", net.minecraft.entity.passive.EntityTropicalFish.class,
				net.minecraft.entity.passive.EntityTropicalFish::new, "TropicalFish");
		// (batch 9)
		func_191303_a(224, "cod", net.minecraft.entity.passive.EntityCod.class,
				net.minecraft.entity.passive.EntityCod::new, "Cod");
		func_191303_a(225, "salmon", net.minecraft.entity.passive.EntitySalmon.class,
				net.minecraft.entity.passive.EntitySalmon::new, "Salmon");
		func_191303_a(226, "pufferfish", net.minecraft.entity.passive.EntityPufferfish.class,
				net.minecraft.entity.passive.EntityPufferfish::new, "Pufferfish");
		func_191303_a(227, "drowned", net.minecraft.entity.monster.EntityDrowned.class,
				net.minecraft.entity.monster.EntityDrowned::new, "Drowned");
		// batch 9: frogs and tadpoles
		func_191303_a(229, "frog", net.minecraft.entity.passive.EntityFrog.class,
				net.minecraft.entity.passive.EntityFrog::new, "Frog");
		func_191303_a(230, "tadpole", net.minecraft.entity.passive.EntityTadpole.class,
				net.minecraft.entity.passive.EntityTadpole::new, "Tadpole");
		func_191303_a(231, "chest_boat", net.minecraft.entity.item.EntityChestBoat.class,
				net.minecraft.entity.item.EntityChestBoat::new, "ChestBoat");
		// batch 10 (part 2): sea turtles and dolphins
		func_191303_a(232, "turtle", net.minecraft.entity.passive.EntityTurtle.class,
				net.minecraft.entity.passive.EntityTurtle::new, "Turtle");
		func_191303_a(233, "dolphin", net.minecraft.entity.passive.EntityDolphin.class,
				net.minecraft.entity.passive.EntityDolphin::new, "Dolphin");
		// batch 11 (part 2): goats
		func_191303_a(234, "goat", net.minecraft.entity.passive.EntityGoat.class,
				net.minecraft.entity.passive.EntityGoat::new, "Goat");
		// batch 11 (part 3): the warden
		func_191303_a(235, "warden", net.minecraft.entity.monster.EntityWarden.class,
				net.minecraft.entity.monster.EntityWarden::new, "Warden");
		// batch 11 (part 4): phantoms, foxes, pandas, pillagers and ravagers
		func_191303_a(236, "phantom", net.minecraft.entity.monster.EntityPhantom.class,
				net.minecraft.entity.monster.EntityPhantom::new, "Phantom");
		func_191303_a(237, "fox", net.minecraft.entity.passive.EntityFox.class,
				net.minecraft.entity.passive.EntityFox::new, "Fox");
		func_191303_a(238, "panda", net.minecraft.entity.passive.EntityPanda.class,
				net.minecraft.entity.passive.EntityPanda::new, "Panda");
		func_191303_a(239, "pillager", net.minecraft.entity.monster.EntityPillager.class,
				net.minecraft.entity.monster.EntityPillager::new, "Pillager");
		func_191303_a(240, "ravager", net.minecraft.entity.monster.EntityRavager.class,
				net.minecraft.entity.monster.EntityRavager::new, "Ravager");
		// batch 12: 1.20's cat (its own animal again) and the allay
		func_191303_a(241, "cat", net.minecraft.entity.passive.EntityCat.class,
				net.minecraft.entity.passive.EntityCat::new, "Cat");
		func_191303_a(242, "allay", net.minecraft.entity.passive.EntityAllay.class,
				net.minecraft.entity.passive.EntityAllay::new, "Allay");
		// Aero Client (Minecraft 1.20 batch 14): the wandering trader and its llamas
		func_191303_a(243, "wandering_trader", net.minecraft.entity.passive.EntityWanderingTrader.class,
				net.minecraft.entity.passive.EntityWanderingTrader::new, "WanderingTrader");
		func_191303_a(244, "trader_llama", net.minecraft.entity.passive.EntityTraderLlama.class,
				net.minecraft.entity.passive.EntityTraderLlama::new, "TraderLlama");
		func_191303_a(228, "trident", net.minecraft.entity.projectile.EntityTrident.class,
				net.minecraft.entity.projectile.EntityTrident::new, "ThrownTrident");
		// Aero Client (Minecraft 1.20 batch 16): display entities, the interaction entity and the marker
		func_191303_a(245, "block_display", net.minecraft.entity.display.EntityBlockDisplay.class,
				net.minecraft.entity.display.EntityBlockDisplay::new, "BlockDisplay");
		func_191303_a(246, "item_display", net.minecraft.entity.display.EntityItemDisplay.class,
				net.minecraft.entity.display.EntityItemDisplay::new, "ItemDisplay");
		func_191303_a(247, "text_display", net.minecraft.entity.display.EntityTextDisplay.class,
				net.minecraft.entity.display.EntityTextDisplay::new, "TextDisplay");
		func_191303_a(248, "interaction", net.minecraft.entity.display.EntityInteraction.class,
				net.minecraft.entity.display.EntityInteraction::new, "Interaction");
		func_191303_a(249, "marker", net.minecraft.entity.display.EntityMarker.class,
				net.minecraft.entity.display.EntityMarker::new, "Marker");
		func_191305_a("axolotl", 16499171, 10890612);
		func_191305_a("turtle", 15198183, 44975);
		func_191305_a("dolphin", 2243405, 16382457);
		func_191305_a("bat", 4996656, 986895);
		func_191305_a("bee", 15582019, 4400155);
		func_191305_a("blaze", 16167425, 16775294);
		func_191305_a("camel", 16565097, 13341495);
		func_191305_a("cave_spider", 803406, 11013646);
		func_191305_a("chicken", 10592673, 16711680);
		func_191305_a("cod", 12691306, 15058059);
		func_191305_a("cow", 4470310, 10592673);
		func_191305_a("creeper", 894731, 0);
		func_191305_a("donkey", 5457209, 8811878);
		func_191305_a("drowned", 9433559, 7969893);
		func_191305_a("elder_guardian", 13552826, 7632531);
		func_191305_a("enderman", 1447446, 0);
		func_191305_a("endermite", 1447446, 7237230);
		func_191305_a("evocation_illager", 9804699, 1973274);
		func_191305_a("frog", 13661252, 16762748);
		func_191305_a("ghast", 16382457, 12369084);
		func_191305_a("goat", 10851452, 5589310);
		func_191305_a("warden", 1001033, 3790560);
		func_191305_a("phantom", 4411786, 8978176);
		func_191305_a("fox", 14005919, 13396256);
		func_191305_a("panda", 15198183, 1776418);
		func_191305_a("pillager", 5451574, 9804699);
		func_191305_a("ravager", 7697520, 5984329);
		func_191305_a("cat", 15714446, 9794134);
		func_191305_a("allay", 56063, 44543);
		func_191305_a("wandering_trader", 4547222, 15377456);
		func_191305_a("trader_llama", 15377456, 4547222);
		func_191305_a("glow_squid", 611926, 8778172);
		func_191305_a("guardian", 5931634, 15826224);
		func_191305_a("horse", 12623485, 15656192);
		func_191305_a("husk", 7958625, 15125652);
		func_191305_a("llama", 12623485, 10051392);
		func_191305_a("magma_cube", 3407872, 16579584);
		func_191305_a("mooshroom", 10489616, 12040119);
		func_191305_a("mule", 1769984, 5321501);
		func_191305_a("ocelot", 15720061, 5653556);
		func_191305_a("parrot", 894731, 16711680);
		func_191305_a("pig", 15771042, 14377823);
		func_191305_a("polar_bear", 15921906, 9803152);
		func_191305_a("pufferfish", 16167425, 3654642);
		func_191305_a("rabbit", 10051392, 7555121);
		func_191305_a("salmon", 10489616, 951412);
		func_191305_a("sheep", 15198183, 16758197);
		func_191305_a("shulker", 9725844, 5060690);
		func_191305_a("silverfish", 7237230, 3158064);
		func_191305_a("skeleton", 12698049, 4802889);
		func_191305_a("skeleton_horse", 6842447, 15066584);
		func_191305_a("slime", 5349438, 8306542);
		func_191305_a("spider", 3419431, 11013646);
		func_191305_a("squid", 2243405, 7375001);
		func_191305_a("stray", 6387319, 14543594);
		func_191305_a("tadpole", 7164733, 1444352);
		func_191305_a("tropical_fish", 15690005, 16775663);
		func_191305_a("vex", 8032420, 15265265);
		func_191305_a("villager", 5651507, 12422002);
		func_191305_a("vindication_illager", 9804699, 2580065);
		func_191305_a("witch", 3407872, 5349438);
		func_191305_a("wither_skeleton", 1315860, 4672845);
		func_191305_a("wolf", 14144467, 13545366);
		func_191305_a("zombie", 44975, 7969893);
		func_191305_a("zombie_horse", 3232308, 9945732);
		func_191305_a("sniffer", 8855049, 2468720);
		func_191305_a("piglin", 10051392, 16380836);
		func_191305_a("piglin_brute", 5843472, 16380836);
		func_191305_a("hoglin", 13004373, 6251620);
		func_191305_a("strider", 10236982, 5065037);
		func_191305_a("zoglin", 13004373, 15132390);
		func_191305_a("zombie_pigman", 15373203, 5009705);
		func_191305_a("zombie_villager", 5651507, 7969893);
		// Aero Client (Minecraft 1.20): 1.19.3's golem eggs, and the wither's and the ender dragon's (commands only)
		func_191305_a("villager_golem", 14405058, 7643954);
		func_191305_a("snowman", 14283506, 8496292);
		func_191305_a("wither", 1315860, 5075616);
		func_191305_a("ender_dragon", 1842204, 14711290);
		aeroSortEggs();
		field_191309_d.add(field_191307_a);
	}

	private static void func_191303_a(int id, String resourceLocation, Class<? extends Entity> entityClass,
			EntityConstructor<? extends Entity> entityConstructor, String entityName) {
		if (id == 0) {
			throw new IllegalArgumentException("Cannot register to reserved id: " + id);
		} else if (entityClass == null) {
			throw new IllegalArgumentException("Cannot register null clazz for id: " + id);
		} else {
			ResourceLocation resourcelocation = new ResourceLocation(resourceLocation);
			field_191308_b.register(id, resourcelocation, entityClass);
			field_191309_d.add(resourcelocation);

			while (field_191311_g.size() <= id) {
				field_191311_g.add(null);
			}

			field_191311_g.set(id, entityName);

			classToConstructorMapping.put(entityClass, entityConstructor);
		}
	}

	/** Aero Client (Minecraft 1.20): the spawn eggs in 1.20's creative order (by their names). */
	private static void aeroSortEggs() {
		java.util.List<ResourceLocation> keys = new java.util.ArrayList<ResourceLocation>(ENTITY_EGGS.keySet());
		java.util.Collections.sort(keys, (a, b) -> eggSortName(a).compareTo(eggSortName(b)));
		Map<ResourceLocation, EntityList.EntityEggInfo> sorted = Maps.<ResourceLocation, EntityList.EntityEggInfo>newLinkedHashMap();

		for (ResourceLocation k : keys) {
			sorted.put(k, ENTITY_EGGS.get(k));
		}

		ENTITY_EGGS.clear();
		ENTITY_EGGS.putAll(sorted);
	}

	/** An egg's 1.20 name, where it differs from its 1.12 id. */
	private static String eggSortName(ResourceLocation id) {
		String p = id.getResourcePath();

		switch (p) {
		case "villager_golem":
			return "iron_golem";
		case "snowman":
			return "snow_golem";
		case "zombie_pigman":
			return "zombified_piglin";
		case "evocation_illager":
			return "evoker";
		case "vindication_illager":
			return "vindicator";
		case "illusion_illager":
			return "illusioner";
		default:
			return p;
		}
	}

	/** 1.12's id for a 1.20 mob name ("zombified_piglin" is "zombie_pigman"); other names as they are. */
	public static String aeroModernName(String name) {
		String n = name.startsWith("minecraft:") ? name.substring(10) : name;

		switch (n) {
		case "zombified_piglin":
			return "zombie_pigman";
		case "iron_golem":
			return "villager_golem";
		case "snow_golem":
			return "snowman";
		case "evoker":
			return "evocation_illager";
		case "vindicator":
			return "vindication_illager";
		case "illusioner":
			return "illusion_illager";
		case "tnt":
			return "tnt";
		// (1.13's renames)
		case "end_crystal":
			return "ender_crystal";
		case "evoker_fangs":
			return "evocation_fangs";
		case "experience_orb":
			return "xp_orb";
		case "experience_bottle":
			return "xp_bottle";
		case "eye_of_ender":
			return "eye_of_ender_signal";
		case "firework_rocket":
			return "fireworks_rocket";
		case "command_block_minecart":
			return "commandblock_minecart";
		default:
			return name;
		}
	}

	/** Spawn eggs 1.20 keeps out of the creative inventory (/give only). */
	public static boolean aeroCommandOnlyEgg(ResourceLocation id) {
		String p = id.getResourcePath();
		return p.equals("wither") || p.equals("ender_dragon");
	}

	protected static EntityList.EntityEggInfo func_191305_a(String p_191305_0_, int p_191305_1_, int p_191305_2_) {
		ResourceLocation resourcelocation = new ResourceLocation(p_191305_0_);
		return ENTITY_EGGS.put(resourcelocation,
				new EntityList.EntityEggInfo(resourcelocation, p_191305_1_, p_191305_2_));
	}

	public static class EntityEggInfo {
		public final ResourceLocation spawnedID;
		public final int primaryColor;
		public final int secondaryColor;
		public final StatBase killEntityStat;
		public final StatBase entityKilledByStat;

		public EntityEggInfo(ResourceLocation p_i47341_1_, int p_i47341_2_, int p_i47341_3_) {
			this.spawnedID = p_i47341_1_;
			this.primaryColor = p_i47341_2_;
			this.secondaryColor = p_i47341_3_;
			this.killEntityStat = StatList.getStatKillEntity(this);
			this.entityKilledByStat = StatList.getStatEntityKilledBy(this);
		}
	}
}
