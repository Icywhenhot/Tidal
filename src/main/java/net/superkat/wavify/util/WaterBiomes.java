package net.superkat.wavify.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

public final class WaterBiomes {

    private static final TagKey<Biome> C_RIVER = TagKey.create(Registries.BIOME, new ResourceLocation("c", "river"));
    private static final TagKey<Biome> C_OCEAN = TagKey.create(Registries.BIOME, new ResourceLocation("c", "ocean"));

    private WaterBiomes() {
    }

    public static boolean isRiver(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_RIVER) || biome.is(C_RIVER);
    }

    public static boolean isOcean(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(C_OCEAN);
    }

    public static boolean isFrozen(Level level, BlockPos pos) {
        return level.getBiome(pos).value().getBaseTemperature() < 0.15f;
    }
}
