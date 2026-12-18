package net.vit.jurassicreborn;

import com.google.gson.JsonParser;
import net.vit.jurassicreborn.common.items.genetics.StorageDiscModelData;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Set;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

class ReleaseContentTest {
    private static final String[] BLUEPRINTS = {
        "ouranosaurus", "iguanodon", "pleuroceras", "hadrosaurus",
        "alvarezsaurus", "crassigyrinus", "segisaurus"
    };

    private static ZipFile release() throws Exception {
        return new ZipFile(Path.of(System.getProperty("jurassic.releaseJar")).toFile());
    }

    @Test
    void bugFarmKeepsItsRecipeAndDropsWithoutObsoleteCrateData() throws Exception {
        try (var jar = release()) {
            for (String path : new String[] {
                    "recipe/bug_crate.json", "loot_table/blocks/bug_crate.json",
                    "advancement/recipes/building_blocks/bug_crate.json"}) {
                assertNull(jar.getEntry("data/jurassicreborn/" + path), path);
            }
            var recipeEntry = jar.getEntry("data/jurassicreborn/recipe/bug_farm.json");
            assertNotNull(recipeEntry);
            try (var reader = new InputStreamReader(jar.getInputStream(recipeEntry), StandardCharsets.UTF_8)) {
                var recipe = JsonParser.parseReader(reader).getAsJsonObject();
                assertEquals("jurassicreborn:bug_farm", recipe.getAsJsonObject("result").get("id").getAsString());
            }
            assertNotNull(jar.getEntry("data/jurassicreborn/loot_table/blocks/bug_farm.json"));
            assertNotNull(jar.getEntry("data/jurassicreborn/advancement/recipes/building_blocks/bug_farm.json"));
        }
    }

    @Test
    void allSevenMissingBlueprintsUseTheirOwnArtworkAtSixByFourBlocks() throws Exception {
        try (var jar = release()) {
            for (String name : BLUEPRINTS) {
                var entry = jar.getEntry("data/jurassicreborn/painting_variant/" + name + ".json");
                assertNotNull(entry, name);
                try (var reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                    var variant = JsonParser.parseReader(reader).getAsJsonObject();
                    assertEquals(6, variant.get("width").getAsInt(), name);
                    assertEquals(4, variant.get("height").getAsInt(), name);
                    assertEquals("jurassicreborn:" + name, variant.get("asset_id").getAsString());
                }
                assertNotNull(jar.getEntry("assets/jurassicreborn/textures/painting/" + name + ".png"), name);
            }
        }
    }

    @Test
    void newerSpeciesKeepTheirReleasedModelIds() {
        assertEquals("jurassicreborn:item/storage_disc/dinosaurs/hadrosaurus", StorageDiscModelData.getModelLocation(47).toString());
        assertEquals("jurassicreborn:item/storage_disc/dinosaurs/pleuroceras", StorageDiscModelData.getModelLocation(111).toString());
        assertEquals("jurassicreborn:item/storage_disc/dinosaurs/ouranosaurus", StorageDiscModelData.getModelLocation(112).toString());
    }

    private static byte[] digest(InputStream input, byte[] buffer) throws Exception {
        var hash = MessageDigest.getInstance("SHA-256");
        int count;
        while ((count = input.read(buffer)) != -1) hash.update(buffer, 0, count);
        return hash.digest();
    }

    @Test
    void unchangedReleaseClassesAndAssetsArePreserved() throws Exception {
        Set<String> changed = Set.of(
            "net/vit/jurassicreborn/common/items/genetics/StorageDiscModelData.class",
            "data/jurassicreborn/recipe/bug_crate.json",
            "data/jurassicreborn/loot_table/blocks/bug_crate.json",
            "data/jurassicreborn/advancement/recipes/building_blocks/bug_crate.json",
            "data/jurassicreborn/loot_table/structure/visitor_centre/cryonics.json",
            "META-INF/neoforge.mods.toml"
        );
        try (var original = new ZipFile(System.getProperty("jurassic.originalJar")); var fixed = release()) {
            byte[] buffer = new byte[65536];
            var entries = original.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (entry.isDirectory() || changed.contains(entry.getName())) continue;
                var counterpart = fixed.getEntry(entry.getName());
                assertNotNull(counterpart, entry.getName());
                try (var before = original.getInputStream(entry); var after = fixed.getInputStream(counterpart)) {
                    assertArrayEquals(digest(before, buffer), digest(after, buffer), entry.getName());
                }
            }
        }
    }
}
