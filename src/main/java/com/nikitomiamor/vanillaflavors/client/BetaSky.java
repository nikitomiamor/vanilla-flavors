package com.nikitomiamor.vanillaflavors.client;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Sky color from Alpha 1.2 to Beta 1.7.3. It came from a temperature noise at the player's position, not from
 * the biome (World.getSkyColor and BiomeGenBase.getSkyColorByTemp in b1.7.3): the noise is 4 octaves of 2D
 * simplex seeded with seed * 9871, read raw, with no clamping or mixing. Big values turn the sky cyan and
 * small ones lavender, and it changes smoothly as you walk, inside a single biome too.
 * Values read from the b1.7.3 jar: xv.b(II), ug (octaves) and cc (simplex).
 */
public final class BetaSky {
    private static long seed;
    private static Simplex[] octaves;

    private BetaSky() {}

    /**
     * Swaps the biome's color for the beta one and keeps what the game did to it. Time of day multiplies the
     * color and rain and thunder blend it toward its own gray, so the game's result is sky = a * base + b * gray(base)
     * per channel. Fitting a and b from the biome color and the result, then applying them to the beta color, grays
     * it in the rain the same way instead of bringing the hue back.
     */
    public static Vector3fc apply(ClientLevel level, BlockPos pos, Vector3fc sky) {
        Biome biome = level.getBiome(pos).value();
        EnvironmentAttributeMap attributes = biome.getAttributes();
        if (!attributes.contains(EnvironmentAttributes.SKY_COLOR)) return sky;
        Vector3fc base = attributes.applyModifier(EnvironmentAttributes.SKY_COLOR, EnvironmentAttributes.SKY_COLOR.defaultValue());

        int beta = skyColorByTemp((float) temperature(pos.getX(), pos.getZ()));
        float r = (beta >> 16 & 255) / 255.0F;
        float g = (beta >> 8 & 255) / 255.0F;
        float b = (beta & 255) / 255.0F;
        float baseMean = (base.x() + base.y() + base.z()) / 3.0F;
        float skyMean = (sky.x() + sky.y() + sky.z()) / 3.0F;
        float dx = base.x() - baseMean, dy = base.y() - baseMean, dz = base.z() - baseMean;
        float variance = dx * dx + dy * dy + dz * dz;
        float baseGray = gray(base.x(), base.y(), base.z());
        if (variance < 1.0E-6F || baseGray < 1.0E-4F) return sky;
        float a = (dx * (sky.x() - skyMean) + dy * (sky.y() - skyMean) + dz * (sky.z() - skyMean)) / variance;
        float offset = (skyMean - a * baseMean) * gray(r, g, b) / baseGray;
        return new Vector3f(channel(a, r, offset), channel(a, g, offset), channel(a, b, offset));
    }

    private static float gray(float r, float g, float b) {
        return r * 0.3F + g * 0.59F + b * 0.11F;
    }

    private static float channel(float a, float beta, float offset) {
        return Math.clamp(a * beta + offset, 0.0F, 1.0F);
    }

    /** BiomeGenBase.getSkyColorByTemp, the same in every overworld biome. */
    private static int skyColorByTemp(float temperature) {
        float t = Math.clamp(temperature / 3.0F, -1.0F, 1.0F);
        return Mth.hsvToRgb(0.62222224F - t * 0.05F, 0.5F + t * 0.1F, 1.0F);
    }

    /** WorldChunkManager.getTemperature(x, z): scale 0.025 (divided by 1.5 inside), frequency halving per octave. */
    private static double temperature(int x, int z) {
        Simplex[] noise = octaves(worldSeed());
        double frequency = 0.025 / 1.5;
        double total = 0.0;
        double scale = 1.0;
        double amplitude = 1.0;
        for (Simplex octave : noise) {
            total += octave.sample(x, z, frequency * scale, 0.55 / amplitude);
            scale *= 0.5;
            amplitude *= 0.5;
        }
        return total;
    }

    /** The real seed in singleplayer. Servers do not send it, so there the pattern is just a fixed one. */
    private static long worldSeed() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server != null ? server.getWorldGenSettings().options().seed() : 0L;
    }

    private static Simplex[] octaves(long worldSeed) {
        if (octaves == null || seed != worldSeed) {
            Random random = new Random(worldSeed * 9871L);
            Simplex[] created = new Simplex[4];
            for (int i = 0; i < created.length; i++) created[i] = new Simplex(random);
            seed = worldSeed;
            octaves = created;
        }
        return octaves;
    }

    /** NoiseGenerator2 from b1.7.3: 2D simplex noise. */
    private static final class Simplex {
        private static final int[][] GRADIENTS = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {1, 0}, {-1, 0},
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0, 1}, {0, -1}};
        private static final double SKEW = 0.5 * (Math.sqrt(3.0) - 1.0);
        private static final double UNSKEW = (3.0 - Math.sqrt(3.0)) / 6.0;

        private final int[] permutation = new int[512];
        private final double xOffset;
        private final double zOffset;

        Simplex(Random random) {
            xOffset = random.nextDouble() * 256.0;
            zOffset = random.nextDouble() * 256.0;
            random.nextDouble(); // third offset, unused in 2D
            for (int i = 0; i < 256; i++) permutation[i] = i;
            for (int i = 0; i < 256; i++) {
                int j = random.nextInt(256 - i) + i;
                int swap = permutation[i];
                permutation[i] = permutation[j];
                permutation[j] = swap;
                permutation[i + 256] = permutation[i];
            }
        }

        /** b1.7.3 rounds down this way: an exact negative integer goes one lower. */
        private static int floor(double value) {
            return value > 0.0 ? (int) value : (int) value - 1;
        }

        private static double corner(int gradient, double x, double z) {
            double t = 0.5 - x * x - z * z;
            if (t < 0.0) return 0.0;
            t *= t;
            return t * t * (GRADIENTS[gradient][0] * x + GRADIENTS[gradient][1] * z);
        }

        double sample(int blockX, int blockZ, double frequency, double amplitude) {
            double x = blockX * frequency + xOffset;
            double z = blockZ * frequency + zOffset;
            double skew = (x + z) * SKEW;
            int i = floor(x + skew);
            int j = floor(z + skew);
            double unskew = (i + j) * UNSKEW;
            double x0 = x - (i - unskew);
            double z0 = z - (j - unskew);
            int i1 = x0 > z0 ? 1 : 0;
            int j1 = x0 > z0 ? 0 : 1;
            double x1 = x0 - i1 + UNSKEW;
            double z1 = z0 - j1 + UNSKEW;
            double x2 = x0 - 1.0 + 2.0 * UNSKEW;
            double z2 = z0 - 1.0 + 2.0 * UNSKEW;
            int ii = i & 255;
            int jj = j & 255;
            int g0 = permutation[ii + permutation[jj]] % 12;
            int g1 = permutation[ii + i1 + permutation[jj + j1]] % 12;
            int g2 = permutation[ii + 1 + permutation[jj + 1]] % 12;
            return 70.0 * (corner(g0, x0, z0) + corner(g1, x1, z1) + corner(g2, x2, z2)) * amplitude;
        }
    }
}
