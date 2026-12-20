package net.minecraft.item;

import com.google.common.collect.Multimap;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.EnchantmentAero120;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityTrident;
import net.minecraft.init.AeroSounds;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the trident. A melee weapon (9 damage, 1.1
 * attacks a second, 250 uses) that is also thrown: hold use for half a second
 * and let go. With Riptide, in water or rain, it launches the player instead.
 */
public class ItemTrident extends Item {
	public static final int THROW_THRESHOLD_TIME = 10;
	public static final float BASE_DAMAGE = 8.0F;
	public static final float SHOOT_POWER = 2.5F;

	public ItemTrident() {
		this.maxStackSize = 1;
		this.setMaxDamage(250);
		this.setCreativeTab(CreativeTabs.COMBAT);
		this.setFull3D();
		// (1.20's "throwing" model predicate: the trident turned round in hand while charging)
		this.addPropertyOverride(new ResourceLocation("throwing"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
				return entityIn != null && entityIn.isHandActive() && entityIn.getActiveItemStack() == stack ? 1.0F
						: 0.0F;
			}
		});
	}

	public boolean canHarvestBlock(IBlockState blockIn) {
		return false;
	}

	public EnumAction getItemUseAction(ItemStack stack) {
		return EnumAction.SPEAR;
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return 72000;
	}

	public void onPlayerStoppedUsing(ItemStack stack, World worldIn, EntityLivingBase entityLiving, int timeLeft) {
		if (!(entityLiving instanceof EntityPlayer)) {
			return;
		}

		EntityPlayer player = (EntityPlayer) entityLiving;
		int used = this.getMaxItemUseDuration(stack) - timeLeft;

		if (used < THROW_THRESHOLD_TIME) {
			return;
		}

		int riptide = EnchantmentAero120.level("riptide", stack);

		if (riptide > 0 && !player.isWet()) {
			return;
		}

		if (!worldIn.isRemote) {
			stack.damageItem(1, player);

			if (riptide == 0) {
				EntityTrident trident = new EntityTrident(worldIn, player, stack);
				trident.setAim(player, player.rotationPitch, player.rotationYaw, 0.0F, SHOOT_POWER, 1.0F);

				if (player.capabilities.isCreativeMode) {
					trident.pickupStatus = EntityArrow.PickupStatus.CREATIVE_ONLY;
				}

				worldIn.spawnEntityInWorld(trident);
				worldIn.playSound((EntityPlayer) null, trident.posX, trident.posY, trident.posZ, AeroSounds.TRIDENT_THROW,
						SoundCategory.PLAYERS, 1.0F, 1.0F);

				if (!player.capabilities.isCreativeMode) {
					player.inventory.deleteStack(stack);
				}
			}
		}

		player.addStat(StatList.getObjectUseStats(this));

		if (riptide > 0) {
			float yaw = player.rotationYaw, pitch = player.rotationPitch;
			float x = -MathHelper.sin(yaw * 0.017453292F) * MathHelper.cos(pitch * 0.017453292F);
			float y = -MathHelper.sin(pitch * 0.017453292F);
			float z = MathHelper.cos(yaw * 0.017453292F) * MathHelper.cos(pitch * 0.017453292F);
			float len = MathHelper.sqrt(x * x + y * y + z * z);
			float power = 3.0F * ((1.0F + (float) riptide) / 4.0F);
			player.addVelocity((double) (x * power / len), (double) (y * power / len), (double) (z * power / len));
			player.aeroStartSpinAttack(20);

			if (player.onGround) {
				player.moveEntity(MoverType.SELF, 0.0D, 1.1999999F, 0.0D);
			}

			SoundEvent sound = riptide >= 3 ? AeroSounds.TRIDENT_RIPTIDE_3
					: riptide == 2 ? AeroSounds.TRIDENT_RIPTIDE_2 : AeroSounds.TRIDENT_RIPTIDE_1;
			worldIn.playSound((EntityPlayer) null, player.posX, player.posY, player.posZ, sound, SoundCategory.PLAYERS,
					1.0F, 1.0F);
		}
	}

	public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
		ItemStack stack = playerIn.getHeldItem(handIn);

		if (stack.getItemDamage() >= stack.getMaxDamage() - 1) {
			return new ActionResult<ItemStack>(EnumActionResult.FAIL, stack);
		} else if (EnchantmentAero120.level("riptide", stack) > 0 && !playerIn.isWet()) {
			return new ActionResult<ItemStack>(EnumActionResult.FAIL, stack);
		}

		playerIn.setActiveHand(handIn);
		return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
	}

	public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
		stack.damageItem(1, attacker);
		return true;
	}

	public boolean onBlockDestroyed(ItemStack stack, World worldIn, IBlockState state, BlockPos pos,
			EntityLivingBase entityLiving) {
		if ((double) state.getBlockHardness(worldIn, pos) != 0.0D) {
			stack.damageItem(2, entityLiving);
		}

		return true;
	}

	public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot equipmentSlot) {
		Multimap<String, AttributeModifier> multimap = super.getItemAttributeModifiers(equipmentSlot);

		if (equipmentSlot == EntityEquipmentSlot.MAINHAND) {
			multimap.put(SharedMonsterAttributes.ATTACK_DAMAGE.getAttributeUnlocalizedName(),
					new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Tool modifier", 8.0D, 0));
			multimap.put(SharedMonsterAttributes.ATTACK_SPEED.getAttributeUnlocalizedName(),
					new AttributeModifier(ATTACK_SPEED_MODIFIER, "Tool modifier", -2.9000000953674316D, 0));
		}

		return multimap;
	}

	public int getItemEnchantability() {
		return 1;
	}
}
