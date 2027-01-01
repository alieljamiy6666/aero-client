package net.minecraft.command;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.19's /place feature (trees, huge mushrooms, wells, spikes, fossils,
 * dungeons...), structure (desert and jungle temples, igloo, swamp hut) and template (structure block files and
 * the built-in ones). Jigsaw pools need 1.20's data, which this version doesn't have.
 */
public class CommandAeroPlace extends CommandAeroBase {
	private static final String[] FEATURES = { "acacia", "birch", "cherry", "dark_oak", "desert_well", "fancy_oak", "fossil_coal",
			"huge_brown_mushroom", "huge_red_mushroom", "ice_spike", "jungle_bush", "jungle_tree", "mangrove", "mega_jungle_tree", "mega_pine",
			"mega_spruce", "monster_room", "oak", "pine", "spruce", "super_birch_bees", "swamp_oak", "tall_mangrove" };
	private static final String[] STRUCTURES = { "ancient_city", "bastion_remnant", "buried_treasure", "desert_pyramid", "end_city", "fortress",
			"igloo", "jungle_pyramid", "mansion", "mineshaft", "mineshaft_mesa", "monument", "ocean_ruin_cold", "ocean_ruin_warm", "pillager_outpost",
			"ruined_portal", "ruined_portal_desert", "ruined_portal_jungle", "ruined_portal_mountain", "ruined_portal_nether", "ruined_portal_ocean",
			"ruined_portal_swamp", "shipwreck", "shipwreck_beached", "stronghold", "swamp_hut", "trail_ruins", "village_desert", "village_plains",
			"village_savanna", "village_snowy", "village_taiga" };

	public String getCommandName() {
		return "place";
	}

	@Nullable
	static WorldGenerator feature(String name, EaglercraftRandom rand) {
		String n = name.startsWith("minecraft:") ? name.substring(10) : name;
		IBlockState jungleLog = Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.JUNGLE);
		IBlockState jungleLeaves = Blocks.LEAVES.getDefaultState().withProperty(BlockOldLeaf.VARIANT, BlockPlanks.EnumType.JUNGLE)
				.withProperty(BlockLeaves.CHECK_DECAY, Boolean.valueOf(false));
		IBlockState oakLeaves = Blocks.LEAVES.getDefaultState().withProperty(BlockOldLeaf.VARIANT, BlockPlanks.EnumType.OAK)
				.withProperty(BlockLeaves.CHECK_DECAY, Boolean.valueOf(false));

