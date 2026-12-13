package ru.bedwars.arena;

import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;

import java.util.Random;

/**
 * Пустой генератор чанков: предотвращает генерацию обычного мира вокруг летающих островов BedWars.
 */
public class VoidChunkGenerator extends ChunkGenerator {
    @Override
    public byte[] generate(World world, Random random, int x, int z) {
        return new byte[32768];
    }
}
