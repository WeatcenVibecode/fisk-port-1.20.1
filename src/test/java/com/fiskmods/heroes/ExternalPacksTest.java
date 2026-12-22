package com.fiskmods.heroes;

import com.fiskmods.heroes.pack.ExternalPacks;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExternalPacksTest {
    @AfterEach
    void forget() {
        ExternalPacks.setGameDir(null);
    }

    /** A zip wrapped in one folder, with 1.7.10 upper case names, is read, listed and laid over the mod's files. */
    @Test
    void readsAZippedPack(@TempDir(cleanup = org.junit.jupiter.api.io.CleanupMode.NEVER) Path game) throws IOException {
        Path folder = Files.createDirectories(game.resolve("fiskheroes"));
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(folder.resolve("pack.zip")))) {
            for (String[] file : new String[][]{
                    {"wrapped/heropack.json", "{\"name\":\"Test\",\"domain\":\"test\"}"},
                    {"wrapped/assets/test/data/heroes/Some_Hero.js", "function init(hero) {}"}}) {
                zip.putNextEntry(new ZipEntry(file[0]));
                zip.write(file[1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        ExternalPacks.setGameDir(game);

        assertEquals("Test", ExternalPacks.packs().get(0).name());
        try (InputStream in = ExternalPacks.open("assets/test/data/heroes/some_hero.js")) {
            assertEquals("function init(hero) {}", new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        var index = ExternalPacks.extendIndex(JsonParser.parseString("{\"heroes\":[\"a.js\"]}").getAsJsonObject());
        assertEquals("[\"a.js\",\"assets/test/data/heroes/some_hero.js\"]", index.get("heroes").toString());
    }
}
