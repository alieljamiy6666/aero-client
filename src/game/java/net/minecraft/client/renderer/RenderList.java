package net.minecraft.client.renderer;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.chunk.ListedRenderChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockRenderLayer;

public class RenderList extends ChunkRenderContainer {
	public void renderChunkLayer(BlockRenderLayer layer) {
		if (this.initialized) {
			// Aero Client: Chunk Batching draws whole regions at once when it can
			if (net.aeroclient.module.performance.ChunkBatchingModule.renderLayer(this.renderChunks, layer,
					aeroViewX(), aeroViewY(), aeroViewZ())) {
				GlStateManager.resetColor();
				this.renderChunks.clear();
				return;
			}
			for (RenderChunk renderchunk : this.renderChunks) {
				ListedRenderChunk listedrenderchunk = (ListedRenderChunk) renderchunk;
				GlStateManager.pushMatrix();
				this.preRenderChunk(renderchunk);
				GlStateManager.callList(listedrenderchunk.getDisplayList(layer, listedrenderchunk.getCompiledChunk()));
				GlStateManager.popMatrix();
			}

			GlStateManager.resetColor();
			this.renderChunks.clear();
		}
	}
}
