package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.common.base.Predicate;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13+'s target selector options: x, y, z, distance, dx, dy, dz,
 * x_rotation, y_rotation, scores={}, tag (repeatable), team, name (quoted), type (#tags), nbt, advancements={},
 * level, gamemode, limit and sort. A selector with only 1.12's options keeps 1.12's meaning.
 */
public class AeroSelector {
	private static final Set<String> OLD = new HashSet<String>();
	private static final Set<String> NEW = new HashSet<String>();

	static {
		Collections.addAll(OLD, "r", "rm", "l", "lm", "x", "y", "z", "dx", "dy", "dz", "rx", "rxm", "ry", "rym", "c", "m", "team", "name", "type", "tag");
		Collections.addAll(NEW, "x", "y", "z", "distance", "dx", "dy", "dz", "x_rotation", "y_rotation", "scores", "tag", "team", "name", "type", "nbt",
				"advancements", "level", "gamemode", "limit", "sort", "predicate");
	}

	/** A selector's options, split on the commas outside brackets, braces and quotes: {key, value}. */
	public static List<String[]> split(String args) throws CommandException {
		List<String[]> out = new ArrayList<String[]>();

		if (args == null) {
			return out;
		}

		int depth = 0;
		char quote = 0;
		int start = 0;

		for (int i = 0; i <= args.length(); ++i) {
			char c = i < args.length() ? args.charAt(i) : ',';

			if (quote != 0) {
				if (c == '\\') {
					++i;
				} else if (c == quote) {
					quote = 0;
				}
			} else if (c == '"' || c == '\'') {
				quote = c;
			} else if (c == '{' || c == '[') {
				++depth;
			} else if (c == '}' || c == ']') {
				--depth;
			} else if (c == ',' && depth == 0) {
				String part = args.substring(start, Math.min(i, args.length())).trim();
				start = i + 1;

				if (part.isEmpty()) {
					continue;
				}

				int eq = part.indexOf('=');

				if (eq < 0) {
					throw new CommandException("commands.generic.selector_argument", new Object[] { part });
				}

				out.add(new String[] { part.substring(0, eq).trim(), part.substring(eq + 1).trim() });
			}
		}

		return out;
	}

	/** Whether the options are 1.12's (and mean what they meant in 1.12). */
	public static boolean is112(List<String[]> opts) {
		Set<String> seen = new HashSet<String>();

		for (String[] o : opts) {
			String k = o[0], v = o[1];

			if (!(OLD.contains(k) || k.startsWith("score_") && k.length() > 6) || !seen.add(k)) {
				return false;
			}

			if (v.contains("..") || v.contains("{") || v.contains("\"") || v.contains("'") || v.contains("#")) {
				return false;
			}

			if ((k.equals("x") || k.equals("y") || k.equals("z") || k.startsWith("d")) && v.contains(".")) {
				return false;
			}
		}

		return true;
	}

	private static String unquote(String v) {
		if (v.length() >= 2 && (v.charAt(0) == '"' || v.charAt(0) == '\'') && v.charAt(v.length() - 1) == v.charAt(0)) {
			StringBuilder b = new StringBuilder();

			for (int i = 1; i < v.length() - 1; ++i) {
				char c = v.charAt(i);

				if (c == '\\' && i + 1 < v.length() - 1) {
					c = v.charAt(++i);
				}

				b.append(c);
			}

			return b.toString();
		}

		return v;
	}

	/** How many entities the selector can match: 1 or more than 1. */
	public static boolean multiple(char type, List<String[]> opts) {
		for (String[] o : opts) {
			if (o[0].equals("limit")) {
				try {
					return Integer.parseInt(o[1]) != 1;
				} catch (NumberFormatException e) {
					return true;
				}
			}
		}

		return type == 'a' || type == 'e';
	}

	@SuppressWarnings("unchecked")
	public static <T extends Entity> List<T> match(ICommandSender sender, char type, List<String[]> opts, Class<? extends T> cls) throws CommandException {
		Vec3d origin = sender.getPositionVector();
		double ox = origin.xCoord, oy = origin.yCoord, oz = origin.zCoord;
		double[] distance = null;
		double[] box = null;
		boolean worldLimited = false;
		int limit = type == 'a' || type == 'e' ? Integer.MAX_VALUE : 1;
		String sort = type == 'p' ? "nearest" : type == 'r' ? "random" : "arbitrary";
		List<Predicate<Entity>> tests = new ArrayList<Predicate<Entity>>();
		boolean playersOnly = type == 'p' || type == 'a' || type == 'r';
		final MinecraftServer server = sender.getServer();

		for (String[] o : opts) {
			final String k = o[0];
			String v = o[1];
			final boolean not = v.startsWith("!");
			final String bare = unquote(not ? v.substring(1).trim() : v);

			switch (k) {
			case "x":
				ox = parse(v);
				worldLimited = true;
				break;
			case "y":
				oy = parse(v);
				worldLimited = true;
				break;
			case "z":
				oz = parse(v);
				worldLimited = true;
				break;
			case "dx":
			case "dy":
			case "dz":
				if (box == null) {
					box = new double[3];
				}

				box[k.charAt(1) - 'x'] = parse(v);
				worldLimited = true;
				break;
			case "distance":
				distance = AeroCommandSyntax.range(v);
				worldLimited = true;
				break;
			case "limit":
				limit = (int) parse(v);

				if (limit < 1) {
					throw new CommandException("argument.entity.options.limit.toosmall", new Object[0]);
				}

				break;
			case "sort":
				if (!v.equals("nearest") && !v.equals("furthest") && !v.equals("random") && !v.equals("arbitrary")) {
					throw new CommandException("argument.entity.options.sort.irreversible", new Object[] { v });
				}

				sort = v;
				break;
			case "level": {
				final double[] r = AeroCommandSyntax.range(v);
				tests.add(e -> e instanceof EntityPlayerMP && AeroCommandSyntax.inRange(r, ((EntityPlayerMP) e).experienceLevel));
				break;
			}
			case "gamemode": {
				final GameType g = gameType(bare);
				tests.add(e -> e instanceof EntityPlayerMP && (((EntityPlayerMP) e).interactionManager.getGameType() == g) != not);
				break;
			}
			case "x_rotation":
			case "y_rotation": {
				final double[] r = AeroCommandSyntax.range(v);
				final boolean pitch = k.equals("x_rotation");
				tests.add(e -> rotationIn(r, MathHelper.wrapDegrees(pitch ? e.rotationPitch : e.rotationYaw)));
				break;
			}
			case "tag":
				tests.add(e -> (bare.isEmpty() ? e.getTags().isEmpty() : e.getTags().contains(bare)) != not);
				break;
			case "team":
				tests.add(e -> {
					Team t = e.getTeam();
					return (bare.isEmpty() ? t == null : t != null && t.getRegisteredName().equals(bare)) != not;
				});
				break;
			case "name":
				tests.add(e -> e.getName().equals(bare) != not);
				break;
			case "type": {
				final Set<String> names = new HashSet<String>();

				if (bare.startsWith("#")) {
					List<String> tag = AeroCommandSyntax.entityTag(bare.substring(1));

					for (String n : tag == null ? java.util.Collections.<String>emptyList() : tag) {
						names.add(id(n));
					}

					if (tag == null) {
						throw new CommandException("arguments.entity.tag.unknown", new Object[] { bare.substring(1) });
					}
				} else {
					String n = id(bare);

					if (!EntityList.isStringValidEntityName(new ResourceLocation(n))) {
						throw new CommandException("commands.generic.entity.invalidType", new Object[] { bare });
					}

					names.add(n);

					if (!not && !n.equals("minecraft:player")) {
						playersOnly = false;
					}
				}

				if (!not && !names.contains("minecraft:player") && (type == 'p' || type == 'a')) {
					return Collections.<T>emptyList();
				}

				if (!not && type == 'r') {
					playersOnly = false;
				}

				tests.add(e -> names.contains(key(e)) != not);
				break;
			}
			case "nbt": {
				final NBTTagCompound want = AeroCommandSyntax.upgradeNbt(AeroCommandSyntax.parseNbt(bare));
				tests.add(e -> NBTUtil.areNBTEquals(want, CommandBase.entityToNBT(e), true) != not);
				break;
			}
			case "scores": {
				final List<Object[]> scores = new ArrayList<Object[]>();
				String in = v.trim();

				if (!in.startsWith("{") || !in.endsWith("}")) {
					throw new CommandException("argument.entity.options.unknown", new Object[] { k });
				}

				for (String[] s : split(in.substring(1, in.length() - 1))) {
					scores.add(new Object[] { s[0], AeroCommandSyntax.range(s[1]) });
				}

				tests.add(e -> {
					Scoreboard sb = server.worldServerForDimension(0).getScoreboard();
					String holder = e instanceof EntityPlayer ? e.getName() : e.getCachedUniqueIdString();

					for (Object[] s : scores) {
						ScoreObjective obj = sb.getObjective((String) s[0]);

						if (obj == null || !sb.entityHasObjective(holder, obj)) {
							return false;
						}

						Score sc = sb.getOrCreateScore(holder, obj);

						if (!AeroCommandSyntax.inRange((double[]) s[1], sc.getScorePoints())) {
							return false;
						}
					}

					return true;
				});
				break;
			}
			case "advancements": {
				final List<Object[]> want = new ArrayList<Object[]>();
				String in = v.trim();

				if (!in.startsWith("{") || !in.endsWith("}")) {
					throw new CommandException("argument.entity.options.unknown", new Object[] { k });
				}

				for (String[] s : split(in.substring(1, in.length() - 1))) {
					Advancement a = server.func_191949_aK().func_192778_a(new ResourceLocation(s[0]));

					if (a == null) {
						throw new CommandException("commands.advancement.advancementNotFound", new Object[] { s[0] });
					}

					want.add(new Object[] { a, s[1] });
				}

				playersOnly = true;
				tests.add(e -> {
					if (!(e instanceof EntityPlayerMP)) {
						return false;
					}

					for (Object[] w : want) {
						AdvancementProgress p = ((EntityPlayerMP) e).func_192039_O().func_192747_a((Advancement) w[0]);
						String val = ((String) w[1]).trim();

						if (val.startsWith("{")) {
							try {
								for (String[] c : split(val.substring(1, val.length() - 1))) {
									CriterionProgress cp = p.func_192106_c(c[0]);

									if (cp == null || cp.func_192151_a() != Boolean.parseBoolean(c[1])) {
										return false;
									}
								}
							} catch (CommandException ex) {
								return false;
							}
						} else if (p.func_192105_a() != Boolean.parseBoolean(val)) {
							return false;
						}
					}

					return true;
				});
				break;
			}
			case "predicate": {
				// Aero Client (Minecraft 1.20 batch 18): a data pack's predicate about each entity, where it is
				final ResourceLocation pid = new ResourceLocation(bare);

				if (!net.minecraft.world.storage.loot.AeroLoot.hasPredicate(pid)) {
					throw new CommandException("predicate.unknown", new Object[] { pid });
				}

				tests.add(e -> AeroExecute.predicate(pid, e, e.getPositionVector(), e.world) != not);
				break;
			}
			default:
				throw new CommandException("commands.generic.selector_argument", new Object[] { k + "=" + v });
			}
		}

		final Vec3d pos = new Vec3d(ox, oy, oz);
		final double[] dist = distance;

		if (dist != null) {
			tests.add(e -> AeroCommandSyntax.inRange(dist, Math.sqrt(e.getDistanceSq(pos.xCoord, pos.yCoord, pos.zCoord))));
		}

		if (box != null) {
			final AxisAlignedBB bb = new AxisAlignedBB(Math.min(0.0D, box[0]), Math.min(0.0D, box[1]), Math.min(0.0D, box[2]),
					Math.max(0.0D, box[0]) + 1.0D, Math.max(0.0D, box[1]) + 1.0D, Math.max(0.0D, box[2]) + 1.0D).offset(pos.xCoord, pos.yCoord, pos.zCoord);
			tests.add(e -> bb.intersectsWith(e.getEntityBoundingBox()));
		}

		List<Entity> found = new ArrayList<Entity>();

		if (type == 's') {
			Entity e = sender.getCommandSenderEntity();

			if (e != null) {
				found.add(e);
			}
		} else {
			List<World> worlds = new ArrayList<World>();

			if (worldLimited) {
				worlds.add(sender.getEntityWorld());
			} else {
				Collections.addAll(worlds, server.worldServers);
			}

			if (playersOnly) {
				for (EntityPlayerMP p : server.getPlayerList().getPlayerList()) {
					if (worlds.contains(p.world) && (type == 'a' || p.isEntityAlive())) {
						found.add(p);
					}
				}
			} else {
				for (World w : worlds) {
					for (Entity e : new ArrayList<Entity>(w.loadedEntityList)) {
						if (e.isEntityAlive() || e instanceof EntityPlayer && type == 'a') {
							found.add(e);
						}
					}
				}
			}
		}

		List<T> out = new ArrayList<T>();

		outer: for (Entity e : found) {
			if (!cls.isAssignableFrom(e.getClass())) {
				continue;
			}

			for (Predicate<Entity> t : tests) {
				if (!t.apply(e)) {
					continue outer;
				}
			}

			out.add((T) e);
		}

		if (sort.equals("nearest") || sort.equals("furthest")) {
			final int sign = sort.equals("nearest") ? 1 : -1;
			Collections.sort(out, new Comparator<T>() {
				public int compare(T a, T b) {
					return sign * Double.compare(a.getDistanceSq(pos.xCoord, pos.yCoord, pos.zCoord), b.getDistanceSq(pos.xCoord, pos.yCoord, pos.zCoord));
				}
			});
		} else if (sort.equals("random")) {
			Collections.shuffle(out);
		}

		return out.size() > limit ? new ArrayList<T>(out.subList(0, limit)) : out;
	}

	private static boolean rotationIn(double[] r, float v) {
		if (!Double.isNaN(r[0]) && !Double.isNaN(r[1])) {
			double min = MathHelper.wrapDegrees((float) r[0]), max = MathHelper.wrapDegrees((float) r[1]);
			return min > max ? v >= min || v <= max : v >= min && v <= max;
		}

		return AeroCommandSyntax.inRange(new double[] { Double.isNaN(r[0]) ? Double.NaN : MathHelper.wrapDegrees((float) r[0]),
				Double.isNaN(r[1]) ? Double.NaN : MathHelper.wrapDegrees((float) r[1]) }, v);
	}

	private static double parse(String v) throws CommandException {
		try {
			return Double.parseDouble(v);
		} catch (NumberFormatException e) {
			throw new CommandException("commands.generic.num.invalid", new Object[] { v });
		}
	}

	private static GameType gameType(String s) throws CommandException {
		switch (s) {
		case "survival":
			return GameType.SURVIVAL;
		case "creative":
			return GameType.CREATIVE;
		case "adventure":
			return GameType.ADVENTURE;
		case "spectator":
			return GameType.SPECTATOR;
		default:
			throw new CommandException("argument.entity.options.mode.invalid", new Object[] { s });
		}
	}

	/** A 1.20 entity name as this game's id ("minecraft:zombified_piglin" -> "minecraft:zombie_pigman"). */
	static String id(String name) {
		String n = EntityList.aeroModernName(name.startsWith("minecraft:") ? name.substring(10) : name);
		return n.contains(":") ? n : "minecraft:" + n;
	}

	static String key(Entity e) {
		if (e instanceof EntityPlayer) {
			return "minecraft:player";
		}

		ResourceLocation r = EntityList.func_191301_a(e);
		return r == null ? "" : r.toString();
	}
}
