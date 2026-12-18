package net.vit.jurassicreborn;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.vit.jurassicreborn.common.items.genetics.StorageDiscModelData;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ContentResourcesTest {
    private static final Path RESOURCES = Path.of("src/main/resources");

    private static JsonObject readJson(Path path) throws IOException {
        try (var reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Test
    void everyRegisteredDiscModelResolvesToItsSpeciesArtwork() throws IOException {
        for (var entry : StorageDiscModelData.getModels().int2ObjectEntrySet()) {
            var location = entry.getValue();
            String category = entry.getIntKey() >= 1000 ? "plants" : "dinosaurs";
            assertEquals("jurassicreborn", location.getNamespace());
            assertTrue(location.getPath().startsWith("item/storage_disc/" + category + "/"), location::toString);
            Path model = RESOURCES.resolve("assets/jurassicreborn/models/" + location.getPath() + ".json");
            assertTrue(Files.isRegularFile(model), model::toString);
            var textures = readJson(model).getAsJsonObject("textures");
            for (var texture : textures.entrySet()) {
                var id = ResourceLocation.parse(texture.getValue().getAsString());
                String namespace = id.getNamespace();
                if (namespace.equals("jurassicreborn")) {
                    Path image = RESOURCES.resolve("assets/" + namespace + "/textures/" + id.getPath() + ".png");
                    assertTrue(Files.isRegularFile(image), image::toString);
                }
            }
        }
    }

    @Test
    void persistedModelIdsKeepTheirExistingMeanings() {
        assertEquals("jurassicreborn:item/storage_disc/dinosaurs/achillobator", StorageDiscModelData.getModelLocation(1).toString());
        assertEquals("jurassicreborn:item/storage_disc/dinosaurs/iguanodon", StorageDiscModelData.getModelLocation(51).toString());
        assertEquals("jurassicreborn:item/storage_disc/dinosaurs/segisaurus", StorageDiscModelData.getModelLocation(92).toString());
        assertEquals("jurassicreborn:item/storage_disc/plants/ajuginucula_smithii", StorageDiscModelData.getModelLocation(1001).toString());
        assertEquals(1043, StorageDiscModelData.resolvePlant(ResourceLocation.fromNamespaceAndPath("jurassicreborn", "small_cycad")));
        assertNull(StorageDiscModelData.getModelLocation(0));
    }

    @Test
    void cryonicsLootUsesDecodableDnaStorageData() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var table = readJson(RESOURCES.resolve("data/jurassicreborn/loot_table/structure/visitor_centre/cryonics.json"));
        for (var poolElement : table.getAsJsonArray("pools")) {
            var pool = poolElement.getAsJsonObject();
            var rolls = pool.getAsJsonObject("rolls");
            assertEquals(7, rolls.get("min").getAsInt());
            assertEquals(12, rolls.get("max").getAsInt());
            for (var entryElement : pool.getAsJsonArray("entries")) {
                var entry = entryElement.getAsJsonObject();
                String item = entry.get("name").getAsString();
                var function = entry.getAsJsonArray("functions").get(0).getAsJsonObject();
                var decoded = LootItemFunctions.TYPED_CODEC.parse(JsonOps.INSTANCE, function);
                assertTrue(decoded.result().isPresent(), () -> decoded.error().orElseThrow().message());
                // These unconditional data functions do not read the loot context.
                ItemStack result = decoded.result().orElseThrow().apply(new ItemStack(Items.PAPER), null);
                var customData = result.get(DataComponents.CUSTOM_DATA);
                assertNotNull(customData, item);
                CompoundTag dna = customData.copyTag().getCompound("DNA");
                assertEquals("DinoDNA", dna.getString("StorageId"), item);
                assertEquals(100, dna.getInt("DNAQuality"), item);
                assertEquals("ACGTACGTACGTACGTACGTACGTACGTAC", dna.getString("Genetics"), item);
                assertFalse(dna.getString("Dinosaur").isEmpty(), item);
                String species = dna.getString("Dinosaur").toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
                assertEquals("jurassicreborn:dna/dna_" + species, item);
            }
        }
    }
}
