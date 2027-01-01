package net.minecraft.network.datasync;

public class DataParameter<T> {
	private int id;
	private final DataSerializer<T> serializer;

	public DataParameter(int idIn, DataSerializer<T> serializerIn) {
		this.id = idIn;
		this.serializer = serializerIn;
	}

	public int getSerializerID() {
		return this.id;
	}

	public DataSerializer<T> getSerializerDataType() {
		return this.serializer;
	}

	public void setSerializerID(int id) {
		this.id = id;
	}

	/**
	 * Aero Client: equal by id, as in vanilla 1.12. Eaglercraft had dropped this, so the keys the client
	 * decodes from packets never matched an entity's own (SLIME_SIZE.equals(key) and so on), and
	 * notifyDataManagerChange did nothing on the client (slime, phantom, baby and puffer sizes, ...).
	 */
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		} else if (o != null && this.getClass() == o.getClass()) {
			return this.id == ((DataParameter<?>) o).id;
		} else {
			return false;
		}
	}

	public int hashCode() {
		return this.id;
	}
}
