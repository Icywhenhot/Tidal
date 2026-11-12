package net.superkat.wavify;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.superkat.wavify.config.WavifyConfig;
import net.superkat.wavify.duck.WavifyWorld;
import net.superkat.wavify.sound.WavifySounds;
import net.superkat.wavify.util.FrameWatch;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Wavify implements ModInitializer {
	public static final String MOD_ID = "wavify";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		WavifyConfig.load();

		ClientTickEvents.END_LEVEL_TICK.register(clientWorld -> {
			WavifyWorld wavifyWorld = (WavifyWorld) clientWorld;
			FrameWatch.begin();
			wavifyWorld.wavify$wavifyWaveHandler().tick();
			FrameWatch.end();
		});

		WavifyParticles.registerParticles();
		WavifySounds.init();
	}
}