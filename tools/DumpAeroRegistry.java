/** Writes Aero Client's block registry (names, properties, values) and item names as JSON, for the structure
 * converters (convert_villages.py). Usage: javac -cp <classes>:<jars> DumpAeroRegistry.java; java ... DumpAeroRegistry tools/data */
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;

public class DumpAeroRegistry {
	public static void main(String[] a) throws Exception {
		Bootstrap.register();
		StringBuilder b = new StringBuilder("{\n");
		boolean first = true;
		for (ResourceLocation r : Block.REGISTRY.getKeys()) {
			Block blk = Block.REGISTRY.getObject(r);
			if (!first) b.append(",\n");
			first = false;
			b.append("\"").append(r.getResourcePath()).append("\": {");
			boolean f2 = true;
			for (IProperty<?> p : blk.getBlockState().getProperties()) {
				if (!f2) b.append(", ");
				f2 = false;
				b.append("\"").append(p.getName()).append("\": [");
				boolean f3 = true;
				for (Object v : p.getAllowedValues()) {
					if (!f3) b.append(", ");
					f3 = false;
					b.append("\"").append(((IProperty) p).getName((Comparable) v)).append("\"");
				}
				b.append("]");
			}
			b.append("}");
		}
		b.append("\n}\n");
		java.nio.file.Files.write(java.nio.file.Paths.get("" + a[0] + "/aero_blocks.json"), b.toString().getBytes("UTF-8"));
		StringBuilder it = new StringBuilder("[\n");
		boolean fi = true;
		for (ResourceLocation r : net.minecraft.item.Item.REGISTRY.getKeys()) {
			if (!fi) it.append(",\n");
			fi = false;
			it.append("\"").append(r.getResourcePath()).append("\"");
		}
		it.append("\n]\n");
		java.nio.file.Files.write(java.nio.file.Paths.get("" + a[0] + "/aero_items.json"), it.toString().getBytes("UTF-8"));
		System.out.println("blocks: " + Block.REGISTRY.getKeys().size());
	}
}