		switch (n) {
		case "oak":
		case "oak_bees_0002":
		case "oak_bees_002":
		case "oak_bees_005":
			return new WorldGenTrees(true);
		case "fancy_oak":
		case "fancy_oak_bees_0002":
		case "fancy_oak_bees_002":
		case "fancy_oak_bees_005":
			return new WorldGenBigTree(true);
		case "birch":
		case "birch_bees_0002":
		case "birch_bees_002":
		case "birch_bees_005":
			return new WorldGenBirchTree(true, false);
		case "super_birch_bees":
		case "super_birch_bees_0002":
			return new WorldGenBirchTree(true, true);
		case "spruce":
			return new WorldGenTaiga2(true);
		case "pine":
			return new WorldGenTaiga1();
		case "mega_spruce":
			return new WorldGenMegaPineTree(true, true);
		case "mega_pine":
			return new WorldGenMegaPineTree(true, false);
		case "jungle_tree":
		case "jungle_tree_no_vine":
			return new WorldGenTrees(true, 4 + rand.nextInt(7), jungleLog, jungleLeaves, n.equals("jungle_tree"));
		case "mega_jungle_tree":
			return new WorldGenMegaJungle(true, 10, 20, jungleLog, jungleLeaves);
		case "jungle_bush":
			return new WorldGenShrub(jungleLog, oakLeaves);
		case "dark_oak":
			return new WorldGenCanopyTree(true);
		case "acacia":
			return new WorldGenSavannaTree(true);
		case "swamp_oak":
			return new WorldGenSwamp();
		case "cherry":
		case "cherry_bees_005":
			return new WorldGenCherryTree(true);
		case "mangrove":
			return new WorldGenMangroveTree(true, false);
		case "tall_mangrove":
			return new WorldGenMangroveTree(true, true);
		case "huge_red_mushroom":
			return new WorldGenBigMushroom(Blocks.RED_MUSHROOM_BLOCK);
		case "huge_brown_mushroom":
			return new WorldGenBigMushroom(Blocks.BROWN_MUSHROOM_BLOCK);
		case "desert_well":
			return new WorldGenDesertWells();
		case "ice_spike":
			return new WorldGenIceSpike();
		case "fossil_coal":
		case "fossil_diamonds":
			return new WorldGenFossils();
		case "monster_room":
		case "monster_room_deep":
			return new WorldGenDungeons();
		default:
			return null;
		}
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 2) {
			throw this.usage();
		}

		World w = sender.getEntityWorld();
		String kind = args[0];
		String id = new ResourceLocation(args[1]).toString();
		BlockPos pos = args.length >= 5 ? parseBlockPos(sender, args, 2, false) : sender.getPosition();
		EaglercraftRandom rand = w.rand;

		if (!w.isBlockLoaded(pos)) {
			throw new CommandException("argument.pos.unloaded", new Object[0]);
		}

		switch (kind) {
		case "feature": {
			WorldGenerator g = feature(id, rand);

			if (g == null) {
				throw new CommandException("commands.place.feature.invalid", new Object[] { id });
			}

			if (!g.generate(w, rand, pos)) {
				throw new CommandException("commands.place.feature.failed", new Object[0]);
			}

			notifyCommandListener(sender, this, "commands.place.feature.success", new Object[] { id, pos.getX(), pos.getY(), pos.getZ() });
			return;
		}
		case "structure": {
			StructureComponent piece;
			String n = id.substring(10);

			switch (n) {
			case "desert_pyramid":
				piece = new ComponentScatteredFeaturePieces.DesertPyramid(rand, pos.getX(), pos.getZ());
				piece.offset(0, pos.getY() - 64, 0);
				break;
			case "jungle_pyramid":
				piece = new ComponentScatteredFeaturePieces.JunglePyramid(rand, pos.getX(), pos.getZ());
				break;
			case "igloo":
				piece = new ComponentScatteredFeaturePieces.Igloo(rand, pos.getX(), pos.getZ());
				break;
			case "swamp_hut":
				piece = new ComponentScatteredFeaturePieces.SwampHut(rand, pos.getX(), pos.getZ());
				break;
			default:
				this.placeStart(sender, w, id, n, pos);
				return;
			}

			StructureBoundingBox bb = piece.getBoundingBox();

			for (int cx = (bb.minX - 16) >> 4; cx <= (bb.maxX + 16) >> 4; ++cx) {
				for (int cz = (bb.minZ - 16) >> 4; cz <= (bb.maxZ + 16) >> 4; ++cz) {
					w.getChunkFromChunkCoords(cx, cz);
				}
			}

			if (!piece.addComponentParts(w, rand, new StructureBoundingBox(bb.minX - 16, 1, bb.minZ - 16, bb.maxX + 16, 255, bb.maxZ + 16))) {
				throw new CommandException("commands.place.structure.failed", new Object[0]);
			}

			notifyCommandListener(sender, this, "commands.place.structure.success", new Object[] { id, pos.getX(), pos.getY(), pos.getZ() });
			return;
		}
		case "template": {
			String ns = id.substring(0, id.indexOf(':')), path = id.substring(id.indexOf(':') + 1);
			// (batch 18: a data pack's structure of this name first)
			Template t = ((WorldServer) w).getStructureTemplateManager().aeroPackTemplate(new ResourceLocation(ns, path));

			for (String p : ns.equals("minecraft") ? new String[] { templatePath(path), path } : new String[] { path }) {
				if (t == null && p != null) {
					t = ((WorldServer) w).getStructureTemplateManager().get(server, new ResourceLocation(ns, p));
				}
			}

			if (t == null) {
				throw new CommandException("commands.place.template.invalid", new Object[] { id });
			}

			PlacementSettings ps = new PlacementSettings();
			int i = 5;

			if (args.length > i) {
				ps.setRotation(rotation(args[i++]));
			}

			if (args.length > i) {
				ps.setMirror(args[i].equals("front_back") ? Mirror.FRONT_BACK : args[i].equals("left_right") ? Mirror.LEFT_RIGHT : Mirror.NONE);
				++i;
			}

			if (args.length > i) {
				ps.setIntegrity((float) parseDouble(args[i++], 0.0D, 1.0D));
			}

			if (args.length > i) {
				ps.setSeed(Long.valueOf(parseLong(args[i++], Long.MIN_VALUE, Long.MAX_VALUE)));
			}

			t.addBlocksToWorld(w, pos, ps, 2);
			notifyCommandListener(sender, this, "commands.place.template.success", new Object[] { id, pos.getX(), pos.getY(), pos.getZ() });
			return;
		}
		case "jigsaw":
			throw new CommandException("aero.commands.place.unsupported", new Object[] { id });
		default:
			throw this.usage();
		}
	}

	/** A structure that world generation makes (villages, outposts, portals, cities...), started at pos's chunk. */
	private void placeStart(ICommandSender sender, World w, String id, String n, BlockPos pos) throws CommandException {
		net.minecraft.world.gen.IChunkGenerator g = ((WorldServer) w).getChunkProvider().aeroGenerator();
		net.minecraft.world.gen.structure.MapGenStructure gen = null;

		if (g instanceof net.minecraft.world.gen.ChunkGeneratorOverworld) {
			gen = ((net.minecraft.world.gen.ChunkGeneratorOverworld) g).aeroStructure(n);
		} else if (g instanceof net.minecraft.world.gen.ChunkGeneratorHell) {
			gen = ((net.minecraft.world.gen.ChunkGeneratorHell) g).aeroStructure(n);
		} else if (g instanceof net.minecraft.world.gen.ChunkGeneratorEnd && n.equals("end_city")) {
			gen = ((net.minecraft.world.gen.ChunkGeneratorEnd) g).aeroEndCities();
		}

		if (gen == null) {
			throw new CommandException("aero.commands.place.unsupported", new Object[] { id });
		}

		net.minecraft.world.gen.structure.StructureStart start;

		// (1.20 makes the structure asked for whatever the biome there: a desert village in a plains biome)
		String[] kinds = { "ruined_portal", "ruined_portal_desert", "ruined_portal_jungle", "ruined_portal_swamp", "ruined_portal_mountain",
				"ruined_portal_ocean", "ruined_portal_nether" };
		net.minecraft.world.gen.structure.MapGenRuinedPortal.aeroForcedKind = java.util.Arrays.asList(kinds).indexOf(n);
		net.minecraft.world.gen.structure.MapGenOceanRuin.aeroForcedKind = n.equals("ocean_ruin_cold") ? 1 : n.equals("ocean_ruin_warm") ? 2 : 0;
		net.minecraft.world.gen.structure.MapGenShipwreck.aeroForcedKind = n.equals("shipwreck") ? 1 : n.equals("shipwreck_beached") ? 2 : 0;
		net.minecraft.world.gen.structure.MapGenAeroVillage.aeroForcedType = n.startsWith("village_")
				? java.util.Arrays.asList(net.minecraft.world.gen.structure.MapGenAeroVillage.TYPES).indexOf(n.substring(8))
				: -1;

		try {
			start = gen.aeroStartAt(w, pos.getX() >> 4, pos.getZ() >> 4);
		} catch (RuntimeException e) {
			throw new CommandException("commands.place.structure.failed", new Object[0]);
		} finally {
			net.minecraft.world.gen.structure.MapGenRuinedPortal.aeroForcedKind = -1;
			net.minecraft.world.gen.structure.MapGenOceanRuin.aeroForcedKind = 0;
			net.minecraft.world.gen.structure.MapGenShipwreck.aeroForcedKind = 0;
			net.minecraft.world.gen.structure.MapGenAeroVillage.aeroForcedType = -1;
		}

		if (start == null || !start.isSizeableStructure() || start.getComponents().isEmpty()) {
			throw new CommandException("commands.place.structure.failed", new Object[0]);
		}

		StructureBoundingBox bb = start.getBoundingBox();

		// (1.20's checkLoaded: every chunk the structure covers must be loaded)
		for (int cx = bb.minX >> 4; cx <= bb.maxX >> 4; ++cx) {
			for (int cz = bb.minZ >> 4; cz <= bb.maxZ >> 4; ++cz) {
				if (!w.isBlockLoaded(new BlockPos(cx << 4, 0, cz << 4))) {
					throw new CommandException("argument.pos.unloaded", new Object[0]);
				}
			}
		}

		// one chunk at a time, as world generation does
		for (int cx = bb.minX >> 4; cx <= bb.maxX >> 4; ++cx) {
			for (int cz = bb.minZ >> 4; cz <= bb.maxZ >> 4; ++cz) {
				start.generateStructure(w, w.rand, new StructureBoundingBox(cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15));
			}
		}

		notifyCommandListener(sender, this, "commands.place.structure.success", new Object[] { id, pos.getX(), pos.getY(), pos.getZ() });
	}

	private static Rotation rotation(String s) throws CommandException {
		switch (s) {
		case "none":
			return Rotation.NONE;
		case "clockwise_90":
			return Rotation.CLOCKWISE_90;
		case "180":
			return Rotation.CLOCKWISE_180;
		case "counterclockwise_90":
			return Rotation.COUNTERCLOCKWISE_90;
		default:
			throw new CommandException("argument.enum.invalid", new Object[] { s });
		}
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "feature", "structure", "template", "jigsaw" });
		} else if (args.length == 2 && args[0].equals("feature")) {
			return getListOfStringsMatchingLastWord(args, FEATURES);
		} else if (args.length == 2 && args[0].equals("structure")) {
			return getListOfStringsMatchingLastWord(args, STRUCTURES);
		} else if (args.length >= 3 && args.length <= 5) {
			return getTabCompletionCoordinate(args, 2, pos);
		} else if (args.length == 6 && args[0].equals("template")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "none", "clockwise_90", "180", "counterclockwise_90" });
		} else if (args.length == 7 && args[0].equals("template")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "none", "front_back", "left_right" });
		}

		return Collections.<String>emptyList();
	}

	/**
	 * Where 1.20's structure files are kept here: 1.12's own under their 1.12 names (igloo, fossils, end city,
	 * woodland mansion), and the 1.20 structures this client adds under aero_&lt;structure&gt;/.
	 */
	static String templatePath(String path) {
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("igloo/(top|middle|bottom)").matcher(path);

		if (m.matches()) {
			return "igloo/igloo_" + m.group(1);
		}

		m = java.util.regex.Pattern.compile("fossil/(spine|skull)_([1-4])(_coal)?").matcher(path);

		if (m.matches()) {
			return "fossils/fossil_" + m.group(1) + "_0" + m.group(2) + (m.group(3) == null ? "" : m.group(3));
		}

		String[][] dirs = { { "end_city/", "endcity/" }, { "woodland_mansion/", "mansion/" }, { "underwater_ruin/", "aero_ocean_ruin/" },
				{ "village/", "aero_village/" }, { "ancient_city/", "aero_ancient_city/" }, { "bastion/", "aero_bastion/" },
				{ "trail_ruins/", "aero_trail_ruins/" }, { "ruined_portal/", "aero_ruined_portal/" },
				{ "pillager_outpost/", "aero_pillager_outpost/" }, { "shipwreck/", "aero_shipwreck/" } };

		for (String[] d : dirs) {
			if (path.startsWith(d[0])) {
				return d[1] + path.substring(d[0].length());
			}
		}

		return null;
	}
}
