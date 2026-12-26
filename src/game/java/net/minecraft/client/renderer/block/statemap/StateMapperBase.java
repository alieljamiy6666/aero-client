package net.minecraft.client.renderer.block.statemap;

import com.google.common.collect.Maps;
import com.google.common.collect.UnmodifiableIterator;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;

public abstract class StateMapperBase implements IStateMapper {
	protected Map<IBlockState, ModelResourceLocation> mapStateModelLocations = Maps
			.<IBlockState, ModelResourceLocation>newLinkedHashMap();

	public String getPropertyString(Map<IProperty<?>, Comparable<?>> values) {
		StringBuilder stringbuilder = new StringBuilder();

		for (Entry<IProperty<?>, Comparable<?>> entry : values.entrySet()) {
			// Aero Client (Minecraft 1.20): water in a block doesn't change its model
			// (except sea pickles, which glow only in water: their dry model is the dead one)
			if (entry.getKey() == net.minecraft.block.AeroWaterlogging.WATERLOGGED
					&& !(values.containsKey(net.minecraft.block.BlockAeroOcean.SeaPickle.PICKLES))) {
				continue;
			}

			if (stringbuilder.length() != 0) {
				stringbuilder.append(",");
			}

			IProperty<?> iproperty = (IProperty) entry.getKey();
			stringbuilder.append(iproperty.getName());
			stringbuilder.append("=");
			stringbuilder.append(this.getPropertyName(iproperty, entry.getValue()));
		}

		if (stringbuilder.length() == 0) {
			stringbuilder.append("normal");
		}

		return stringbuilder.toString();
	}

	private <T extends Comparable<T>> String getPropertyName(IProperty<T> property, Comparable<?> value) {
		return property.getName((T) value);
	}

	public Map<IBlockState, ModelResourceLocation> putStateModelLocations(Block blockIn) {
		UnmodifiableIterator unmodifiableiterator = blockIn.getBlockState().getValidStates().iterator();

		while (unmodifiableiterator.hasNext()) {
			IBlockState iblockstate = (IBlockState) unmodifiableiterator.next();
			this.mapStateModelLocations.put(iblockstate, this.getModelResourceLocation(iblockstate));
		}

		return this.mapStateModelLocations;
	}

	protected abstract ModelResourceLocation getModelResourceLocation(IBlockState state);
}
