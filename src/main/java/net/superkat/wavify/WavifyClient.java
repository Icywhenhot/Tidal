package net.superkat.wavify;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.superkat.wavify.particles.BigSplashParticle;
import net.superkat.wavify.particles.SplashParticle;
import net.superkat.wavify.particles.SprayParticle;
import net.superkat.wavify.sprite.WavifySpriteHandler;
import net.superkat.wavify.util.FrameWatch;

public class WavifyClient {

    private static RenderType waveRenderLayer;

    public static RenderType getWaveRenderLayer() {
        if (waveRenderLayer == null) {
            waveRenderLayer = WaveLayer.create();
        }
        return waveRenderLayer;
    }

    private static final class WaveLayer extends RenderType {
        private WaveLayer() {
            super("wavify_waves", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true, () -> {}, () -> {});
        }

        static RenderType create() {
            return RenderType.create("wavify_waves", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                            .setTextureState(new TextureStateShard(WavifySpriteHandler.WAVE_ATLAS_ID, false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setLightmapState(LIGHTMAP)
                            .setOverlayState(OVERLAY)
                            .setOutputState(TRANSLUCENT_TARGET)
                            .createCompositeState(true));
        }
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(WavifyClient::registerParticleProviders);
        modEventBus.addListener(WavifyClient::registerReloadListeners);

        IEventBus forgeBus = MinecraftForge.EVENT_BUS;
        forgeBus.addListener(WavifyClient::onClientTick);
        forgeBus.addListener(WavifyClient::onLevelTick);
        forgeBus.addListener(WavifyClient::onLevelLoad);
        forgeBus.addListener(WavifyClient::onLevelUnload);
        forgeBus.addListener(WavifyClient::onChunkLoad);
        forgeBus.addListener(WavifyClient::onChunkUnload);
        forgeBus.addListener(WavifyClient::onRenderLevelStage);
        forgeBus.addListener(WavifyClient::onPlayerLoggingOut);
    }

    private static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(WavifyParticles.SPRAY_PARTICLE.get(), SprayParticle.Factory::new);
        event.registerSpriteSet(WavifyParticles.WHITE_SPRAY_PARTICLE.get(), SprayParticle.Factory::new);
        event.registerSpriteSet(WavifyParticles.SPLASH_PARTICLE.get(), SplashParticle.Factory::new);
        event.registerSpriteSet(WavifyParticles.BIG_SPLASH_PARTICLE.get(), BigSplashParticle.Factory::new);
    }

    private static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(ClientState.SPRITES);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        FrameWatch.tick(client);
        if (client.level == null || client.player == null) {
            ClientState.SOUND.hardReset();
            return;
        }
        ClientState.SOUND.tick();
    }

    private static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (Minecraft.getInstance().player == null) return;
        if (event.level instanceof ClientLevel level) {
            FrameWatch.begin();
            ClientState.wavesIn(level).tick();
            FrameWatch.end();
        }
    }

    private static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel level) {
            ClientState.worldChanged(level);
        }
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) {
            ClientState.disconnected();
        }
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel level) {
            ClientState.wavesIn(level).waterHandler.loadChunk(event.getChunk());
        }
    }

    private static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level) {
            ClientState.wavesIn(level).waterHandler.unloadChunk(event.getChunk());
        }
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        FrameWatch.begin();
        RenderType layer = getWaveRenderLayer();

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buffer = tesselator.getBuilder();

        buffer.begin(layer.mode(), layer.format());

        ClientState.wavesIn(mc.level).render(event.getPoseStack(), buffer);

        BufferBuilder.RenderedBuffer builtBuffer = buffer.endOrDiscardIfEmpty();
        if (builtBuffer != null) {
            layer.setupRenderState();
            BufferUploader.drawWithShader(builtBuffer);
            layer.clearRenderState();
        }
        FrameWatch.end();
    }

    private static void onPlayerLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.disconnected();
    }
}
