package net.puffish.skillsmod.client.config;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.gui.GuiMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.puffish.skillsmod.SkillsMod;
import net.puffish.skillsmod.common.BackgroundPosition;
import org.apache.commons.lang3.RandomStringUtils;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;

public record ClientBackgroundConfig(
		Identifier texture,
		int width,
		int height,
		BackgroundPosition position
) {
	private static final ObjectOpenHashSet<ClientBackgroundHandle> HANDLES = new ObjectOpenHashSet<>();

	public static ClientBackgroundConfig create(
			Identifier textureId,
			int width,
			int height,
			BackgroundPosition position
	) {
		var id = SkillsMod.createIdentifier(RandomStringUtils.insecure()
				.next(16, "abcdefghijklmnopqrstuvwxyz0123456789"));
		var client = Minecraft.getInstance();
		client.execute(() -> client.getTextureManager()
				.registerProvider(id, new ClientBackgroundTextureProvider(textureId)));

		return new ClientBackgroundConfig(
				id,
				width,
				height,
				position
		);
	}

	public static void tick() {
		for (var handle : HANDLES) {
			handle.tick();
		}
	}

	private record ClientBackgroundTextureProvider(
			Identifier id
	) implements TextureProvider<ClientBackgroundResources, ClientBackgroundHandle> {

		@Override
		public ClientBackgroundResources prepareState(ResourceManager resourceManager, Identifier identifier) throws IOException {
			return new ClientBackgroundResources(Minecraft.getInstance()
					.getResourceManager()
					.getResource(id)
					.flatMap(resource -> Optional.ofNullable(
							SpriteResourceLoader.create(Set.of(GuiMetadataSection.TYPE)).loadSprite(id, resource)
					))
					.orElseGet(MissingTextureAtlasSprite::create));
		}

		@Override
		public ClientBackgroundResources missingState() {
			return new ClientBackgroundResources(MissingTextureAtlasSprite.create());
		}

		@Override
		public ClientBackgroundHandle createTexture(ClientBackgroundResources state, Identifier identifier) {
			return new ClientBackgroundHandle(state);
		}

		@Override
		public void dumpContents(Identifier identifier, Path outputDirectory, ClientBackgroundHandle texture) {
			TextureProvider2d.INSTANCE.dumpContents(this.id, outputDirectory, texture.textureResources);
		}

		@Override
		public void releaseTexture(ClientBackgroundHandle texture) {
			texture.close();
		}
	}

	private static class ClientBackgroundSprite extends TextureAtlasSprite {
		private ClientBackgroundSprite(SpriteContents contents) {
			super(contents.name(), contents, contents.width(), contents.height(), 0, 0, 0);
		}
	}

	private record ClientBackgroundResources(
			ClientBackgroundSprite sprite
	) implements TextureProvider.IntermediaryResources {
		private ClientBackgroundResources(SpriteContents contents) {
			this(new ClientBackgroundSprite(contents));
		}

		@Override
		public void close() {
			sprite.close();
		}
	}

	public static class ClientBackgroundHandle implements TextureHandle {
		private final Identifier atlasLocation;
		private final GpuBuffer gpuBuffer;
		private final SpriteContents.AnimationState animationState;
		private final TextureResources textureResources;

		public ClientBackgroundHandle(ClientBackgroundResources resources) {
			var sprite = resources.sprite;
			var contents = sprite.contents();
			atlasLocation = sprite.atlasLocation();

			var size = Mth.roundToward(SpriteContents.UBO_SIZE, RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment());
			var byteBuffer = MemoryUtil.memAlloc(size);

			sprite.uploadSpriteUbo(byteBuffer, 0, 0, contents.width(), contents.height(), size);

			gpuBuffer = RenderSystem.getDevice().createBuffer(atlasLocation::toString, GpuBuffer.USAGE_UNIFORM, byteBuffer);
			animationState = contents.createAnimationState(gpuBuffer.slice(), size);

			var texture = RenderSystem.getDevice().createTexture(
					atlasLocation.toString(),
					GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
					GpuFormat.RGBA8_UNORM,
					contents.width(),
					contents.height(),
					1,
					1
			);
			var textureView = RenderSystem.getDevice().createTextureView(texture);
			var sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);

			textureResources = new TextureResources(texture, textureView, sampler);

			if (!contents.isAnimated()) {
				contents.uploadFirstFrame(texture, 0);
			}
			if (animationState != null) {
				uploadAnimationFrames();
				HANDLES.add(this);
			}
		}

		private void uploadAnimationFrames() {
			try (var renderPass = RenderSystem.getDevice()
					.createCommandEncoder()
					.createRenderPass(() -> "Animate " + atlasLocation, RenderPassLayouts.COLOR_ONLY, textureView())) {
				RenderSystem.bindDefaultUniforms(renderPass);

				if (animationState.needsToDraw()) {
					animationState.drawToAtlas(renderPass, animationState.getDrawUbo(0));
				}
			}
		}

		private void close() {
			gpuBuffer.close();
			textureResources.close();
			if (animationState != null) {
				HANDLES.remove(this);
				animationState.close();
			}
		}

		public void tick() {
			if (animationState != null) {
				animationState.tick();
				uploadAnimationFrames();
			}
		}

		@Override
		public GpuTextureView textureView() {
			return textureResources.textureView();
		}

		@Override
		public GpuSampler sampler() {
			return textureResources.sampler();
		}
	}

	public void dispose() {
		var client = Minecraft.getInstance();
		client.execute(() -> client.getTextureManager()
				.release(this.texture));
	}
}
