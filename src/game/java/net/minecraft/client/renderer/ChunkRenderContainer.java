package net.minecraft.client.renderer;

import com.google.common.collect.Lists;
import java.util.List;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;

public abstract class ChunkRenderContainer {
	private double viewEntityX;
	private double viewEntityY;
	private double viewEntityZ;
	protected List<RenderChunk> renderChunks = Lists.<RenderChunk>newArrayListWithCapacity(17424);
	protected boolean initialized;

	public void initialize(double viewEntityXIn, double viewEntityYIn, double viewEntityZIn) {
		this.initialized = true;
		this.renderChunks.clear();
		this.viewEntityX = viewEntityXIn;
		this.viewEntityY = viewEntityYIn;
		this.viewEntityZ = viewEntityZIn;
	}

	public void preRenderChunk(RenderChunk renderChunkIn) {
		BlockPos blockpos = renderChunkIn.getPosition();
		// Aero Client: chunk vertices are relative to their 64-block region (see RenderChunk.preRenderBlocks)
		GlStateManager.translate((float) ((double) RenderChunk.aeroRegionOrigin(blockpos.getX()) - this.viewEntityX),
				(float) ((double) RenderChunk.aeroRegionOrigin(blockpos.getY()) - this.viewEntityY),
				(float) ((double) RenderChunk.aeroRegionOrigin(blockpos.getZ()) - this.viewEntityZ));
	}

	// Aero Client: where the camera is, for Chunk Batching
	public double aeroViewX() {
		return this.viewEntityX;
	}

	public double aeroViewY() {
		return this.viewEntityY;
	}

	public double aeroViewZ() {
		return this.viewEntityZ;
	}

	public void addRenderChunk(RenderChunk renderChunkIn, BlockRenderLayer layer) {
		this.renderChunks.add(renderChunkIn);
	}

	public abstract void renderChunkLayer(BlockRenderLayer layer);
}
