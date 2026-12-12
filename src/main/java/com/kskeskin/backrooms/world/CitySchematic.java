package com.kskeskin.backrooms.world;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * The Level 2 city: a Sponge schematic (v2/v3, e.g. saved by WorldEdit or Axiom) bundled in the mod at
 * {@code /backrooms/level2/city.schem}. Read once, on first use. Only vanilla blocks are expected; anything
 * unknown becomes air (and is logged).
 * <p>
 * The exit candidates (apartment doors with the apartment behind them) come from {@code exits.txt}, made by
 * {@code tools/make_level2_exits.py}.
 */
public final class CitySchematic {
	public final int width;
	public final int height;
	public final int length;
	private final BlockState[] palette;
	/** index = x + z * width + y * width * length */
	private final short[] blocks;
	public final List<Exit> exits;

	/** An apartment door that can be the exit; schematic coordinates. {@code cells}: the apartment's floor columns. */
	public record Exit(int y, int x, int z, int intoX, int intoZ, boolean hingeRight, Set<Long> cells) {
		public boolean contains(int lx, int lz) {
			return cells.contains(key(lx, lz));
		}
	}

	public static long key(int x, int z) {
		return ((long) x << 32) | (z & 0xffffffffL);
	}

	private static volatile CitySchematic instance;

	public static CitySchematic get() {
		CitySchematic c = instance;
		if (c == null) {
			synchronized (CitySchematic.class) {
				c = instance;
				if (c == null) instance = c = load();
			}
		}
		return c;
	}

	private CitySchematic(int width, int height, int length, BlockState[] palette, short[] blocks, List<Exit> exits) {
		this.width = width;
		this.height = height;
		this.length = length;
		this.palette = palette;
		this.blocks = blocks;
		this.exits = exits;
	}

	public BlockState get(int x, int y, int z) {
		return palette[blocks[x + z * width + y * width * length]];
	}

	public boolean isAir(int x, int y, int z) {
		return get(x, y, z).isAir();
	}

	private static CitySchematic load() {
		long start = System.currentTimeMillis();
		try (InputStream in = CitySchematic.class.getResourceAsStream("/backrooms/level2/city.schem")) {
			if (in == null) throw new IllegalStateException("city.schem missing from the mod jar");
			CompoundTag root = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
			// Sponge v3 wraps everything in "Schematic" and keeps the blocks in "Blocks"
			CompoundTag s = root.getCompound("Schematic").orElse(root);
			CompoundTag blockTag = s.getCompound("Blocks").orElse(s);
			int width = s.getShortOr("Width", (short) 0) & 0xffff;
			int height = s.getShortOr("Height", (short) 0) & 0xffff;
			int length = s.getShortOr("Length", (short) 0) & 0xffff;
			CompoundTag pal = blockTag.getCompound("Palette").orElseThrow();
			int max = 0;
			for (String k : pal.keySet()) max = Math.max(max, pal.getIntOr(k, 0));
			BlockState[] palette = new BlockState[max + 1];
			java.util.Arrays.fill(palette, Blocks.AIR.defaultBlockState());
			int unknown = 0;
			for (String k : pal.keySet()) {
				BlockState st = parse(k);
				if (st == null) {
					unknown++;
					BackroomsMod.LOGGER.warn("Level 2 city: unknown block {}, using air", k);
					st = Blocks.AIR.defaultBlockState();
				}
				palette[pal.getIntOr(k, 0)] = st;
			}
			byte[] data = blockTag.getByteArray(s == blockTag ? "BlockData" : "Data").orElseThrow();
			short[] blocks = new short[width * height * length];
			int i = 0, p = 0;
			while (p < data.length && i < blocks.length) {
				int v = 0, shift = 0, b;
				do {
					b = data[p++];
					v |= (b & 0x7f) << shift;
					shift += 7;
				} while ((b & 0x80) != 0);
				blocks[i++] = (short) v;
			}
			List<Exit> exits = loadExits();
			BackroomsMod.LOGGER.info("Level 2 city loaded: {}x{}x{}, {} block states ({} unknown), {} exit candidates, {} ms",
					width, height, length, palette.length, unknown, exits.size(), System.currentTimeMillis() - start);
			return new CitySchematic(width, height, length, palette, blocks, exits);
		} catch (Exception e) {
			throw new IllegalStateException("Could not load the Level 2 city schematic", e);
		}
	}

	private static List<Exit> loadExits() throws java.io.IOException {
		List<Exit> list = new ArrayList<>();
		try (InputStream in = CitySchematic.class.getResourceAsStream("/backrooms/level2/exits.txt")) {
			if (in == null) return list;
			BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String line;
			while ((line = r.readLine()) != null) {
				String[] f = line.trim().split(" ");
				if (f.length < 6) continue;
				int ix = 0, iz = 0;
				switch (f[3]) {
					case "north" -> iz = -1;
					case "south" -> iz = 1;
					case "east" -> ix = 1;
					default -> ix = -1;
				}
				Set<Long> cells = new HashSet<>();
				for (int k = 5; k < f.length; k++) {
					int c = f[k].indexOf(',');
					cells.add(key(Integer.parseInt(f[k].substring(0, c)), Integer.parseInt(f[k].substring(c + 1))));
				}
				list.add(new Exit(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2]), ix, iz, f[4].equals("right"), cells));
			}
		}
		return list;
	}

	/** "minecraft:oak_door[facing=east,half=lower]" -> block state, or null if the block is unknown. */
	static BlockState parse(String s) {
		int bracket = s.indexOf('[');
		String name = bracket < 0 ? s : s.substring(0, bracket);
		Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(Identifier.parse(name));
		if (block.isEmpty()) return null;
		BlockState state = block.get().defaultBlockState();
		if (bracket >= 0 && s.endsWith("]")) {
			for (String kv : s.substring(bracket + 1, s.length() - 1).split(",")) {
				int eq = kv.indexOf('=');
				if (eq < 0) continue;
				Property<?> prop = block.get().getStateDefinition().getProperty(kv.substring(0, eq));
				if (prop != null) state = with(state, prop, kv.substring(eq + 1));
			}
		}
		return state;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> prop, String value) {
		return prop.getValue(value).map(v -> state.setValue(prop, v)).orElse(state);
	}
}
