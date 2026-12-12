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
import com.kskeskin.backrooms.block.WhiteRoomShellBlock;

/**
 * Chunk generator for Level 1, the abandoned parking garage. Vertical layout (dimension min_y = 0):
 * <pre>
 * y=8     ceiling (backing)
 * y=7     concrete ceiling / motion sensor lights
 * y=3..6  air, off-white walls and columns
 * y=2     air, yellow base course of walls and columns
 * y=1     dark grey concrete floor with white lines (the floor you walk on)
 * y=0     concrete
 * </pre>
 * 5 blocks of headroom (y=2..6).
 */
public class Level1ChunkGenerator extends ChunkGenerator {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, BackroomsMod.id("level1"));

	public static final MapCodec<Level1ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(RegistryOps.retrieveGetter(Registries.BIOME))
					.apply(instance, instance.stable(Level1ChunkGenerator::new)));

	public static final int FLOOR_Y = Level1Layout.FLOOR_Y;
	public static final int CEILING_Y = Level1Layout.CEILING_Y;

	public Level1ChunkGenerator(HolderGetter<Biome> biomes) {
		super(new FixedBiomeSource(biomes.getOrThrow(BIOME)));
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		Level1Layout layout = LayoutHolder.level1();
		BlockState floor = ModBlocks.GARAGE_FLOOR.defaultBlockState();
		BlockState line = ModBlocks.GARAGE_LINE.defaultBlockState();
		BlockState base = ModBlocks.GARAGE_WALL_BASE.defaultBlockState();
		BlockState wall = ModBlocks.GARAGE_WALL.defaultBlockState();
		BlockState ceiling = ModBlocks.GARAGE_CEILING.defaultBlockState();
		BlockState lamp = ModBlocks.MOTION_LIGHT.defaultBlockState();
		BlockState roomFloor = ModBlocks.WHITE_ROOM_FLOOR.defaultBlockState();
		BlockState roomLight = ModBlocks.WHITE_ROOM_LIGHT.defaultBlockState();

		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(0));

		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = baseX + lx, z = baseZ + lz;
				section.setBlockState(lx, 0, lz, floor, false);
				BlockState top = layout.lamp(x, z) ? lamp : ceiling;
				switch (layout.column(x, z)) {
					case FLOOR -> section.setBlockState(lx, FLOOR_Y, lz, floor, false);
					case LINE -> section.setBlockState(lx, FLOOR_Y, lz, line, false);
					case WALL -> {
						section.setBlockState(lx, FLOOR_Y, lz, floor, false);
						section.setBlockState(lx, 2, lz, base, false);
						for (int y = 3; y < CEILING_Y; y++) section.setBlockState(lx, y, lz, wall, false);
					}
					case ROOM -> {
						section.setBlockState(lx, FLOOR_Y, lz, roomFloor, false);
						top = roomLight;
					}
					case ROOM_SHELL -> {
						Direction face = WhiteRoomShellBlock.direction(layout.roomPart(x, z));
						section.setBlockState(lx, FLOOR_Y, lz, floor, false);
						section.setBlockState(lx, 2, lz, ModBlocks.shell(WhiteRoomShellBlock.Style.GARAGE_BASE, face), false);
						BlockState shell = ModBlocks.shell(WhiteRoomShellBlock.Style.GARAGE_WALL, face);
						for (int y = 3; y < CEILING_Y; y++) section.setBlockState(lx, y, lz, shell, false);
					}
					case EXIT -> {
						// windowless steel fire door; the leaf sits on the garage side of its block,
						// so the doorway can't be entered without opening the door
						Level1Layout.Region r = layout.region(Math.floorDiv(x, Level1Layout.REGION), Math.floorDiv(z, Level1Layout.REGION));
						Direction into = r.intoX > 0 ? Direction.EAST : r.intoX < 0 ? Direction.WEST : r.intoZ > 0 ? Direction.SOUTH : Direction.NORTH;
						BlockState door = ModBlocks.FIRE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, into);
						section.setBlockState(lx, FLOOR_Y, lz, floor, false);
						section.setBlockState(lx, 2, lz, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), false);
						section.setBlockState(lx, 3, lz, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), false);
						section.setBlockState(lx, 4, lz, ModBlocks.EXIT_SIGN.defaultBlockState()
								.setValue(BlockStateProperties.HORIZONTAL_FACING, into.getOpposite()), false);
						BlockState shell = ModBlocks.shell(WhiteRoomShellBlock.Style.GARAGE_WALL, into);
						for (int y = 5; y < CEILING_Y; y++) section.setBlockState(lx, y, lz, shell, false);
					}
				}
				section.setBlockState(lx, CEILING_Y, lz, top, false);
				section.setBlockState(lx, CEILING_Y + 1, lz, ceiling, false);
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
		return FLOOR_Y + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		BlockState floor = ModBlocks.GARAGE_FLOOR.defaultBlockState();
		return new NoiseColumn(0, new BlockState[]{floor, floor});
	}

	@Override
	public void addDebugScreenInfo(List<String> list, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext) {
		list.add("Backrooms Level 1 (seed " + LayoutHolder.level1().seed() + ")");
	}
}
