package com.kskeskin.backrooms.world;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModBlocks;

/**
 * Level 2: copies the bundled city schematic into every chunk, wrapped around, so the city repeats endlessly in
 * all four directions. The exit apartment's door becomes the (dark oak looking) exit door in every copy.
 */
public class Level2ChunkGenerator extends ChunkGenerator {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, BackroomsMod.id("level2"));

	public static final MapCodec<Level2ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(RegistryOps.retrieveGetter(Registries.BIOME))
					.apply(instance, instance.stable(Level2ChunkGenerator::new)));

	/** Height of the dimension (see dimension_type/level2.json). */
	public static final int HEIGHT = 64;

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
		CitySchematic.Exit exit = level2.exit();
		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		int top = Math.min(city.height, HEIGHT);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = baseX + lx, z = baseZ + lz;
				int sx = Math.floorMod(x, city.width), sz = Math.floorMod(z, city.length);
				boolean exitColumn = exit != null && sx == exit.x() && sz == exit.z();
				for (int y = 0; y < top; y++) {
					BlockState state = city.get(sx, y, sz);
					if (exitColumn && (y == exit.y() || y == exit.y() + 1)) state = exitDoor(exit, y == exit.y());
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

	/** The exit door: faces into the apartment, so its leaf sits on the corridor side. */
	private static BlockState exitDoor(CitySchematic.Exit exit, boolean lower) {
		Direction into = exit.intoX() > 0 ? Direction.EAST : exit.intoX() < 0 ? Direction.WEST : exit.intoZ() > 0 ? Direction.SOUTH : Direction.NORTH;
		return ModBlocks.EXIT_DOOR.defaultBlockState()
				.setValue(DoorBlock.FACING, into)
				.setValue(DoorBlock.HINGE, exit.hingeRight() ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT)
				.setValue(DoorBlock.HALF, lower ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getGenDepth() {
		return 64;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}

	@Override
	public int getMinY() {
		return 0;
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
		BlockState[] col = new BlockState[city.height];
		for (int y = 0; y < city.height; y++) col[y] = city.get(sx, y, sz);
		return new NoiseColumn(0, col);
	}

	@Override
	public void addDebugScreenInfo(List<String> list, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext) {
		list.add("Backrooms Level 2 (city " + Math.floorMod(blockPos.getX(), CitySchematic.get().width) + ", "
				+ Math.floorMod(blockPos.getZ(), CitySchematic.get().length) + ")");
	}
}
