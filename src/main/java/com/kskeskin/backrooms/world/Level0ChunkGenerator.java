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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.ExitMarkBlock;
import com.kskeskin.backrooms.block.WhiteRoomShellBlock;

/**
 * Chunk generator for Level 0. Vertical layout (dimension min_y = 0):
 * <pre>
 * y=7  ceiling tile (backing)
 * y=6  ceiling tile / fluorescent light
 * y=2..5  air, wallpaper walls (doorways: air y=2..4, wall at y=5)
 * y=1  damp carpet (the floor you walk on)
 * y=0  damp carpet (sub floor)
 * </pre>
 */
public class Level0ChunkGenerator extends ChunkGenerator {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, BackroomsMod.id("level0"));

	public static final MapCodec<Level0ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(RegistryOps.retrieveGetter(Registries.BIOME))
					.apply(instance, instance.stable(Level0ChunkGenerator::new)));

	public static final int FLOOR_Y = 1;
	public static final int CEILING_Y = 6;

	public Level0ChunkGenerator(HolderGetter<Biome> biomes) {
		super(new FixedBiomeSource(biomes.getOrThrow(BIOME)));
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		Level0Layout layout = LayoutHolder.get();
		BlockState carpet = ModBlocks.DAMP_CARPET.defaultBlockState();
		BlockState wall = ModBlocks.WALLPAPER.defaultBlockState();
		BlockState tile = ModBlocks.CEILING_TILE.defaultBlockState();
		BlockState light = ModBlocks.FLUORESCENT_LIGHT.defaultBlockState();
		BlockState broken = ModBlocks.BROKEN_FLUORESCENT_LIGHT.defaultBlockState();
		BlockState flickering = ModBlocks.FLICKERING_LIGHT.defaultBlockState();
		BlockState nervous = ModBlocks.NERVOUS_FLICKERING_LIGHT.defaultBlockState();
		BlockState roomFloor = ModBlocks.WHITE_ROOM_FLOOR.defaultBlockState();
		BlockState roomLight = ModBlocks.WHITE_ROOM_LIGHT.defaultBlockState();

		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(0));

		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = baseX + lx, z = baseZ + lz;
				section.setBlockState(lx, 0, lz, carpet, false);
				section.setBlockState(lx, FLOOR_Y, lz, carpet, false);
				int part = layout.roomPart(x, z);

				switch (layout.column(x, z)) {
					case WALL -> {
						for (int y = 2; y <= 5; y++) section.setBlockState(lx, y, lz, wall, false);
					}
					case DOORWAY -> section.setBlockState(lx, 5, lz, wall, false);
					case EXIT -> {
						// set below with the marks around it
					}
					case ROOM -> section.setBlockState(lx, FLOOR_Y, lz, roomFloor, false);
					case ROOM_SHELL -> {
						BlockState shell = ModBlocks.shell(WhiteRoomShellBlock.Style.WALLPAPER, WhiteRoomShellBlock.direction(part));
						for (int y = 2; y <= 5; y++) section.setBlockState(lx, y, lz, shell, false);
					}
					case FLOOR -> {
					}
				}

				int lat = layout.exitLat(x, z);
				if (lat != Level0Layout.NO_MARK) {
					// the exit (Kerem 2026-12-18): a door-sized patch of wallpaper you walk into, ringed in red with red
					// arrows all around pointing at it. The old white room still sits behind it, unused.
					int[] d = layout.exitDoor(x, z);
					Direction front = d[2] > 0 ? Direction.WEST : d[2] < 0 ? Direction.EAST : d[3] > 0 ? Direction.NORTH : Direction.SOUTH;
					for (int y = 2; y <= 5; y++) {
						int mark = exitMark(lat, y);
						BlockState st = mark < 0 ? ModBlocks.EXIT_WALL.defaultBlockState()
								: ModBlocks.EXIT_MARK.defaultBlockState()
										.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, front)
										.setValue(ExitMarkBlock.PART, mark);
						section.setBlockState(lx, y, lz, st, false);
					}
				}

				BlockState ceiling = switch (layout.ceiling(x, z)) {
					case LIGHT -> light;
					case BROKEN_LIGHT -> broken;
					case FLICKERING_LIGHT -> flickering;
					case NERVOUS_LIGHT -> nervous;
					case ROOM_LIGHT -> roomLight;
					case TILE -> tile;
				};
				section.setBlockState(lx, CEILING_Y, lz, ceiling, false);
				section.setBlockState(lx, CEILING_Y + 1, lz, tile, false);
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	/**
	 * The painted wall block at sideways offset {@code lat} from the exit (negative = left of someone facing it) and
	 * height {@code y}, or -1 for the walk-through exit itself (lat 0, y 2..3). The ring takes the 3x3 blocks around
	 * the exit's top (open at the bottom), arrows fill the rest of the wall up to 3 blocks to either side.
	 */
	public static int exitMark(int lat, int y) {
		if (lat == 0) return y <= 3 ? -1 : y == 4 ? ExitMarkBlock.CIRCLE_TOP : ExitMarkBlock.ARROW_DOWN;
		boolean left = lat < 0;
		if (y == 5) return left ? ExitMarkBlock.ARROW_DOWN_RIGHT : ExitMarkBlock.ARROW_DOWN_LEFT;
		if (Math.abs(lat) == 1) {
			return switch (y) {
				case 4 -> left ? ExitMarkBlock.CIRCLE_TOP_LEFT : ExitMarkBlock.CIRCLE_TOP_RIGHT;
				case 3 -> left ? ExitMarkBlock.CIRCLE_LEFT : ExitMarkBlock.CIRCLE_RIGHT;
				default -> left ? ExitMarkBlock.CIRCLE_BOTTOM_LEFT : ExitMarkBlock.CIRCLE_BOTTOM_RIGHT;
			};
		}
		return left ? ExitMarkBlock.ARROW_RIGHT : ExitMarkBlock.ARROW_LEFT;
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getGenDepth() {
		return 16;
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
		return FLOOR_Y + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		BlockState carpet = ModBlocks.DAMP_CARPET.defaultBlockState();
		return new NoiseColumn(0, new BlockState[]{carpet, carpet});
	}

	@Override
	public void addDebugScreenInfo(List<String> list, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext) {
		list.add("Backrooms Level 0 (seed " + LayoutHolder.get().seed() + ")");
	}
}
