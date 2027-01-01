package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTTagShort;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13+'s /execute: as, at, positioned (as, over), rotated (as), facing
 * (entity), align, anchored, in, if/unless (block, blocks, entity, score, data, dimension, loaded, biome), store
 * (result, success: block, entity, score, bossbar, storage) and run. Each fork runs the command with its own
 * source; the old form ("execute @e ~ ~ ~ ...") still works.
 */
public class AeroExecute {
	/** A source with where its results go (store). */
	static final class Ctx {
		final AeroCommandSource src;
		final List<Store> stores;

		Ctx(AeroCommandSource src, List<Store> stores) {
			this.src = src;
			this.stores = stores;
		}

		Ctx with(AeroCommandSource s) {
			return new Ctx(s, this.stores);
		}
	}

	interface Store {
		void store(MinecraftServer server, int value) throws CommandException;
	}

	private final MinecraftServer server;
	private final String[] args;
	private int i;
	private boolean forked;

	private AeroExecute(MinecraftServer server, String[] args) {
		this.server = server;
		this.args = args;
	}

	public static boolean is113(String first) {
		switch (first) {
		case "as":
		case "at":
		case "positioned":
		case "rotated":
		case "facing":
		case "align":
		case "anchored":
		case "in":
		case "if":
		case "unless":
		case "store":
		case "run":
		case "summon":
			return true;
		default:
			return false;
		}
	}

	public static void run(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		new AeroExecute(server, AeroCommandSyntax.joinBracketed(args)).go(sender);
	}

	private String next() throws CommandException {
		if (this.i >= this.args.length) {
			throw new WrongUsageException("commands.execute.usage", new Object[0]);
		}

		return this.args[this.i++];
	}

