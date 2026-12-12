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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
 * Chunk generator for Level 3, the shelter (see {@link Level3Layout}). Dimension min_y = 0, height 16:
 * <pre>
 * y=8..15 rock (ceiling concrete)
 * y=7     ceiling with the tube fittings
 * y=4..6  air; walls dirty white
 * y=2..3  air; walls dark green
 * y=1     grey concrete floor
 * y=0     concrete
 * </pre>
 * Exit corridors: 3 high (y=2..4), the whole ceiling (y=5) bright white light, shelter walls.
 */
public class Level3ChunkGenerator extends ChunkGenerator {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, BackroomsMod.id("level3"));

	public static final MapCodec<Level3ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(RegistryOps.retrieveGetter(Registries.BIOME))
					.apply(instance, instance.stable(Level3ChunkGenerator::new)));

	private static final int TOP = 15;

	public Level3ChunkGenerator(HolderGetter<Biome> biomes) {
		super(new FixedBiomeSource(biomes.getOrThrow(BIOME)));
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	private static Direction dir(int dx, int dz) {
		return dx > 0 ? Direction.EAST : dx < 0 ? Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		Level3Layout layout = LayoutHolder.level3();
		BlockState floor = ModBlocks.BUNKER_FLOOR.defaultBlockState();
		BlockState low = ModBlocks.BUNKER_WALL.defaultBlockState();
		BlockState high = ModBlocks.BUNKER_WALL_UPPER.defaultBlockState();
		BlockState ceiling = ModBlocks.BUNKER_CEILING.defaultBlockState();
		BlockState lamp = ModBlocks.BUNKER_LIGHT.defaultBlockState();
		BlockState side = ModBlocks.BUNKER_LIGHT_SIDE.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		final int F = Level3Layout.FLOOR_Y, C = Level3Layout.CEILING_Y;

		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(0));

		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = baseX + lx, z = baseZ + lz;
				BlockState[] col = new BlockState[TOP + 1];
				// solid rock, painted like a tunnel wall where a tunnel runs past it
				for (int y = 0; y <= F; y++) col[y] = floor;
				col[2] = low;
				col[3] = low;
				for (int y = 4; y < C; y++) col[y] = high;
				for (int y = C; y <= TOP; y++) col[y] = ceiling;
				int[] text = layout.wallText(x, z);
				if (text != null) {
					Direction face = switch (text[1]) {
						case 0 -> Direction.NORTH;
						case 1 -> Direction.EAST;
						case 2 -> Direction.SOUTH;
						default -> Direction.WEST;
					};
					col[Level3Layout.TEXT_Y] = ModBlocks.BUNKER_WRITING.defaultBlockState()
							.setValue(BlockStateProperties.HORIZONTAL_FACING, face)
							.setValue(com.kskeskin.backrooms.block.BunkerWritingBlock.TILE, text[0]);
				}

				Object[] part = layout.roomPart(x, z);
				int kind = (Integer) part[0];
				Level3Layout.Exit e = (Level3Layout.Exit) part[1];
				if (kind != Level3Layout.R_NONE && kind != Level3Layout.R_SHELL) {
					Direction into = dir(e.intoX(), e.intoZ());
					BlockState door = ModBlocks.FIRE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, into);
					switch (kind) {
						case Level3Layout.R_DOOR -> {
							col[F + 1] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
							col[F + 2] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
							col[F + 3] = ModBlocks.BUNKER_EXIT_LIGHT.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, into.getOpposite());
						}
						case Level3Layout.R_ROOM -> {
							for (int y = F + 1; y <= F + Level3Layout.ROOM_HEIGHT; y++) col[y] = air;
							// the whole ceiling is bright white light (not on the tunnel power: it never goes out)
							col[F + Level3Layout.ROOM_HEIGHT + 1] = ModBlocks.WHITE_ROOM_LIGHT.defaultBlockState();
						}
						case Level3Layout.R_BOTTOM_DOOR -> {
							// the way on: a "STAFF" door at the end of the corridor
							BlockState staff = ModBlocks.STAFF_DOOR.defaultBlockState().setValue(DoorBlock.FACING, into);
							col[F + 1] = staff.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
							col[F + 2] = staff.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
						}
						case Level3Layout.R_ALCOVE -> {
							col[F + 1] = air;
							col[F + 2] = air;
						}
						default -> {
						}
					}
				} else if (kind == Level3Layout.R_NONE && layout.isTunnel(x, z)) {
					for (int y = F + 1; y < C; y++) col[y] = air;
					int l = layout.lamp(x, z);
					col[C] = l == 1 ? lamp : l == 2 ? side : ceiling;
				}
				for (int y = 0; y <= TOP; y++) section.setBlockState(lx, y, lz, col[y], false);
			}
		}
		return CompletableFuture.completedFuture(chunk);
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
		return Level3Layout.FLOOR_Y + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		BlockState floor = ModBlocks.BUNKER_FLOOR.defaultBlockState();
		return new NoiseColumn(0, new BlockState[]{floor, floor});
	}

	@Override
	public void addDebugScreenInfo(List<String> list, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext) {
		list.add("Backrooms Level 3 (seed " + LayoutHolder.level3().seed() + ")");
	}
}
