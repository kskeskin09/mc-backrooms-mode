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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.phys.AABB;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.StationSignBlock;

/** Chunk generator for Level 4, the empty train station: turns {@link Level4Layout#cell} into blocks. */
public class Level4ChunkGenerator extends ChunkGenerator {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, BackroomsMod.id("level4"));

	public static final MapCodec<Level4ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(RegistryOps.retrieveGetter(Registries.BIOME))
					.apply(instance, instance.stable(Level4ChunkGenerator::new)));

	private static volatile BlockState[] palette;

	public Level4ChunkGenerator(HolderGetter<Biome> biomes) {
		super(new FixedBiomeSource(biomes.getOrThrow(BIOME)));
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/** A vanilla block by id, or the fallback if this version doesn't have it (names change between versions). */
	private static BlockState vanilla(String id, Block fallback) {
		Identifier key = Identifier.withDefaultNamespace(id);
		return BuiltInRegistries.BLOCK.containsKey(key) ? BuiltInRegistries.BLOCK.getValue(key).defaultBlockState() : fallback.defaultBlockState();
	}

	private static BlockState with(BlockState s, BooleanProperty p, boolean v) {
		return s.hasProperty(p) ? s.setValue(p, v) : s;
	}

	/** Panes / bars joined along an axis (the generator places them without neighbour updates). */
	private static BlockState joined(BlockState s, Direction.Axis axis) {
		boolean x = axis == Direction.Axis.X;
		s = with(s, BlockStateProperties.EAST, x);
		s = with(s, BlockStateProperties.WEST, x);
		s = with(s, BlockStateProperties.NORTH, !x);
		return with(s, BlockStateProperties.SOUTH, !x);
	}

	private static BlockState chain(Direction.Axis axis) {
		BlockState s = vanilla("iron_chain", Blocks.IRON_BARS);
		if (s.getBlock() == Blocks.IRON_BARS) s = vanilla("chain", Blocks.IRON_BARS);
		return s.hasProperty(BlockStateProperties.AXIS) ? s.setValue(BlockStateProperties.AXIS, axis) : joined(s, axis);
	}

	/** The anvil turned so its long top runs along the track (z). */
	private static BlockState rail() {
		BlockState east = Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST);
		AABB b = east.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
		return b.maxZ - b.minZ >= b.maxX - b.minX ? east : east.setValue(AnvilBlock.FACING, Direction.NORTH);
	}

	private static BlockState stair(Block block, Direction facing) {
		return block.defaultBlockState().setValue(StairBlock.FACING, facing);
	}

	private static BlockState door(Block block, Direction facing, boolean upper) {
		return block.defaultBlockState().setValue(DoorBlock.FACING, facing)
				.setValue(DoorBlock.HALF, upper ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
	}

	static BlockState[] palette() {
		BlockState[] p = palette;
		if (p != null) return p;
		p = new BlockState[128];
		BlockState air = Blocks.AIR.defaultBlockState();
		java.util.Arrays.fill(p, air);
		p['S'] = Blocks.STONE.defaultBlockState();
		p['W'] = vanilla("light_gray_concrete", Blocks.STONE);
		p['f'] = joined(vanilla("oxidized_copper_bars", Blocks.IRON_BARS), Direction.Axis.Z);
		p['g'] = Blocks.GRAVEL.defaultBlockState();
		p['d'] = Blocks.GRAVEL.defaultBlockState();
		p['A'] = rail();
		p['l'] = Blocks.DARK_OAK_SLAB.defaultBlockState();
		p['e'] = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
		p['P'] = Blocks.SMOOTH_STONE.defaultBlockState();
		p['Y'] = vanilla("yellow_concrete", Blocks.STONE);
		p['R'] = vanilla("smooth_quartz", Blocks.STONE);
		p['q'] = vanilla("smooth_quartz_slab", Blocks.SMOOTH_STONE_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP);
		p['s'] = vanilla("smooth_quartz_slab", Blocks.SMOOTH_STONE_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		p['B'] = vanilla("green_terracotta", Blocks.STONE);
		p['C'] = vanilla("green_terracotta", Blocks.STONE);
		p['L'] = ModBlocks.FLUORESCENT_LIGHT.defaultBlockState();
		p['>'] = stair(Blocks.SPRUCE_STAIRS, Direction.EAST);
		p['<'] = stair(Blocks.SPRUCE_STAIRS, Direction.WEST);
		p['N'] = ModBlocks.STATION_SIGN.defaultBlockState().setValue(StationSignBlock.RIGHT, false);
		p['n'] = ModBlocks.STATION_SIGN.defaultBlockState().setValue(StationSignBlock.RIGHT, true);
		p['K'] = ModBlocks.STATION_CLOCK.defaultBlockState();
		p['|'] = chain(Direction.Axis.Y);
		p['p'] = Blocks.DEEPSLATE_TILE_WALL.defaultBlockState();
		p['i'] = joined(Blocks.IRON_BARS.defaultBlockState(), Direction.Axis.X);
		p['w'] = chain(Direction.Axis.Z);
		p['J'] = Blocks.DEEPSLATE_TILE_WALL.defaultBlockState();
		p['j'] = Blocks.SEA_LANTERN.defaultBlockState();
		p['^'] = stair(Blocks.POLISHED_ANDESITE_STAIRS, Direction.SOUTH);   // the steps rise southwards
		p['#'] = Blocks.POLISHED_ANDESITE.defaultBlockState();
		p['v'] = stair(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.SOUTH);
		p['u'] = vanilla("light_gray_concrete", Blocks.STONE);
		p['r'] = joined(Blocks.GLASS_PANE.defaultBlockState(), Direction.Axis.Z);
		p['H'] = Blocks.POLISHED_ANDESITE.defaultBlockState();
		p['h'] = vanilla("light_gray_concrete", Blocks.STONE);
		p['T'] = vanilla("white_concrete", Blocks.STONE);
		p['O'] = vanilla("gray_concrete", Blocks.STONE);
		p['X'] = vanilla("light_gray_concrete", Blocks.STONE);
		p['M'] = ModBlocks.TICKET_GATE.defaultBlockState();
		// the gate flap: an open warped (blue) fence gate (Kerem)
		p['t'] = Blocks.WARPED_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.SOUTH).setValue(FenceGateBlock.OPEN, true);
		p['Q'] = joined(Blocks.GLASS_PANE.defaultBlockState(), Direction.Axis.X);
		p['Z'] = ModBlocks.ROLLER_SHUTTER.defaultBlockState();
		p['1'] = door(ModBlocks.STAFF_DOOR, Direction.SOUTH, false);
		p['2'] = door(ModBlocks.STAFF_DOOR, Direction.SOUTH, true);
		p['I'] = ModBlocks.WHITE_ROOM_LIGHT.defaultBlockState();
		// exit stairwell steps (the high side towards the step above)
		p['5'] = stair(Blocks.POLISHED_ANDESITE_STAIRS, Direction.NORTH);
		p['6'] = stair(Blocks.POLISHED_ANDESITE_STAIRS, Direction.EAST);
		p['7'] = stair(Blocks.POLISHED_ANDESITE_STAIRS, Direction.SOUTH);
		p['4'] = stair(Blocks.POLISHED_ANDESITE_STAIRS, Direction.WEST);
		p['k'] = ModBlocks.WHITE_ROOM_FLOOR.defaultBlockState();
		p['G'] = Blocks.GLASS.defaultBlockState();
		p['o'] = Blocks.DARK_OAK_PLANKS.defaultBlockState();
		// benches: spruce trapdoors on two armor stands sunk into the platform (spawnOriginalMobs)
		p['{'] = Blocks.AIR.defaultBlockState();
		p['}'] = Blocks.AIR.defaultBlockState();
		p['a'] = Blocks.SPRUCE_TRAPDOOR.defaultBlockState();
		// the channel under the platform edges (Kerem): steps facing the tracks, with rain water in them
		p['('] = stair(Blocks.STONE_STAIRS, Direction.EAST).setValue(StairBlock.WATERLOGGED, true);
		p[')'] = stair(Blocks.STONE_STAIRS, Direction.WEST).setValue(StairBlock.WATERLOGGED, true);
		// the keypad beside an exit door, on the wall facing into the overpass
		p['8'] = ModBlocks.KEYPAD.defaultBlockState().setValue(com.kskeskin.backrooms.block.KeypadBlock.FACING, Direction.NORTH);
		// exit doors face outwards; 'E'/'F' and 'U'/'V' are resolved per position (west or east end)
		palette = p;
		return p;
	}

	/** Block state for a cell (exit doors depend on which end of the overpass they are in). */
	public static BlockState stateAt(Level4Layout layout, int x, int y, int z) {
		char c = layout.cell(x, y, z);
		if (c == 'E' || c == 'F') {
			Direction out = x < Level4Layout.MAIN_W ? Direction.WEST : Direction.EAST;
			return door(ModBlocks.FIRE_DOOR, out, c == 'F');
		}
		// the door at the bottom of the stairwell leads on to the north
		if (c == 'U' || c == 'V') return door(ModBlocks.FIRE_DOOR, Direction.NORTH, c == 'V');
		// the code clock: its time depends on the overpass
		if (c == '9') return ModBlocks.CODE_CLOCK.defaultBlockState()
				.setValue(com.kskeskin.backrooms.block.CodeClockBlock.TIME, layout.clockTime(layout.clockHall(z)));
		return c < 128 ? palette()[c] : Blocks.AIR.defaultBlockState();
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		Level4Layout layout = LayoutHolder.level4();
		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = baseX + lx, z = baseZ + lz;
				for (int y = Level4Layout.MIN_Y; y < Level4Layout.HEIGHT; y++) {
					BlockState s = stateAt(layout, x, y, z);
					if (s.isAir()) continue;
					LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
					section.setBlockState(lx, y & 15, lz, s, false);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	/**
	 * Bench legs (Kerem, 2026-12-18): an armor stand under each end of a bench, sunk one block into the platform, the
	 * trapdoor seat on top. Marker stands (no hit box: no hitting, using or aiming at them), silent, invulnerable, no
	 * gravity; turned so the shoulder bar runs along the bench.
	 */
	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
		Level4Layout layout = LayoutHolder.level4();
		if (layout == null) return;
		int baseX = region.getCenter().getMinBlockX(), baseZ = region.getCenter().getMinBlockZ();
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = baseX + lx, z = baseZ + lz;
				char c = layout.cell(x, Level4Layout.PLATFORM_Y + 1, z);
				if (c != '{' && c != '}') continue;
				ArmorStand leg = new ArmorStand(region.getLevel(), x + 0.5, Level4Layout.PLATFORM_Y, z + 0.5);
				leg.snapTo(x + 0.5, Level4Layout.PLATFORM_Y, z + 0.5, 90.0F, 0.0F);
				leg.setYBodyRot(90.0F);
				leg.setYHeadRot(90.0F);
				((com.kskeskin.backrooms.mixin.ArmorStandAccessor) leg).backrooms$setMarker(true);
				leg.setNoBasePlate(true);
				leg.setSilent(true);
				leg.setInvulnerable(true);
				leg.setNoGravity(true);
				region.addFreshEntity(leg);
			}
		}
	}

	@Override
	public int getGenDepth() {
		return Level4Layout.HEIGHT - Level4Layout.MIN_Y;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}

	@Override
	public int getMinY() {
		return Level4Layout.MIN_Y;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types heightmapType, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		return Level4Layout.PLATFORM_Y + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		BlockState[] col = new BlockState[Level4Layout.HEIGHT - Level4Layout.MIN_Y];
		for (int y = 0; y < col.length; y++) col[y] = stateAt(LayoutHolder.level4(), x, y + Level4Layout.MIN_Y, z);
		return new NoiseColumn(Level4Layout.MIN_Y, col);
	}

	@Override
	public void addDebugScreenInfo(List<String> list, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext) {
		int[] h = LayoutHolder.level4().hallNear(blockPos.getZ());
		list.add("Backrooms Level 4 (seed " + LayoutHolder.level4().seed() + (h == null ? "" : ", overpass " + h[0]) + ")");
	}
}