	private void go(ICommandSender sender) throws CommandException {
		List<Ctx> ctxs = new ArrayList<Ctx>();
		ctxs.add(new Ctx(AeroCommandSource.of(sender), Collections.<Store>emptyList()));

		while (this.i < this.args.length) {
			String sub = this.next();

			switch (sub) {
			case "as": {
				String t = this.next();
				List<Ctx> out = new ArrayList<Ctx>();

				for (Ctx c : ctxs) {
					for (Entity e : targets(c.src, t)) {
						out.add(c.with(c.src.withEntity(e)));
					}
				}

				ctxs = out;
				this.forked = true;
				break;
			}
			case "at": {
				String t = this.next();
				List<Ctx> out = new ArrayList<Ctx>();

				for (Ctx c : ctxs) {
					for (Entity e : targets(c.src, t)) {
						out.add(c.with(c.src.withWorld(e.world).withPos(e.getPositionVector()).withRotation(e.rotationYaw, e.rotationPitch)));
					}
				}

				ctxs = out;
				this.forked = true;
				break;
			}
			case "positioned": {
				String w = this.next();
				List<Ctx> out = new ArrayList<Ctx>();

				if (w.equals("as")) {
					String t = this.next();

					for (Ctx c : ctxs) {
						for (Entity e : targets(c.src, t)) {
							out.add(c.with(c.src.withPos(e.getPositionVector())));
						}
					}

					this.forked = true;
				} else if (w.equals("over")) {
					String map = this.next();

					for (Ctx c : ctxs) {
						BlockPos p = new BlockPos(c.src.pos);
						int y = height(c.src.world, p, map);
						out.add(c.with(c.src.withPos(new Vec3d(c.src.pos.xCoord, (double) y, c.src.pos.zCoord))));
					}
				} else {
					String y = this.next(), z = this.next();

					for (Ctx c : ctxs) {
						out.add(c.with(c.src.withPos(vec3(c.src, w, y, z, true))));
					}
				}

				ctxs = out;
				break;
			}
			case "rotated": {
				String w = this.next();
				List<Ctx> out = new ArrayList<Ctx>();

				if (w.equals("as")) {
					String t = this.next();

					for (Ctx c : ctxs) {
						for (Entity e : targets(c.src, t)) {
							out.add(c.with(c.src.withRotation(e.rotationYaw, e.rotationPitch)));
						}
					}

					this.forked = true;
				} else {
					String p = this.next();

					for (Ctx c : ctxs) {
						float yaw = (float) coord(c.src.yaw, w), pitch = (float) coord(c.src.pitch, p);
						out.add(c.with(c.src.withRotation(MathHelper.wrapDegrees(yaw), MathHelper.wrapDegrees(pitch))));
					}
				}

				ctxs = out;
				break;
			}
			case "facing": {
				String w = this.next();
				List<Ctx> out = new ArrayList<Ctx>();

				if (w.equals("entity")) {
					String t = this.next();
					boolean eyes = this.next().equals("eyes");

					for (Ctx c : ctxs) {
						for (Entity e : targets(c.src, t)) {
							Vec3d look = new Vec3d(e.posX, e.posY + (eyes ? (double) e.getEyeHeight() : 0.0D), e.posZ);
							float[] r = AeroCommandSyntax.facing(c.src.anchorPos(), look);
							out.add(c.with(c.src.withRotation(r[0], r[1])));
						}
					}

					this.forked = true;
				} else {
					String y = this.next(), z = this.next();

					for (Ctx c : ctxs) {
						float[] r = AeroCommandSyntax.facing(c.src.anchorPos(), vec3(c.src, w, y, z, true));
						out.add(c.with(c.src.withRotation(r[0], r[1])));
					}
				}

				ctxs = out;
				break;
			}
			case "align": {
				String axes = this.next();
				List<Ctx> out = new ArrayList<Ctx>();

				for (Ctx c : ctxs) {
					Vec3d p = c.src.pos;
					out.add(c.with(c.src.withPos(new Vec3d(axes.contains("x") ? Math.floor(p.xCoord) : p.xCoord,
							axes.contains("y") ? Math.floor(p.yCoord) : p.yCoord, axes.contains("z") ? Math.floor(p.zCoord) : p.zCoord))));
				}

				ctxs = out;
				break;
			}
			case "anchored": {
				boolean eyes = this.next().equals("eyes");
				List<Ctx> out = new ArrayList<Ctx>();

				for (Ctx c : ctxs) {
					out.add(c.with(c.src.withAnchor(eyes)));
				}

				ctxs = out;
				break;
			}
			case "in": {
				WorldServer w = dimension(this.next());
				List<Ctx> out = new ArrayList<Ctx>();

				for (Ctx c : ctxs) {
					double scale = scale(c.src.world) / scale(w);
					Vec3d p = c.src.pos;
					out.add(c.with(c.src.withWorld(w).withPos(new Vec3d(p.xCoord * scale, p.yCoord, p.zCoord * scale))));
				}

				ctxs = out;
				break;
			}
			case "if":
			case "unless": {
				boolean want = sub.equals("if");
				int start = this.i;
				List<Ctx> out = new ArrayList<Ctx>();
				int lastCount = 0;

				for (Ctx c : ctxs) {
					this.i = start;
					int n = this.test(c.src);
					boolean pass = n > 0 == want;

					if (pass) {
						out.add(c);
					}

					lastCount = want ? n : (n > 0 ? 0 : 1);
				}

				if (this.i >= this.args.length) {
					// the test ends the command: say whether it passed
					if (out.isEmpty()) {
						throw new CommandException("commands.execute.conditional.fail", new Object[0]);
					}

					for (Ctx c : out) {
						this.report(c, lastCount);
					}

					boolean counted = this.lastWasCounted && want;
					sender.addChatMessage(new TextComponentTranslation(
							counted ? "commands.execute.conditional.pass_count" : "commands.execute.conditional.pass", new Object[] { Integer.valueOf(lastCount) }));
					sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, this.forked ? out.size() : lastCount);
					return;
				}

				ctxs = out;
				break;
			}
			case "summon": {
				String id = net.minecraft.entity.EntityList.aeroModernName(this.next());
				List<Ctx> out = new ArrayList<Ctx>();

				for (Ctx c : ctxs) {
					NBTTagCompound tag = new NBTTagCompound();
					tag.setString("id", id);
					Entity e = net.minecraft.entity.EntityList.createEntityFromNBT(tag, c.src.world);

					if (e == null) {
						throw new CommandException("commands.summon.failed", new Object[0]);
					}

					e.setLocationAndAngles(c.src.pos.xCoord, c.src.pos.yCoord, c.src.pos.zCoord, e.rotationYaw, e.rotationPitch);
					c.src.world.spawnEntityInWorld(e);

					if (e instanceof net.minecraft.entity.EntityLiving) {
						((net.minecraft.entity.EntityLiving) e).onInitialSpawn(c.src.world.getDifficultyForLocation(new BlockPos(e)), null);
					}

					out.add(c.with(c.src.withEntity(e)));
				}

				ctxs = out;
				break;
			}
			case "store": {
				boolean result = this.next().equals("result");
				String kind = this.next();
				List<Ctx> out = new ArrayList<Ctx>();
				int start = this.i;

				for (Ctx c : ctxs) {
					this.i = start;
					List<Store> stores = new ArrayList<Store>(c.stores);
					stores.add(this.store(c.src, kind, result));
					out.add(new Ctx(c.src, stores));
				}

				ctxs = out;
				break;
			}
			case "run": {
				String cmd = CommandBase.buildString(this.args, this.i);
				this.i = this.args.length;
				int ok = 0, total = 0;

				for (Ctx c : ctxs) {
					AeroCommandSource s = c.src.fresh();
					int n = this.server.getCommandManager().executeCommand(s, cmd);
					int r = n > 0 ? (s.lastResult >= 0 ? s.lastResult : n) : 0;
					total += r;

					if (n > 0) {
						++ok;
					}

					for (Store st : c.stores) {
						st.store(this.server, st instanceof SuccessStore ? (n > 0 ? 1 : 0) : r);
					}
				}

				int value = this.forked ? ok : total;
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, value);

				if (ok == 0) {
					throw new AeroSilentFailure();
				}

				return;
			}
			default:
				throw new WrongUsageException("commands.execute.usage", new Object[0]);
			}
		}

		// (ends without run: the stores get nothing to store)
		throw new WrongUsageException("commands.execute.usage", new Object[0]);
	}

	private boolean lastWasCounted;

	private void report(Ctx c, int count) throws CommandException {
		for (Store st : c.stores) {
			st.store(this.server, st instanceof SuccessStore ? 1 : count);
		}
	}

	// ---------------------------------------------------------------- if / unless

	/** How many things the test found (0: it failed). */
	private int test(AeroCommandSource src) throws CommandException {
		String what = this.next();
		World w = src.world;
		this.lastWasCounted = false;

		switch (what) {
		case "block": {
			BlockPos p = blockPos(src, this.next(), this.next(), this.next());
			Object[] j = AeroCommandSyntax.joinFrom(this.args, this.i);
			this.i = ((Integer) j[1]).intValue();

			if (!w.isBlockLoaded(p)) {
				throw new CommandException("argument.pos.unloaded", new Object[0]);
			}

			return AeroCommandSyntax.blockPredicate((String) j[0]).test(w.getBlockState(p), w.getTileEntity(p)) ? 1 : 0;
		}
		case "blocks": {
			BlockPos a = blockPos(src, this.next(), this.next(), this.next());
			BlockPos b = blockPos(src, this.next(), this.next(), this.next());
			BlockPos d = blockPos(src, this.next(), this.next(), this.next());
			boolean masked = this.next().equals("masked");
			BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
			BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
			long size = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);

			if (size > 32768L) {
				throw new CommandException("commands.execute.blocks.toobig", new Object[] { Integer.valueOf(32768), Long.valueOf(size) });
			}

			int n = 0;
			this.lastWasCounted = true;

			for (BlockPos p : BlockPos.getAllInBoxMutable(min, max)) {
				BlockPos q = d.add(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ());
				IBlockState s1 = w.getBlockState(p), s2 = w.getBlockState(q);

				if (masked && AeroCommandSyntax.isAir(s1)) {
					continue;
				}

				if (s1 != s2) {
					return 0;
				}

				TileEntity t1 = w.getTileEntity(p), t2 = w.getTileEntity(q);

				if (t1 != null && t2 != null) {
					NBTTagCompound n1 = t1.writeToNBT(new NBTTagCompound()), n2 = t2.writeToNBT(new NBTTagCompound());
					n1.removeTag("x");
					n1.removeTag("y");
					n1.removeTag("z");
					n2.removeTag("x");
					n2.removeTag("y");
					n2.removeTag("z");

					if (!n1.equals(n2)) {
						return 0;
					}
				} else if (t1 != null || t2 != null) {
					return 0;
				}

				++n;
			}

			return Math.max(n, 1);
		}
		case "entity": {
			List<Entity> l = targets(src, this.next());
			this.lastWasCounted = true;
			return l.size();
		}
		case "score": {
			String holder = this.next();
			String obj = this.next();
			String op = this.next();
			Scoreboard sb = this.server.worldServerForDimension(0).getScoreboard();
			Integer a = score(sb, src, holder, obj);

			if (op.equals("matches")) {
				double[] r = AeroCommandSyntax.range(this.next());
				return a != null && AeroCommandSyntax.inRange(r, a.intValue()) ? 1 : 0;
			}

			Integer b = score(sb, src, this.next(), this.next());

			if (a == null || b == null) {
				return 0;
			}

			switch (op) {
			case "<":
				return a < b ? 1 : 0;
			case "<=":
				return a <= b ? 1 : 0;
			case "=":
				return a.intValue() == b.intValue() ? 1 : 0;
			case ">=":
				return a >= b ? 1 : 0;
			case ">":
				return a > b ? 1 : 0;
			default:
				throw new CommandException("arguments.operation.invalid", new Object[0]);
			}
		}
		case "data": {
			CommandAeroData.Target t = CommandAeroData.target(this.server, src, this.args, this.i);
			this.i = t.next;
			AeroNbtPath path = AeroNbtPath.parse(this.next());
			this.lastWasCounted = true;
			return path.get(t.read(this.server)).size();
		}
		case "dimension":
			return dimension(this.next()) == w ? 1 : 0;
		case "loaded": {
			BlockPos p = blockPos(src, this.next(), this.next(), this.next());
			return w.isBlockLoaded(p) ? 1 : 0;
		}
		case "biome": {
			BlockPos p = blockPos(src, this.next(), this.next(), this.next());
			String name = this.next();

			if (name.startsWith("#")) {
				// (batch 18: biome tags, 1.20's own and the data packs')
				List<String> tag = AeroCommandSyntax.biomeTag(name);

				if (tag == null) {
					throw new CommandException("argument.resource_tag.not_found", new Object[] { name.substring(1), "worldgen/biome" });
				}

				net.minecraft.world.biome.Biome here = w.getBiome(p);

				for (String t : tag) {
					if (AeroCommandSyntax.biome(t) == here) {
						return 1;
					}
				}

				return 0;
			}

			net.minecraft.world.biome.Biome b = AeroCommandSyntax.biome(name);

			if (b == null) {
				throw new CommandException("argument.resource.not_found", new Object[] { name, "worldgen/biome" });
			}

			return w.getBiome(p) == b ? 1 : 0;
		}
		case "predicate": {
			// Aero Client (Minecraft 1.20 batch 18): a data pack's predicate, at the position, as the entity
			net.minecraft.util.ResourceLocation id = new net.minecraft.util.ResourceLocation(this.next());

			if (!net.minecraft.world.storage.loot.AeroLoot.hasPredicate(id)) {
				throw new CommandException("predicate.unknown", new Object[] { id });
			}

			return predicate(id, src.entity, src.pos, w) ? 1 : 0;
		}
		default:
			throw new WrongUsageException("commands.execute.usage", new Object[0]);
		}
	}

	/** A data pack's predicate with "this" the entity (if any) and the origin the position (1.20's LootContext). */
	public static boolean predicate(net.minecraft.util.ResourceLocation id, @javax.annotation.Nullable Entity e, Vec3d pos, World w) {
		if (!(w instanceof net.minecraft.world.WorldServer)) {
			return false;
		}

		net.minecraft.world.storage.loot.AeroLoot.Ctx c = new net.minecraft.world.storage.loot.AeroLoot.Ctx((net.minecraft.world.WorldServer) w,
				w.rand);
		c.thisEntity = e;
		c.origin = pos;

		if (e instanceof net.minecraft.entity.EntityLivingBase) {
			c.tool = ((net.minecraft.entity.EntityLivingBase) e).getHeldItemMainhand();
		}

		if (e instanceof net.minecraft.entity.player.EntityPlayer) {
			c.luck = ((net.minecraft.entity.player.EntityPlayer) e).getLuck();
		}

		return net.minecraft.world.storage.loot.AeroLoot.predicate(id, c);
	}

	private Integer score(Scoreboard sb, AeroCommandSource src, String holder, String objective) throws CommandException {
		ScoreObjective o = sb.getObjective(objective);

		if (o == null) {
			throw new CommandException("commands.scoreboard.objectiveNotFound", new Object[] { objective });
		}

		String name = holderName(src, holder);

		if (name == null || !sb.entityHasObjective(name, o)) {
			return null;
		}

		return Integer.valueOf(sb.getOrCreateScore(name, o).getScorePoints());
	}

	private String holderName(AeroCommandSource src, String holder) throws CommandException {
		if (holder.startsWith("@")) {
			List<Entity> l = targets(src, holder);

			if (l.size() != 1) {
				return null;
			}

			Entity e = l.get(0);
			return e instanceof EntityPlayer ? e.getName() : e.getCachedUniqueIdString();
		}

		return holder;
	}

	// ---------------------------------------------------------------- store

	static class SuccessStore implements Store {
		final Store to;

		SuccessStore(Store to) {
			this.to = to;
		}

		public void store(MinecraftServer server, int value) throws CommandException {
			this.to.store(server, value);
		}
	}

	private Store store(final AeroCommandSource src, String kind, boolean result) throws CommandException {
		Store s;

		switch (kind) {
		case "block":
		case "entity":
		case "storage": {
			final CommandAeroData.Target t = CommandAeroData.target(this.server, src, this.args, this.i - 1);
			this.i = t.next;
			final AeroNbtPath path = AeroNbtPath.parse(this.next());
			final String type = this.next();
			final double scale = CommandBase.parseDouble(this.next());
			s = new Store() {
				public void store(MinecraftServer server, int value) throws CommandException {
					NBTTagCompound root = t.read(server);
					path.set(root, number(type, value * scale));
					t.write(server, root);
				}
			};
			break;
		}
		case "score": {
			final String holder = this.next();
			final String objective = this.next();
			s = new Store() {
				public void store(MinecraftServer server, int value) throws CommandException {
					Scoreboard sb = server.worldServerForDimension(0).getScoreboard();
					ScoreObjective o = sb.getObjective(objective);

					if (o == null) {
						throw new CommandException("commands.scoreboard.objectiveNotFound", new Object[] { objective });
					}

					List<String> names = new ArrayList<String>();

					if (holder.startsWith("@")) {
						for (Entity e : targets(src, holder)) {
							names.add(e instanceof EntityPlayer ? e.getName() : e.getCachedUniqueIdString());
						}
					} else {
						names.add(holder);
					}

					for (String n : names) {
						Score sc = sb.getOrCreateScore(n, o);
						sc.setScorePoints(value);
					}
				}
			};
			break;
		}
		case "bossbar": {
			final String id = new net.minecraft.util.ResourceLocation(this.next()).toString();
			final boolean max = this.next().equals("max");
			s = new Store() {
				public void store(MinecraftServer server, int value) throws CommandException {
					AeroCommandData.Bar b = AeroCommandData.get(server).bars.get(id);

					if (b == null) {
						throw new CommandException("commands.bossbar.unknown", new Object[] { id });
					}

					if (max) {
						b.max = Math.max(1, value);
					} else {
						b.value = value;
					}

					b.update();
					AeroCommandData.get(server).markDirty();
				}
			};
			break;
		}
		default:
			throw new WrongUsageException("commands.execute.usage", new Object[0]);
		}

		return result ? s : new SuccessStore(s);
	}

	static NBTBase number(String type, double v) throws CommandException {
		switch (type) {
		case "byte":
			return new NBTTagByte((byte) (long) Math.floor(v));
		case "short":
			return new NBTTagShort((short) (long) Math.floor(v));
		case "int":
			return new NBTTagInt((int) Math.floor(v));
		case "long":
			return new NBTTagLong((long) Math.floor(v));
		case "float":
			return new NBTTagFloat((float) v);
		case "double":
			return new NBTTagDouble(v);
		default:
			throw new WrongUsageException("commands.execute.usage", new Object[0]);
		}
	}

	// ---------------------------------------------------------------- words

	List<Entity> targets(AeroCommandSource src, String t) throws CommandException {
		if (t.startsWith("@")) {
			return EntitySelector.matchEntities(src, t, Entity.class);
		}

		List<Entity> l = new ArrayList<Entity>();

		try {
			l.add(CommandBase.getEntity(this.server, src, t));
		} catch (CommandException e) {
			// (no such player or entity: nothing)
		}

		return l;
	}

	private static double coord(double base, String s) throws CommandException {
		if (s.startsWith("~")) {
			return base + (s.length() > 1 ? CommandBase.parseDouble(s.substring(1)) : 0.0D);
		}

		return CommandBase.parseDouble(s);
	}

	/** A position (Vec3Argument): ~ from the source, ^ from its anchor and rotation; whole x and z numbers centred. */
	static Vec3d vec3(AeroCommandSource src, String x, String y, String z, boolean center) throws CommandException {
		if (x.startsWith("^") || y.startsWith("^") || z.startsWith("^")) {
			if (!x.startsWith("^") || !y.startsWith("^") || !z.startsWith("^")) {
				throw new CommandException("argument.pos.mixed", new Object[0]);
			}

			return AeroCommandSyntax.local(src.anchorPos(), src.yaw, src.pitch, num(x), num(y), num(z));
		}

		double dx = coord(src.pos.xCoord, x), dy = coord(src.pos.yCoord, y), dz = coord(src.pos.zCoord, z);

		if (center) {
			if (!x.startsWith("~") && x.indexOf('.') < 0) {
				dx += 0.5D;
			}

			if (!z.startsWith("~") && z.indexOf('.') < 0) {
				dz += 0.5D;
			}
		}

		return new Vec3d(dx, dy, dz);
	}

	static BlockPos blockPos(AeroCommandSource src, String x, String y, String z) throws CommandException {
		return new BlockPos(vec3(src, x, y, z, false));
	}

	private static double num(String s) throws CommandException {
		return s.length() > 1 ? CommandBase.parseDouble(s.substring(1)) : 0.0D;
	}

	WorldServer dimension(String name) throws CommandException {
		String n = name.startsWith("minecraft:") ? name.substring(10) : name;

		switch (n) {
		case "overworld":
			return this.server.worldServerForDimension(0);
		case "the_nether":
			return this.server.worldServerForDimension(-1);
		case "the_end":
			return this.server.worldServerForDimension(1);
		default:
			throw new CommandException("argument.dimension.invalid", new Object[] { name });
		}
	}

	private static double scale(World w) {
		return w.provider.getDimensionType().getId() == -1 ? 8.0D : 1.0D;
	}

	/** positioned over: the top of a heightmap. */
	private static int height(World w, BlockPos p, String map) throws CommandException {
		switch (map) {
		case "world_surface":
		case "motion_blocking":
			return w.getHeight(p).getY();
		case "motion_blocking_no_leaves":
		case "ocean_floor": {
			BlockPos top = w.getHeight(p);

			for (BlockPos q = top.down(); q.getY() >= 0; q = q.down()) {
				IBlockState s = w.getBlockState(q);

				boolean skip = s.getMaterial() == net.minecraft.block.material.Material.LEAVES
						|| map.equals("ocean_floor") && !s.getMaterial().blocksMovement();

				if (!skip && !AeroCommandSyntax.isAir(s)) {
					return q.getY() + 1;
				}
			}

			return 0;
		}
		default:
			throw new CommandException("argument.enum.invalid", new Object[] { map });
		}
	}
}
