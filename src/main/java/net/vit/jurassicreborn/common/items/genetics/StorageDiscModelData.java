package net.vit.jurassicreborn.common.items.genetics;

import it.unimi.dsi.fastutil.ints.Int2ObjectArrayMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.resources.ResourceLocation;
import net.vit.jurassicreborn.common.entities.Dinosaurs.Dinosaur;

import java.util.Locale;

public final class StorageDiscModelData {
    private static final String NAMESPACE = "jurassicreborn";
    // IDs >= this value are plants; lower IDs are dinosaurs.
    private static final int FIRST_PLANT_ID = 1000;
    private static final Object2IntMap<String> MODEL_IDS = new Object2IntArrayMap<>();
    private static final Int2ObjectMap<ResourceLocation> MODELS = new Int2ObjectArrayMap<>();

    static {
        // MODEL IDS – keyed just by name (no "item/overlay/")
        MODEL_IDS.put("achillobator", 1);
        MODEL_IDS.put("alligator_gar", 2);
        MODEL_IDS.put("allosaurus", 3);
        MODEL_IDS.put("alvarezsaurus", 4);
        MODEL_IDS.put("ankylodocus", 5);
        MODEL_IDS.put("ankylosaurus", 6);
        MODEL_IDS.put("apatosaurus", 7);
        MODEL_IDS.put("arsinoitherium", 8);
        MODEL_IDS.put("asteroceras", 9);
        MODEL_IDS.put("baryonyx", 10);
        MODEL_IDS.put("beelzebufo", 11);
        MODEL_IDS.put("blue", 12);
        MODEL_IDS.put("brachiosaurus", 13);
        MODEL_IDS.put("calymene", 14);
        MODEL_IDS.put("camarasaurus", 15);
        MODEL_IDS.put("cameroceras", 16);
        MODEL_IDS.put("carcharodontosaurus", 17);
        MODEL_IDS.put("carnotaurus", 18);
        MODEL_IDS.put("cearadactylus", 19);
        MODEL_IDS.put("ceratosaurus", 20);
        MODEL_IDS.put("charlie", 21);
        MODEL_IDS.put("chasmosaurus", 22);
        MODEL_IDS.put("chilesaurus", 23);
        MODEL_IDS.put("coelacanth", 24);
        MODEL_IDS.put("coelurus", 25);
        MODEL_IDS.put("compsognathus", 26);
        MODEL_IDS.put("corythosaurus", 27);
        MODEL_IDS.put("crassigyrinus", 28);
        MODEL_IDS.put("deinosuchus", 29);
        MODEL_IDS.put("deinotherium", 30);
        MODEL_IDS.put("delta", 31);
        MODEL_IDS.put("dilophosaurus", 32);
        MODEL_IDS.put("dimetrodon", 33);
        MODEL_IDS.put("dimorphodon", 34);
        MODEL_IDS.put("diplocaulus", 35);
        MODEL_IDS.put("diplodocus", 36);
        MODEL_IDS.put("dodo", 37);
        MODEL_IDS.put("dreadnoughtus", 38);
        MODEL_IDS.put("dunkleosteus", 39);
        MODEL_IDS.put("echo", 40);
        MODEL_IDS.put("edmontosaurus", 41);
        MODEL_IDS.put("elasmotherium", 42);
        MODEL_IDS.put("endoceras", 43);
        MODEL_IDS.put("gallimimus", 44);
        MODEL_IDS.put("giganotosaurus", 45);
        MODEL_IDS.put("guanlong", 46);
        MODEL_IDS.put("herrerasaurus", 48);
        MODEL_IDS.put("hyaenodon", 49);
        MODEL_IDS.put("hypsilophodon", 50);
        MODEL_IDS.put("iguanodon", 51);
        MODEL_IDS.put("indominus", 52);
        MODEL_IDS.put("indoraptor", 53);
        MODEL_IDS.put("kairuku", 54);
        MODEL_IDS.put("lambeosaurus", 55);
        MODEL_IDS.put("leaellynasaura", 56);
        MODEL_IDS.put("leptictidium", 57);
        MODEL_IDS.put("livyatan", 58);
        MODEL_IDS.put("ludodactylus", 59);
        MODEL_IDS.put("maiasaura", 60);
        MODEL_IDS.put("majungasaurus", 61);
        MODEL_IDS.put("mamenchisaurus", 62);
        MODEL_IDS.put("mammoth", 63);
        MODEL_IDS.put("mawsonia", 64);
        MODEL_IDS.put("megalodon", 65);
        MODEL_IDS.put("megapiranha", 66);
        MODEL_IDS.put("megatherium", 67);
        MODEL_IDS.put("metriacanthosaurus", 68);
        MODEL_IDS.put("microceratus", 69);
        MODEL_IDS.put("microraptor", 70);
        MODEL_IDS.put("moganopterus", 71);
        MODEL_IDS.put("mosasaurus", 72);
        MODEL_IDS.put("mussaurus", 73);
        MODEL_IDS.put("nigersaurus", 74);
        MODEL_IDS.put("ornithomimus", 75);
        MODEL_IDS.put("orthoceras", 76);
        MODEL_IDS.put("othnielia", 77);
        MODEL_IDS.put("oviraptor", 78);
        MODEL_IDS.put("pachycephalosaurus", 79);
        MODEL_IDS.put("paraceratherium", 80);
        MODEL_IDS.put("parapuzosia", 81);
        MODEL_IDS.put("parasaurolophus", 82);
        MODEL_IDS.put("patagotitan", 83);
        MODEL_IDS.put("perisphinctes", 84);
        MODEL_IDS.put("postosuchus", 85);
        MODEL_IDS.put("proceratosaurus", 86);
        MODEL_IDS.put("protoceratops", 87);
        MODEL_IDS.put("pteranodon", 88);
        MODEL_IDS.put("quetzalcoatlus", 89);
        MODEL_IDS.put("raphusrex", 90);
        MODEL_IDS.put("rugops", 91);
        MODEL_IDS.put("segisaurus", 92);
        MODEL_IDS.put("sinoceratops", 93);
        MODEL_IDS.put("smilodon", 94);
        MODEL_IDS.put("spinoraptor", 95);
        MODEL_IDS.put("spinosaurus", 96);
        MODEL_IDS.put("stegosaurus", 97);
        MODEL_IDS.put("styracosaurus", 98);
        MODEL_IDS.put("suchomimus", 99);
        MODEL_IDS.put("therizinosaurus", 100);
        MODEL_IDS.put("titanis", 101);
        MODEL_IDS.put("titanites", 102);
        MODEL_IDS.put("triceratops", 103);
        MODEL_IDS.put("troodon", 104);
        MODEL_IDS.put("tropeognathus", 105);
        MODEL_IDS.put("tylosaurus", 106);
        MODEL_IDS.put("tyrannosaurus", 107);
        MODEL_IDS.put("vectipelta", 108);
        MODEL_IDS.put("velociraptor", 109);
        MODEL_IDS.put("zhenyuanopterus", 110);

        // PLANTS
        MODEL_IDS.put("ajuginucula_smithii", 1001);
        MODEL_IDS.put("araucaria", 1002);
        MODEL_IDS.put("aulopora", 1003);
        MODEL_IDS.put("bennettitalean", 1004);
        MODEL_IDS.put("bennettitalean_cycadeoidea", 1005);
        MODEL_IDS.put("bristle_fern", 1006);
        MODEL_IDS.put("calamites", 1007);
        MODEL_IDS.put("cinnamon_fern", 1008);
        MODEL_IDS.put("cladochonus", 1009);
        MODEL_IDS.put("cry_pansy", 1010);
        MODEL_IDS.put("cycad", 1011);
        MODEL_IDS.put("cycad_zamites", 1012);
        MODEL_IDS.put("dicksonia", 1013);
        MODEL_IDS.put("dicroidium_zuberi", 1014);
        MODEL_IDS.put("dictyophyllum", 1015);
        MODEL_IDS.put("enallhelia", 1016);
        MODEL_IDS.put("encephalartos", 1017);
        MODEL_IDS.put("ginkgo", 1018);
        MODEL_IDS.put("graminidites_bambusoides", 1019);
        MODEL_IDS.put("hippurites_radiosus", 1020);
        MODEL_IDS.put("ladinia_simplex", 1021);
        MODEL_IDS.put("largestipule_leather_root", 1022);
        MODEL_IDS.put("liriodendrites", 1023);
        MODEL_IDS.put("lithostrotion", 1024);
        MODEL_IDS.put("magnolia", 1025);
        MODEL_IDS.put("orontium_mackii", 1026);
        MODEL_IDS.put("phoenix", 1027);
        MODEL_IDS.put("psaronius", 1028);
        MODEL_IDS.put("raphaelia", 1029);
        MODEL_IDS.put("rhacophyton", 1030);
        MODEL_IDS.put("rhamnus_salicifolius", 1031);
        MODEL_IDS.put("scaly_tree_fern", 1032);
        MODEL_IDS.put("serenna_veriformans", 1033);
        MODEL_IDS.put("small_chain_fern", 1034);
        MODEL_IDS.put("small_fern", 1035);
        MODEL_IDS.put("small_royal_fern", 1036);
        MODEL_IDS.put("stylophyllopsis", 1037);
        MODEL_IDS.put("tempskya", 1038);
        MODEL_IDS.put("umaltolepis", 1039);
        MODEL_IDS.put("wild_onion", 1040);
        MODEL_IDS.put("wild_potato", 1041);
        MODEL_IDS.put("woolly_stalked_begonia", 1042);
        MODEL_IDS.put("small_cycad", 1043);

        for (Object2IntMap.Entry<String> entry : MODEL_IDS.object2IntEntrySet()) {
            int id = entry.getIntValue();
            MODELS.put(id, modelLocation(id, entry.getKey()));
        }
    }

