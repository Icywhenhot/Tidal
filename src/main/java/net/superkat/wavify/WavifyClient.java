package net.superkat.wavify;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.registries.DeferredClientRegister;
import net.neoforged.neoforge.client.resources.VanillaClientListeners;
import net.neoforged.neoforge.client.submit.RenderPhaseKeys;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.superkat.wavify.sprite.WavifySpriteHandler;
import net.superkat.wavify.particles.BigSplashParticle;
import net.superkat.wavify.particles.SplashParticle;
import net.superkat.wavify.particles.SprayParticle;
import net.superkat.wavify.util.FrameWatch;

@Mod(value = Wavify.MOD_ID, dist = Dist.CLIENT)
public class WavifyClient {

    private static final DeferredClientRegister.ParticleProviders PARTICLE_PROVIDERS = new DeferredClientRegister.ParticleProviders(Wavify.MOD_ID);

    static {
        PARTICLE_PROVIDERS.register(WavifyParticles.SPRAY_PARTICLE, () -> ParticleResources.instantiateSpriteParticleRegistration(WavifyParticles.SPRAY_PARTICLE.get(), SprayParticle.Factory::new));
        PARTICLE_PROVIDERS.register(WavifyParticles.WHITE_SPRAY_PARTICLE, () -> ParticleResources.instantiateSpriteParticleRegistration(WavifyParticles.WHITE_SPRAY_PARTICLE.get(), SprayParticle.Factory::new));
        PARTICLE_PROVIDERS.register(WavifyParticles.SPLASH_PARTICLE, () -> ParticleResources.instantiateSpriteParticleRegistration(WavifyParticles.SPLASH_PARTICLE.get(), SplashParticle.Factory::new));
        PARTICLE_PROVIDERS.register(WavifyParticles.BIG_SPLASH_PARTICLE, () -> ParticleResources.instantiateSpriteParticleRegistration(WavifyParticles.BIG_SPLASH_PARTICLE.get(), BigSplashParticle.Factory::new));
    }

    private static RenderType waveRenderLayer;

    private static RenderType getWaveRenderLayer() {
        if (waveRenderLayer == null) {
            waveRenderLayer = RenderTypes.entityTranslucent(WavifySpriteHandler.WAVE_ATLAS_ID, false);
        }
        return waveRenderLayer;
    }

    public WavifyClient(IEventBus modEventBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        PARTICLE_PROVIDERS.register(modEventBus);
        modEventBus.addListener(this::registerReloadListeners);

        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onLevelTick);
        NeoForge.EVENT_BUS.addListener(this::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(this::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(this::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(this::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(this::onSubmitCustomGeometry);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggingOut);
        NeoForge.EVENT_BUS.addListener(this::onGameShuttingDown);
    }

    private void registerReloadListeners(AddClientReloadListenersEvent event) {
        Identifier key = Identifier.fromNamespaceAndPath(Wavify.MOD_ID, "wave_sprites");
        event.addListener(key, ClientState.SPRITES);
        event.addDependency(VanillaClientListeners.TEXTURES, key);
        event.addDependency(key, VanillaClientListeners.LEVEL_EXTRACTOR);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        FrameWatch.tick(client);
        if (client.level == null || client.player == null) {
            ClientState.SOUND.hardReset();
            return;
        }
        ClientState.SOUND.tick();
    }

    private void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ClientLevel level) {
            if (Minecraft.getInstance().player == null) return;
            FrameWatch.begin();
            ClientState.wavesIn(level).tick();
            FrameWatch.end();
        }
    }

    private void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel level) {
            ClientState.wavesIn(level).reloadNearbyChunks();
            ClientState.SOUND.hardReset();
        }
    }

    private void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) {
            ClientState.SOUND.hardReset();
        }
    }

    private void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel level) {
            ClientState.wavesIn(level).waterHandler.loadChunk(event.getChunk());
        }
    }

    private void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level) {
            ClientState.wavesIn(level).waterHandler.unloadChunk(event.getChunk());
        }
    }

    private void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !ClientState.SPRITES.loaded()) return;
        ClientLevel level = mc.level;
        event.getSubmitNodeCollector().submitSpecial(RenderPhaseKeys.AFTER_TERRAIN, new CustomFeatureRenderer.Submit(
                event.getPoseStack().last().copy(), getWaveRenderLayer(),
                (pose, consumer) -> {
                    FrameWatch.begin();
                    ClientState.wavesIn(level).render(consumer);
                    FrameWatch.end();
                }));
    }

    private void onPlayerLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.SOUND.hardReset();
    }

    private void onGameShuttingDown(GameShuttingDownEvent event) {
        ClientState.SPRITES.clearAtlas();
    }
}
