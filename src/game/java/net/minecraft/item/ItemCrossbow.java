package net.minecraft.item;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFireworkRocket;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

/**
 * Aero Client: the Minecraft 1.20 crossbow (1.20's CrossbowItem).
 * <ul>
 * <li>hold use to load it (25 ticks, 5 less per level of Quick Charge), let go
 * when it is loaded; use it again to shoot</li>
 * <li>it shoots arrows (any kind, from your inventory) or a firework rocket held
 * in the other hand, which flies straight and explodes on what it hits</li>
 * <li>arrows are always critical; Multishot shoots three (only one used up),
 * Piercing makes them go through more mobs</li>
 * <li>465 uses; a rocket costs 3</li>
 * </ul>
 */
public class ItemCrossbow extends Item {
	private boolean startSoundPlayed, midSoundPlayed;

	public ItemCrossbow() {
		this.maxStackSize = 1;
		this.setMaxDamage(465);
		this.setCreativeTab(CreativeTabs.COMBAT);
		this.setUnlocalizedName("crossbow");
		this.addPropertyOverride(new ResourceLocation("pull"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
				if (entityIn == null || isCharged(stack) || entityIn.getActiveItemStack() != stack) {
					return 0.0F;
				}

				return (float) (stack.getMaxItemUseDuration() - entityIn.getItemInUseCount())
						/ (float) chargeDuration(stack);
			}
		});
		this.addPropertyOverride(new ResourceLocation("pulling"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
				return entityIn != null && entityIn.isHandActive() && entityIn.getActiveItemStack() == stack
						&& !isCharged(stack) ? 1.0F : 0.0F;
			}
		});
		this.addPropertyOverride(new ResourceLocation("charged"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
				return isCharged(stack) ? 1.0F : 0.0F;
			}
		});
		this.addPropertyOverride(new ResourceLocation("firework"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
				return isCharged(stack) && hasCharged(stack, Items.FIREWORKS) ? 1.0F : 0.0F;
			}
		});
	}

	// ---------------------------------------------------------------- state

	public static boolean isCharged(ItemStack stack) {
		NBTTagCompound tag = stack.getTagCompound();
		return tag != null && tag.getBoolean("Charged");
	}

	public static void setCharged(ItemStack stack, boolean charged) {
		if (!stack.hasTagCompound()) {
			stack.setTagCompound(new NBTTagCompound());
		}

		stack.getTagCompound().setBoolean("Charged", charged);
	}

	public static List<ItemStack> chargedProjectiles(ItemStack stack) {
		List<ItemStack> list = new java.util.ArrayList<ItemStack>();
		NBTTagCompound tag = stack.getTagCompound();

		if (tag != null && tag.hasKey("ChargedProjectiles", 9)) {
			NBTTagList l = tag.getTagList("ChargedProjectiles", 10);

			for (int i = 0; i < l.tagCount(); ++i) {
				list.add(new ItemStack(l.getCompoundTagAt(i)));
			}
		}

		return list;
	}

	private static void addCharged(ItemStack crossbow, ItemStack projectile) {
		if (!crossbow.hasTagCompound()) {
			crossbow.setTagCompound(new NBTTagCompound());
		}

		NBTTagCompound tag = crossbow.getTagCompound();
		NBTTagList l = tag.hasKey("ChargedProjectiles", 9) ? tag.getTagList("ChargedProjectiles", 10) : new NBTTagList();
		l.appendTag(projectile.writeToNBT(new NBTTagCompound()));
		tag.setTag("ChargedProjectiles", l);
	}

	private static void clearCharged(ItemStack crossbow) {
		NBTTagCompound tag = crossbow.getTagCompound();

		if (tag != null) {
			tag.removeTag("ChargedProjectiles");
		}
	}

	public static boolean hasCharged(ItemStack stack, Item item) {
		for (ItemStack s : chargedProjectiles(stack)) {
			if (s.getItem() == item) {
				return true;
			}
		}

		return false;
	}

	public static int level(Enchantment e, ItemStack stack) {
		return EnchantmentHelper.getEnchantmentLevel(e, stack);
	}

	public static Enchantment ench(String name) {
		return Enchantment.getEnchantmentByLocation(name);
	}

	/** 25 ticks, 5 less per level of Quick Charge. */
	public static int chargeDuration(ItemStack stack) {
		int q = level(ench("quick_charge"), stack);
		return q == 0 ? 25 : 25 - 5 * q;
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return chargeDuration(stack) + 3;
	}

	public EnumAction getItemUseAction(ItemStack stack) {
		return EnumAction.NONE;
	}

	public int getItemEnchantability() {
		return 1;
	}

	public boolean getIsRepairable(ItemStack toRepair, ItemStack repair) {
		return false;
	}

	// ---------------------------------------------------------------- ammo

	private static boolean isArrow(ItemStack s) {
		return s.getItem() instanceof ItemArrow;
	}

	/**
	 * 1.20's Player.getProjectile for a crossbow: an arrow or rocket held in a hand
	 * first, then arrows anywhere in the inventory; a creative player always has
	 * an arrow.
	 */
	public static ItemStack findAmmo(EntityLivingBase shooter) {
		for (EnumHand hand : new EnumHand[] { EnumHand.OFF_HAND, EnumHand.MAIN_HAND }) {
			ItemStack s = shooter.getHeldItem(hand);

			if (isArrow(s) || s.getItem() == Items.FIREWORKS) {
				return s;
			}
		}

		if (shooter instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer) shooter;

			for (int i = 0; i < p.inventory.getSizeInventory(); ++i) {
				ItemStack s = p.inventory.getStackInSlot(i);

				if (isArrow(s)) {
					return s;
				}
			}

			return p.capabilities.isCreativeMode ? new ItemStack(Items.ARROW) : ItemStack.field_190927_a;
		}

		return new ItemStack(Items.ARROW);
	}

	/** 1.20's tryLoadProjectiles: one projectile, or three with Multishot (only one used up). */
	public static boolean load(EntityLivingBase shooter, ItemStack crossbow) {
		int n = level(ench("multishot"), crossbow) == 0 ? 1 : 3;
		boolean creative = shooter instanceof EntityPlayer && ((EntityPlayer) shooter).capabilities.isCreativeMode;
		boolean infinite = !(shooter instanceof EntityPlayer);
		ItemStack ammo = findAmmo(shooter);
		ItemStack copy = ammo.copy();

		for (int k = 0; k < n; ++k) {
			if (k > 0) {
				ammo = copy.copy();
			}

			if (ammo.func_190926_b() && creative) {
				ammo = new ItemStack(Items.ARROW);
				copy = ammo.copy();
			}

			if (ammo.func_190926_b()) {
				return false;
			}

			ItemStack one;

			if (!creative && !infinite && k == 0) {
				one = ammo.splitStack(1);
			} else {
				one = ammo.copy();
				one.func_190920_e(1);
			}

			addCharged(crossbow, one);
		}

		return true;
	}

	// ---------------------------------------------------------------- using

	public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
		ItemStack stack = playerIn.getHeldItem(handIn);

		if (isCharged(stack)) {
			shootAll(worldIn, playerIn, handIn, stack, hasCharged(stack, Items.FIREWORKS) ? 1.6F : 3.15F, 1.0F);
			setCharged(stack, false);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
		} else if (!findAmmo(playerIn).func_190926_b()) {
			this.startSoundPlayed = false;
			this.midSoundPlayed = false;
			playerIn.setActiveHand(handIn);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
		}

		return new ActionResult<ItemStack>(EnumActionResult.FAIL, stack);
	}

	/** Called every tick while it is being loaded (from EntityLivingBase.updateActiveHand). */
	public void onUseTick(World world, EntityLivingBase entity, ItemStack stack, int remaining) {
		if (world.isRemote) {
			return;
		}

		int q = level(ench("quick_charge"), stack);
		SoundEvent start = q == 1 ? AeroSounds.CROSSBOW_QUICK_CHARGE_1
				: q == 2 ? AeroSounds.CROSSBOW_QUICK_CHARGE_2
						: q >= 3 ? AeroSounds.CROSSBOW_QUICK_CHARGE_3 : AeroSounds.CROSSBOW_LOADING_START;
		SoundEvent mid = q == 0 ? AeroSounds.CROSSBOW_LOADING_MIDDLE : null;
		float f = (float) (stack.getMaxItemUseDuration() - remaining) / (float) chargeDuration(stack);

		if (f < 0.2F) {
			this.startSoundPlayed = false;
			this.midSoundPlayed = false;
		}

		if (f >= 0.2F && !this.startSoundPlayed) {
			this.startSoundPlayed = true;
			world.playSound((EntityPlayer) null, entity.posX, entity.posY, entity.posZ, start, SoundCategory.PLAYERS,
					0.5F, 1.0F);
		}

		if (f >= 0.5F && mid != null && !this.midSoundPlayed) {
			this.midSoundPlayed = true;
			world.playSound((EntityPlayer) null, entity.posX, entity.posY, entity.posZ, mid, SoundCategory.PLAYERS,
					0.5F, 1.0F);
		}
	}

	public void onPlayerStoppedUsing(ItemStack stack, World worldIn, EntityLivingBase entityLiving, int timeLeft) {
		float f = Math.min(1.0F, (float) (this.getMaxItemUseDuration(stack) - timeLeft) / (float) chargeDuration(stack));

		if (f >= 1.0F && !isCharged(stack) && load(entityLiving, stack)) {
			setCharged(stack, true);
			worldIn.playSound((EntityPlayer) null, entityLiving.posX, entityLiving.posY, entityLiving.posZ,
					AeroSounds.CROSSBOW_LOADING_END, entityLiving instanceof EntityPlayer ? SoundCategory.PLAYERS
							: SoundCategory.HOSTILE,
					1.0F, 1.0F / (itemRand.nextFloat() * 0.5F + 1.0F) + 0.2F);
		}
	}

	// ---------------------------------------------------------------- shooting

	/** 1.20's performShooting: the middle shot, then -10 and +10 degrees for Multishot. */
	public static void shootAll(World world, EntityLivingBase shooter, EnumHand hand, ItemStack crossbow,
			float velocity, float inaccuracy) {
		shootAll(world, shooter, hand, crossbow, velocity, inaccuracy, null);
	}

	/**
	 * For a mob (1.20's CrossbowAttackMob.shootCrossbowProjectile): aimed at the
	 * target, a third of the way up it and a little higher with distance.
	 */
	public static void shootAll(World world, EntityLivingBase shooter, EnumHand hand, ItemStack crossbow,
			float velocity, float inaccuracy, @Nullable Entity target) {
		List<ItemStack> list = chargedProjectiles(crossbow);
		EaglercraftRandom rand = shooter.getRNG();
		boolean flip = rand.nextBoolean();
		float[] pitches = { 1.0F, shotPitch(flip, rand), shotPitch(!flip, rand) };
		boolean creative = shooter instanceof EntityPlayer && ((EntityPlayer) shooter).capabilities.isCreativeMode;

		for (int i = 0; i < list.size() && i < 3; ++i) {
			ItemStack ammo = list.get(i);

			if (!ammo.func_190926_b()) {
				shoot(world, shooter, crossbow, ammo, pitches[i], creative, velocity, inaccuracy,
						i == 0 ? 0.0F : i == 1 ? -10.0F : 10.0F, target);
			}
		}

		clearCharged(crossbow);

		if (shooter instanceof EntityPlayer) {
			((EntityPlayer) shooter).addStat(StatList.getObjectUseStats(crossbow.getItem()));
			net.minecraft.advancements.critereon.AeroEventTrigger.fire((EntityPlayer) shooter, "adventure/ol_betsy"); // (1.20's shot_crossbow)
		}
	}

	private static float shotPitch(boolean high, EaglercraftRandom rand) {
		float f = high ? 0.63F : 0.43F;
		return 1.0F / (rand.nextFloat() * 0.5F + 1.8F) + f;
	}

	private static void shoot(World world, EntityLivingBase shooter, ItemStack crossbow, ItemStack ammo,
			float soundPitch, boolean creative, float velocity, float inaccuracy, float angle, @Nullable Entity target) {
		boolean firework = ammo.getItem() == Items.FIREWORKS;

		if (!world.isRemote) {
			Vec3d dir = shooter.getLook(1.0F);

			if (target != null) {
				double dx = target.posX - shooter.posX, dz = target.posZ - shooter.posZ;
				double dist = (double) MathHelper.sqrt(dx * dx + dz * dz);
				double fromY = shooter.posY + (double) shooter.getEyeHeight() - (firework ? 0.15D : 0.1D);
				double dy = target.getEntityBoundingBox().minY + (double) (target.height / 3.0F) - fromY
						+ dist * 0.2D;
				dir = new Vec3d(dx, dy, dz);
			}

			dir = turn(dir, angle);
			Entity projectile;

			if (firework) {
				EntityFireworkRocket rocket = new EntityFireworkRocket(world, ammo, shooter, shooter.posX,
						shooter.posY + (double) shooter.getEyeHeight() - 0.15D, shooter.posZ);
				aim(rocket, dir, velocity, inaccuracy, shooter.getRNG());
				projectile = rocket;
			} else {
				ItemArrow item = (ItemArrow) (ammo.getItem() instanceof ItemArrow ? ammo.getItem() : Items.ARROW);
				EntityArrow arrow = item.createArrow(world, ammo, shooter);

				if (shooter instanceof EntityPlayer) {
					arrow.setIsCritical(true);
				}

				arrow.shotFromCrossbow = true;
				arrow.pierceLevel = level(ench("piercing"), crossbow);

				if (creative || angle != 0.0F) {
					arrow.pickupStatus = EntityArrow.PickupStatus.CREATIVE_ONLY;
				} else if (shooter instanceof EntityPlayer) {
					arrow.pickupStatus = EntityArrow.PickupStatus.ALLOWED;
				}

				arrow.setThrowableHeading(dir.xCoord, dir.yCoord, dir.zCoord, velocity, inaccuracy);
				projectile = arrow;
			}

			crossbow.damageItem(firework ? 3 : 1, shooter);
			world.spawnEntityInWorld(projectile);
		}

		world.playSound((EntityPlayer) null, shooter.posX, shooter.posY, shooter.posZ, AeroSounds.CROSSBOW_SHOOT,
				shooter instanceof EntityPlayer ? SoundCategory.PLAYERS : SoundCategory.HOSTILE, 1.0F, soundPitch);
	}

	/** The look direction turned by {@code degrees} around the up axis. */
	private static Vec3d turn(Vec3d look, float degrees) {
		if (degrees == 0.0F) {
			return look;
		}

		double r = Math.toRadians(degrees);
		double c = Math.cos(r), s = Math.sin(r);
		return new Vec3d(look.xCoord * c - look.zCoord * s, look.yCoord, look.xCoord * s + look.zCoord * c);
	}

	private static void aim(EntityFireworkRocket rocket, Vec3d dir, float velocity, float inaccuracy,
			EaglercraftRandom rand) {
		double len = dir.lengthVector();
		double x = dir.xCoord / len + rand.nextGaussian() * 0.0075D * (double) inaccuracy;
		double y = dir.yCoord / len + rand.nextGaussian() * 0.0075D * (double) inaccuracy;
		double z = dir.zCoord / len + rand.nextGaussian() * 0.0075D * (double) inaccuracy;
		rocket.setVelocity(x * (double) velocity, y * (double) velocity, z * (double) velocity);
	}

	// ---------------------------------------------------------------- tooltip

	public void addInformation(ItemStack stack, @Nullable World playerIn, List<String> tooltip, ITooltipFlag advanced) {
		List<ItemStack> list = chargedProjectiles(stack);

		if (isCharged(stack) && !list.isEmpty()) {
			ItemStack first = list.get(0);
			tooltip.add(I18n.translateToLocal("item.crossbow.projectile") + " " + first.getDisplayName());

			if (advanced.func_194127_a() && first.getItem() == Items.FIREWORKS) {
				List<String> sub = new java.util.ArrayList<String>();
				Items.FIREWORKS.addInformation(first, playerIn, sub, advanced);

				for (String line : sub) {
					tooltip.add(TextFormatting.GRAY + "  " + line);
				}
			}
		}
	}

	/** Vanilla's item frame, pick block and dispensers leave crossbows alone. */
	public boolean isFull3D() {
		return true;
	}
}
