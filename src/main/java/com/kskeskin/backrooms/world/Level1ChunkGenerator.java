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
import com.kskeskin.backrooms.block.MotionLightBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;

/**
 * Chunk generator for Level 1, the abandoned parking garage. Vertical layout (dimension min_y = -16;
 * below y=0 everything is solid except the stairwells in the cores, which go down to y=-4):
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
		BlockState litLamp = lamp.setValue(MotionLightBlock.LIT, true);
		BlockState air = Blocks.AIR.defaultBlockState();

		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		LevelChunkSection upper = chunk.getSection(chunk.getSectionIndex(0));
		LevelChunkSection lower = chunk.getSection(chunk.getSectionIndex(-16));

		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = baseX + lx, z = baseZ + lz;
				BlockState[] col = new BlockState[Level1Layout.CORE_TOP_Y + 1 - BELOW];
				java.util.Arrays.fill(col, air);
				for (int y = BELOW; y <= 0; y++) col[y - BELOW] = floor;
				col[CEILING_Y - BELOW] = layout.lamp(x, z) ? lamp : ceiling;
				col[CEILING_Y + 1 - BELOW] = ceiling;
				boolean core = layout.inCore(x, z);

				switch (layout.column(x, z)) {
					case FLOOR -> col[FLOOR_Y - BELOW] = floor;
					case LINE -> col[FLOOR_Y - BELOW] = line;
					case WALL -> {
						col[FLOOR_Y - BELOW] = floor;
						col[2 - BELOW] = base;
						for (int y = 3; y < CEILING_Y; y++) col[y - BELOW] = wall;
						if (core) {
							// solid core: shaped like garage walls on both levels of the stairwell inside it
							col[Level1Layout.UPPER_FLOOR_Y + 1 - BELOW] = base;
							for (int y = Level1Layout.UPPER_FLOOR_Y + 2; y <= Level1Layout.CORE_TOP_Y; y++) col[y - BELOW] = wall;
						}
					}
					case EXIT -> {
						// windowless steel fire door; the leaf sits on the garage side of its block,
						// so the doorway can't be entered without opening the door
						Level1Layout.Region r = layout.regionAt(x, z);
						Direction into = dir(r.intoX, r.intoZ);
						BlockState door = ModBlocks.FIRE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, into);
						col[FLOOR_Y - BELOW] = floor;
						col[2 - BELOW] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
						col[3 - BELOW] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
						col[4 - BELOW] = ModBlocks.EXIT_SIGN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, into.getOpposite());
						for (int y = 5; y < CEILING_Y; y++) col[y - BELOW] = wall;
					}
					case ROOM -> {
						for (int y = CEILING_Y + 2; y <= Level1Layout.CORE_TOP_Y; y++) col[y - BELOW] = wall;
						stairwell(layout, x, z, col, floor, base, wall, litLamp);
					}
					case ARRIVAL_ROOM -> {
						// the white room players wake up in when they come from Level 0
						col[FLOOR_Y - BELOW] = ModBlocks.WHITE_ROOM_FLOOR.defaultBlockState();
						col[CEILING_Y - BELOW] = ModBlocks.WHITE_ROOM_LIGHT.defaultBlockState();
						for (int y = CEILING_Y + 2; y <= Level1Layout.CORE_TOP_Y; y++) col[y - BELOW] = wall;
					}
					case ARRIVAL_SHELL -> {
						Direction white = WhiteRoomShellBlock.direction(layout.arrivalPart(x, z));
						col[FLOOR_Y - BELOW] = floor;
						col[2 - BELOW] = ModBlocks.shell(WhiteRoomShellBlock.Style.GARAGE_BASE, white);
						for (int y = 3; y < CEILING_Y; y++) col[y - BELOW] = ModBlocks.shell(WhiteRoomShellBlock.Style.GARAGE_WALL, white);
						if (core) {
							col[Level1Layout.UPPER_FLOOR_Y + 1 - BELOW] = base;
							for (int y = Level1Layout.UPPER_FLOOR_Y + 2; y <= Level1Layout.CORE_TOP_Y; y++) col[y - BELOW] = wall;
						}
					}
					case ARRIVAL_DOOR -> {
						// a plain dark oak door (like Level 0's exits) from the white room into the garage; the leaf
						// sits on the garage side of its block
						int[] a = layout.arrivalDoor();
						Direction into = dir(a[2], a[3]);
						BlockState door = ModBlocks.EXIT_DOOR.defaultBlockState().setValue(DoorBlock.FACING, into);
						col[FLOOR_Y - BELOW] = floor;
						col[2 - BELOW] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
						col[3 - BELOW] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
						for (int y = 4; y < CEILING_Y; y++) col[y - BELOW] = ModBlocks.shell(WhiteRoomShellBlock.Style.GARAGE_WALL, into);
					}
				}
				for (int y = BELOW; y <= Level1Layout.CORE_TOP_Y; y++) {
					if (y >= 0) upper.setBlockState(lx, y, lz, col[y - BELOW], false);
					else lower.setBlockState(lx, y + 16, lz, col[y - BELOW], false);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	/** Lowest generated block (solid floor below the garage). */
	private static final int BELOW = -8;

	private static Direction dir(int dx, int dz) {
		return dx > 0 ? Direction.EAST : dx < 0 ? Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
	}

	/** One column of the stairwell behind the fire door (lights always on, brighter, silent). */
	private static void stairwell(Level1Layout layout, int x, int z, BlockState[] col, BlockState floor, BlockState base, BlockState wall, BlockState litLamp) {
		Level1Layout.Region r = layout.regionAt(x, z);
		int part = layout.stairPart(x, z);
		int upper = Level1Layout.UPPER_FLOOR_Y;
		int top = Level1Layout.UPPER_CEILING_Y;
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState ceiling = ModBlocks.GARAGE_CEILING.defaultBlockState();
		boolean lampHere = layout.stairLamp(x, z);
		if (part == Level1Layout.ST_LANDING) {
			col[FLOOR_Y - BELOW] = floor;
			if (lampHere) col[CEILING_Y - BELOW] = litLamp;
			col[CEILING_Y + 1 - BELOW] = wall; // seen from the stairs as they rise past the landing
		} else if (part >= Level1Layout.ST_STAIR) {
			int step = part - Level1Layout.ST_STAIR; // 1..5
			int y = FLOOR_Y + step;
			BlockState stair = ModBlocks.GARAGE_STAIRS.defaultBlockState()
					.setValue(StairBlock.FACING, dir(r.intoX, r.intoZ));
			for (int yy = FLOOR_Y; yy < y; yy++) col[yy - BELOW] = floor;
			col[y - BELOW] = stair;
			for (int yy = y + 1; yy < top; yy++) col[yy - BELOW] = air;
			col[top - BELOW] = lampHere ? litLamp : ceiling;
		} else if (part == Level1Layout.ST_BOTTOM) {
			// the upper area (the ST_BOTTOM name is from when the stairs went down)
			for (int y = FLOOR_Y; y <= upper; y++) col[y - BELOW] = floor;
			for (int y = upper + 1; y < top; y++) col[y - BELOW] = air;
			col[top - BELOW] = lampHere ? litLamp : ceiling;
		} else if (part == Level1Layout.ST_BOTTOM_DOOR) {
			// the way on: a fire door in the left wall of the upper area (opens once the lower door is locked)
			int rx = -r.intoZ, rz = r.intoX;
			BlockState door = ModBlocks.FIRE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, dir(-rx, -rz));
			col[FLOOR_Y - BELOW] = floor;
			col[2 - BELOW] = base;
			for (int y = 3; y < upper; y++) col[y - BELOW] = wall;
			col[upper - BELOW] = floor;
			col[upper + 1 - BELOW] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
			col[upper + 2 - BELOW] = door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
			for (int y = upper + 3; y <= Level1Layout.CORE_TOP_Y; y++) col[y - BELOW] = wall;
		}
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
		return -16;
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
