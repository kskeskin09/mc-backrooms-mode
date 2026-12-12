package com.kskeskin.backrooms.world;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Level 2: copies the bundled city schematic into every chunk, wrapped around, so the city repeats endlessly in
 * all four directions, with the exit flat's fire doors and stairwell (see {@link Level2City}) in every copy.
 */
public class Level2ChunkGenerator extends ChunkGenerator {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, BackroomsMod.id("level2"));

	public static final MapCodec<Level2ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(RegistryOps.retrieveGetter(Registries.BIOME))
					.apply(instance, instance.stable(Level2ChunkGenerator::new)));

	/** Height of the dimension (see dimension_type/level2.json). */
	public static final int HEIGHT = 80;
	/** Bottom of the dimension: solid rock under the city, room for the exit basement. */
	public static final int MIN_Y = -16;

	public Level2ChunkGenerator(HolderGetter<Biome> biomes) {
		super(new FixedBiomeSource(biomes.getOrThrow(BIOME)));
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		CitySchematic city = CitySchematic.get();
		Level2City level2 = LayoutHolder.level2();
		BlockState rock = Blocks.STONE.defaultBlockState();
		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		int top = Math.min(city.height, HEIGHT + MIN_Y);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = baseX + lx, z = baseZ + lz;
				int sx = Math.floorMod(x, city.width), sz = Math.floorMod(z, city.length);
				Map<Integer, BlockState> over = level2.overrides(sx, sz);
				for (int y = MIN_Y; y < top; y++) {
					BlockState state = y < 0 ? rock : city.get(sx, y, sz);
					if (over != null) {
						BlockState o = over.get(y);
						if (o != null) state = o;
					}
					if (state.isAir()) continue;
					LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
					section.setBlockState(lx, y & 15, lz, state, false);
					// beds, signs, furnaces ... need their block entity (beds and signs are invisible without one)
					if (state.hasBlockEntity() && state.getBlock() instanceof EntityBlock eb) {
						BlockEntity be = eb.newBlockEntity(pos.set(x, y, z).immutable(), state);
						if (be != null) chunk.setBlockEntity(be);
					}
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getGenDepth() {
		return HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}

	@Override
	public int getMinY() {
		return MIN_Y;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types heightmapType, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		CitySchematic city = CitySchematic.get();
		int sx = Math.floorMod(x, city.width), sz = Math.floorMod(z, city.length);
		for (int y = city.height - 1; y >= 0; y--) {
			if (!city.isAir(sx, y, sz)) return y + 1;
		}
		return 0;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		CitySchematic city = CitySchematic.get();
		int sx = Math.floorMod(x, city.width), sz = Math.floorMod(z, city.length);
		BlockState[] col = new BlockState[city.height - MIN_Y];
		for (int y = MIN_Y; y < city.height; y++) col[y - MIN_Y] = y < 0 ? Blocks.STONE.defaultBlockState() : city.get(sx, y, sz);
		return new NoiseColumn(MIN_Y, col);
	}

	@Override
	public void addDebugScreenInfo(List<String> list, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext) {
		list.add("Backrooms Level 2 (city " + Math.floorMod(blockPos.getX(), CitySchematic.get().width) + ", "
				+ Math.floorMod(blockPos.getZ(), CitySchematic.get().length) + ")");
	}
}
