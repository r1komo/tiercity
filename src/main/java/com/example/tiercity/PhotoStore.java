package com.example.tiercity;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 사진 파일 저장소: 월드 폴더/tiercity_photos/<번호>.png. 번호는 16진수만. */
public final class PhotoStore {
    private PhotoStore() {}

    public static final int MAX_BYTES = 240_000;

    static boolean validId(String id) {
        return id != null && id.matches("[0-9a-f]{1,16}");
    }

    private static Path dir(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("tiercity_photos");
    }

    static boolean isPng(byte[] b) {
        return b.length > 8 && b.length <= MAX_BYTES && (b[0] & 255) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }

    static void save(MinecraftServer server, String id, byte[] png) throws IOException {
        Path d = dir(server);
        Files.createDirectories(d);
        Files.write(d.resolve(id + ".png"), png);
    }

    @Nullable
    static byte[] load(MinecraftServer server, String id) {
        if (!validId(id)) return null;
        Path f = dir(server).resolve(id + ".png");
        try {
            return Files.exists(f) ? Files.readAllBytes(f) : null;
        } catch (IOException e) {
            return null;
        }
    }
}