    private StorageDiscModelData() {}

    public static int resolveDinosaur(Dinosaur dinosaur) {
        if (dinosaur == null || dinosaur == Dinosaur.EMPTY) {
            return 0;
        }
        String formatted = normalize(dinosaur.getFormattedName());
        if (formatted != null) {
            int id = MODEL_IDS.getInt(formatted);
            if (id != 0) return id;
        }
        String name = normalize(dinosaur.getName());
        if (name != null) {
            return MODEL_IDS.getInt(name);
        }
        return 0;
    }

    public static int resolvePlant(ResourceLocation plantId) {
        if (plantId == null) return 0;
        String key = normalize(plantId.getPath());
        return key == null ? 0 : MODEL_IDS.getInt(key);
    }

    // Resolves to assets/jurassicreborn/models/item/storage_disc/<dinosaurs|plants>/<name>.json
    private static ResourceLocation modelLocation(int modelId, String name) {
        String category = modelId >= FIRST_PLANT_ID ? "plants" : "dinosaurs";
        return ResourceLocation.fromNamespaceAndPath(NAMESPACE, "item/storage_disc/" + category + "/" + name);
    }

    private static String normalize(String value) {
        if (value == null || value.isEmpty()) return null;
        return value.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    public static ResourceLocation getModelLocation(int modelId) {
        return MODELS.get(modelId);
    }

    public static Int2ObjectMap<ResourceLocation> getModels() {
        return MODELS;
    }
}
