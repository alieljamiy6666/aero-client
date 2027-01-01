package net.minecraft.command;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.math.BlockPos;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.19.4's /damage &lt;target&gt; &lt;amount&gt; [&lt;type&gt; [at &lt;pos&gt;] | [by &lt;entity&gt;
 * [from &lt;cause&gt;]]], with 1.20's damage types.
 */
public class CommandAeroDamage extends CommandAeroBase {
	private static final String[] TYPES = { "arrow", "bad_respawn_point", "cactus", "cramming", "dragon_breath", "drown", "dry_out", "explosion",
			"fall", "falling_anvil", "falling_block", "falling_stalactite", "fireball", "fireworks", "fly_into_wall", "freeze", "generic",
			"generic_kill", "hot_floor", "in_fire", "in_wall", "indirect_magic", "lava", "lightning_bolt", "magic", "mob_attack",
			"mob_attack_no_aggro", "mob_projectile", "on_fire", "out_of_world", "outside_border", "player_attack", "player_explosion",
			"sonic_boom", "stalagmite", "starve", "sting", "sweet_berry_bush", "thorns", "thrown", "trident", "unattributed_fireball",
			"wither", "wither_skull" };

	public String getCommandName() {
		return "damage";
	}

	/** A 1.20 damage type as a damage source here (direct: what hit, cause: who's to blame). */
	static DamageSource source(String type, @Nullable Entity direct, @Nullable Entity cause) throws CommandException {
		String t = type.startsWith("minecraft:") ? type.substring(10) : type;
		Entity who = cause != null ? cause : direct;

		switch (t) {
		case "generic":
			return DamageSource.generic;
		case "generic_kill":
			return DamageSource.aeroMake("genericKill", true, true, false, false);
		case "in_fire":
			return DamageSource.inFire;
		case "lightning_bolt":
			return DamageSource.lightningBolt;
		case "on_fire":
		case "unattributed_fireball":
			return DamageSource.onFire;
		case "lava":
			return DamageSource.lava;
		case "hot_floor":
			return DamageSource.hotFloor;
		case "in_wall":
			return DamageSource.inWall;
		case "cramming":
			return DamageSource.field_191291_g;
		case "drown":
			return DamageSource.drown;
		case "starve":
			return DamageSource.starve;
		case "cactus":
			return DamageSource.cactus;
		case "fall":
			return DamageSource.fall;
		case "fly_into_wall":
			return DamageSource.flyIntoWall;
		case "out_of_world":
			return DamageSource.outOfWorld;
		case "outside_border":
			return DamageSource.aeroMake("outsideBorder", true, false, false, false);
		case "magic":
			return DamageSource.magic;
		case "wither":
			return DamageSource.wither;
		case "dragon_breath":
			return DamageSource.dragonBreath;
		case "falling_anvil":
			return DamageSource.anvil;
		case "falling_block":
			return DamageSource.fallingBlock;
		case "fireworks":
			return DamageSource.field_191552_t;
		case "sweet_berry_bush":
			return net.minecraft.block.BlockSweetBerryBush.DAMAGE;
		case "freeze":
			return EntityLivingBase.AERO_FREEZE;
		case "stalagmite":
			return net.minecraft.block.BlockPointedDripstone.STALAGMITE;
		case "falling_stalactite":
			return net.minecraft.block.BlockPointedDripstone.FALLING_STALACTITE;
		case "dry_out":
			return net.minecraft.entity.passive.EntityAxolotl.DRY_OUT;
		case "bad_respawn_point":
			return DamageSource.aeroMake("badRespawnPoint", false, false, false, false).setDifficultyScaled().setExplosion();
		case "explosion":
		case "player_explosion":
			return who instanceof EntityLivingBase ? DamageSource.causeExplosionDamage((EntityLivingBase) who) : DamageSource.aeroMake("explosion", false, false, false, false).setDifficultyScaled().setExplosion();
		case "sonic_boom":
			return who != null ? DamageSource.aeroSonicBoom(who) : DamageSource.aeroMake("sonic_boom", true, false, true, false);
		case "mob_attack":
		case "mob_attack_no_aggro":
		case "sting":
			return who instanceof EntityLivingBase ? new EntityDamageSource(t.equals("sting") ? "sting" : "mob", who) : DamageSource.generic;
		case "player_attack":
			return who instanceof EntityPlayer ? DamageSource.causePlayerDamage((EntityPlayer) who) : new EntityDamageSource("player", who);
		case "arrow":
		case "trident":
		case "mob_projectile":
		case "thrown":
		case "fireball":
		case "wither_skull": {
			String id = t.equals("mob_projectile") ? "mob" : t.equals("wither_skull") ? "witherSkull" : t;
			DamageSource s = new EntityDamageSourceIndirect(id, direct != null ? direct : who, who).setProjectile();
			return t.equals("fireball") ? DamageSource.aeroMake(s, false, false, false, true) : s;
		}
		case "indirect_magic":
			return DamageSource.aeroMake(new EntityDamageSourceIndirect("indirectMagic", direct != null ? direct : who, who), true, false, false, false).setMagicDamage();
		case "thorns":
			return who != null ? DamageSource.causeThornsDamage(who) : DamageSource.generic;
		default:
			throw new CommandException("argument.resource.not_found", new Object[] { type, "damage_type" });
		}
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 2) {
			throw this.usage();
		}

		Entity target = getEntity(server, sender, args[0]);
		float amount = (float) parseDouble(args[1], 0.0D);
		Entity direct = null, cause = null;

		if (args.length > 3 && args[3].equals("by")) {
			direct = getEntity(server, sender, arg(args, 4));
			cause = args.length > 6 && args[5].equals("from") ? getEntity(server, sender, args[6]) : direct;
		}

		DamageSource src = source(args.length > 2 ? args[2] : "generic", direct, cause);

		if (!target.attackEntityFrom(src, amount)) {
			throw new CommandException("commands.damage.invulnerable", new Object[0]);
		}

		notifyCommandListener(sender, this, "commands.damage.success", new Object[] { Float.valueOf(amount), target.getDisplayName() });
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1 || args.length == 5 || args.length == 7) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else if (args.length == 3) {
			return getListOfStringsMatchingLastWord(args, TYPES);
		} else if (args.length == 4) {
			return getListOfStringsMatchingLastWord(args, new String[] { "at", "by" });
		}

		return Collections.<String>emptyList();
	}
}
