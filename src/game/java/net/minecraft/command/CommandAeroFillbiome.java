package net.minecraft.command;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketCustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.19.3's /fillbiome &lt;from&gt; &lt;to&gt; &lt;biome&gt; [replace &lt;filter&gt;]. This
 * version keeps one biome per column, so the whole column of each x, z in the area takes the biome.
 */
public class CommandAeroFillbiome extends CommandAeroBase {
	public static final String CHANNEL = "AERO|Biome";

	public String getCommandName() {
		return "fillbiome";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 7) {
			throw this.usage();
		}

		BlockPos a = parseBlockPos(sender, args, 0, false);
		BlockPos b = parseBlockPos(sender, args, 3, false);
		Biome biome = biome(args[6]);
		java.util.Set<Biome> filter = args.length > 8 && args[7].equals("replace") ? biomes(args[8]) : null;
		World w = sender.getEntityWorld();
		int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
		int y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
		int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
		long volume = (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
		int limit = w.getGameRules().getInt("commandModificationBlockLimit");

		if (volume > limit) {
			throw new CommandException("commands.fillbiome.toobig", new Object[] { Integer.valueOf(limit), Long.valueOf(volume) });
		}

		for (int cx = x0 >> 4; cx <= x1 >> 4; ++cx) {
			for (int cz = z0 >> 4; cz <= z1 >> 4; ++cz) {
				if (!w.isBlockLoaded(new BlockPos(cx << 4, 64, cz << 4))) {
					throw new CommandException("argument.pos.unloaded", new Object[0]);
				}
			}
		}

		byte id = (byte) Biome.getIdForBiome(biome);
		int n = 0;

		for (int cx = x0 >> 4; cx <= x1 >> 4; ++cx) {
			for (int cz = z0 >> 4; cz <= z1 >> 4; ++cz) {
				Chunk c = w.getChunkFromChunkCoords(cx, cz);
				byte[] arr = c.getBiomeArray();
				boolean changed = false;

				for (int x = Math.max(x0, cx << 4); x <= Math.min(x1, (cx << 4) + 15); ++x) {
					for (int z = Math.max(z0, cz << 4); z <= Math.min(z1, (cz << 4) + 15); ++z) {
						int i = (z & 15) << 4 | (x & 15);

						if (filter != null && !filter.contains(Biome.getBiome(arr[i] & 255)) || arr[i] == id) {
							continue;
						}

						arr[i] = id;
						changed = true;
						++n;
					}
				}

				if (changed) {
					c.setChunkModified();
					sendBiomes(w, c);
				}
			}
		}

		sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, n);
		notifyCommandListener(sender, this, "commands.fillbiome.success.count",
				new Object[] { Integer.valueOf(n), x0, y0, z0, x1, y1, z1 });
	}

	/** The biomes a filter names: one, or a biome tag's (batch 18: 1.20's own tags and the data packs'). */
	private static java.util.Set<Biome> biomes(String name) throws CommandException {
		java.util.Set<Biome> out = new java.util.HashSet<Biome>();

		if (name.startsWith("#")) {
			java.util.List<String> tag = AeroCommandSyntax.biomeTag(name);

			if (tag == null) {
				throw new CommandException("argument.resource_tag.not_found", new Object[] { name.substring(1), "worldgen/biome" });
			}

			for (String t : tag) {
				Biome b = AeroCommandSyntax.biome(t);

				if (b != null) {
					out.add(b);
				}
			}
		} else {
			out.add(biome(name));
		}

		return out;
	}

	private static Biome biome(String name) throws CommandException {
		Biome b = AeroCommandSyntax.biome(name);

		if (b == null) {
			throw new CommandException("argument.resource.not_found", new Object[] { name, "worldgen/biome" });
		}

		return b;
	}

	/** Tells the players who see a chunk its new biomes. */
	public static void sendBiomes(World w, Chunk c) {
		if (!(w instanceof WorldServer)) {
			return;
		}

		PlayerChunkMapEntry e = ((WorldServer) w).getPlayerChunkMap().getEntry(c.xPosition, c.zPosition);

		if (e != null) {
			PacketBuffer b = new PacketBuffer(Unpooled.buffer());
			b.writeInt(c.xPosition);
			b.writeInt(c.zPosition);
			b.writeBytes(c.getBiomeArray());
			e.sendPacket(new SPacketCustomPayload(CHANNEL, b));
		}
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length >= 1 && args.length <= 3) {
			return getTabCompletionCoordinate(args, 0, pos);
		} else if (args.length >= 4 && args.length <= 6) {
			return getTabCompletionCoordinate(args, 3, pos);
		} else if (args.length == 7 || args.length == 9) {
			return getListOfStringsMatchingLastWord(args, Biome.REGISTRY.getKeys());
		} else if (args.length == 8) {
			return getListOfStringsMatchingLastWord(args, new String[] { "replace" });
		}

		return Collections.<String>emptyList();
	}
}
