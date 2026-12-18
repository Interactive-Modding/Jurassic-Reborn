package net.vit.jurassicreborn.releasetest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.vit.jurassicreborn.common.entities.Dinosaurs.Dinosaur;
import net.vit.jurassicreborn.common.genetics.DinoDNA;

import java.util.List;

/** Test-only mod. Run only in an isolated, disposable server world. */
@Mod("jurassic_content_tests")
public final class ReleaseServerChecks {
    private static final String[] BLUEPRINTS = {
        "ouranosaurus", "iguanodon", "pleuroceras", "hadrosaurus",
        "alvarezsaurus", "crassigyrinus", "segisaurus"
    };

    public ReleaseServerChecks() {
        NeoForge.EVENT_BUS.addListener(this::checkServer);
        if (FMLEnvironment.dist == Dist.CLIENT) ClientRenderChecks.install();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("jurassicreborn", path);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("JR_SERVER_CHECK_FAILED: " + message);
    }

    private void checkServer(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        require(level != null, "overworld did not load");
        BlockPos origin = level.getSharedSpawnPos().offset(8, 5, 8);
        checkFarmRecipe(server, level);
        checkFarmPlacementMenuAndDrops(level, origin);
        checkBlueprintPlacement(level, origin.offset(0, 0, 8));
        checkCryonicsLoot(server, level, origin);
        checkGunMod();
        System.out.println("JR_FULL_SERVER_CHECKS_OK tests=5 blueprints=7 loot_rolls=20");
        server.halt(false);
    }

    private static void checkFarmRecipe(MinecraftServer server, ServerLevel level) {
        var farm = BuiltInRegistries.ITEM.get(id("bug_farm"));
        require(farm instanceof BlockItem, "Bug Farm item is missing");
        require(!BuiltInRegistries.ITEM.containsKey(id("bug_crate")), "obsolete crate alias was registered");
        var holder = server.getRecipeManager().byKey(id("bug_farm")).orElseThrow();
        require(holder.value() instanceof CraftingRecipe, "Bug Farm recipe is not a crafting recipe");
        var recipe = (CraftingRecipe) holder.value();
        var input = CraftingInput.of(3, 3, List.of(
            new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_LEAVES), new ItemStack(Items.OAK_PLANKS),
            new ItemStack(Items.DIRT), new ItemStack(Items.CHEST), new ItemStack(Items.DIRT),
            new ItemStack(Items.OAK_PLANKS), new ItemStack(BuiltInRegistries.ITEM.get(id("crickets"))), new ItemStack(Items.OAK_PLANKS)));
        require(recipe.matches(input, level), "canonical Bug Farm ingredients do not match");
        require(recipe.assemble(input, level.registryAccess()).is(farm), "crafting did not produce Bug Farm");
        require(server.getRecipeManager().byKey(id("bug_crate")).isEmpty(), "obsolete crate recipe still loads");
        System.out.println("JR_SERVER_CHECK_OK farm_recipe");
    }

    private static void checkFarmPlacementMenuAndDrops(ServerLevel level, BlockPos floor) {
        var block = BuiltInRegistries.BLOCK.get(id("bug_farm"));
        var item = BuiltInRegistries.ITEM.get(id("bug_farm"));
        require(block.asItem() == item, "Bug Farm item is bound to another block");
        var player = FakePlayerFactory.getMinecraft(level);
        player.setPos(Vec3.atCenterOf(floor).add(0, 2, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        BlockPos placed = floor.above();
        level.setBlockAndUpdate(placed, Blocks.AIR.defaultBlockState());
        var hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        var result = item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        require(result.consumesAction(), "Bug Farm item could not be placed");
        require(level.getBlockState(placed).is(block), "placed block is not Bug Farm");
        var entity = level.getBlockEntity(placed);
        require(entity instanceof MenuProvider, "Bug Farm has no inventory menu");
        var menu = ((MenuProvider) entity).createMenu(1, player.getInventory(), player);
        require(menu != null, "Bug Farm menu did not open");
        var drops = Block.getDrops(level.getBlockState(placed), level, placed, entity, player, new ItemStack(Items.DIAMOND_PICKAXE));
        require(drops.stream().anyMatch(stack -> stack.is(item)), "Bug Farm loot does not drop its item");
        require(level.destroyBlock(placed, true, player), "placed Bug Farm could not be broken");
        require(level.getEntitiesOfClass(ItemEntity.class, new AABB(placed).inflate(2)).stream()
            .anyMatch(drop -> drop.getItem().is(item)), "breaking Bug Farm did not spawn its drop");
        System.out.println("JR_SERVER_CHECK_OK farm_placement_menu_drop");
    }

    private static void checkBlueprintPlacement(ServerLevel level, BlockPos anchor) {
        for (int x = -6; x <= 6; x++) {
            for (int y = -6; y <= 6; y++) {
                level.setBlockAndUpdate(anchor.offset(x, y, 1), Blocks.STONE.defaultBlockState());
            }
        }
        var variants = level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT);
        for (String name : BLUEPRINTS) {
            var key = ResourceKey.create(Registries.PAINTING_VARIANT, id(name));
            var variant = variants.getHolderOrThrow(key);
            require(variant.value().width() == 6 && variant.value().height() == 4, "wrong blueprint size: " + name);
            require(variant.value().assetId().equals(id(name)), "wrong blueprint artwork: " + name);
            var painting = new Painting(level, anchor, Direction.NORTH, variant);
            require(painting.survives(), "blueprint cannot hang on a valid wall: " + name);
            require(level.addFreshEntity(painting), "blueprint could not enter the world: " + name);
            require(painting.getVariant().is(key), "placed blueprint lost its variant: " + name);
            painting.discard();
        }
        System.out.println("JR_SERVER_CHECK_OK blueprint_placement count=7");
    }

    private static void checkCryonicsLoot(MinecraftServer server, ServerLevel level, BlockPos origin) {
        var key = ResourceKey.create(Registries.LOOT_TABLE, id("structure/visitor_centre/cryonics"));
        var table = server.reloadableRegistries().getLootTable(key);
        for (int roll = 0; roll < 20; roll++) {
            var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(origin))
                .create(LootContextParamSets.CHEST);
            var loot = table.getRandomItems(params);
            require(loot.size() >= 7 && loot.size() <= 12, "cryonics loot roll count is wrong");
            for (var stack : loot) {
                var custom = stack.get(DataComponents.CUSTOM_DATA);
                require(custom != null, "loot DNA has no custom data");
                var data = custom.copyTag().getCompound("DNA");
                require(data.getString("StorageId").equals("DinoDNA"), "loot DNA lacks its storage identifier");
                DinoDNA dna = DinoDNA.fromStack(stack);
                require(dna != null && dna.getDinosaur() != Dinosaur.EMPTY, "loot references an unknown dinosaur");
                require(dna.getDNAQuality() == 100 && dna.getGenetics().length() == 30, "loot DNA quality or genetics changed");
            }
        }
        System.out.println("JR_SERVER_CHECK_OK cryonics_loot rolls=20");
    }

    private static void checkGunMod() {
        var gun = ResourceLocation.fromNamespaceAndPath("tacz", "modern_kinetic_gun");
        require(BuiltInRegistries.ITEM.containsKey(gun), "TaCZ gun registration is missing");
        System.out.println("JR_SERVER_CHECK_OK tacz_coexistence");
    }
}
