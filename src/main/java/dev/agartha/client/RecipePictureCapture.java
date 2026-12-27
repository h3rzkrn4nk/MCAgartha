package dev.agartha.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.agartha.Agartha;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Opt-in pictures for the player wiki (-Dagartha.recipePictures=<dir>, started by
 *  dev/generators/generate_wiki.py --pictures): reads recipe ids from recipes.txt, lays each recipe out in a real
 *  crafting table, smithing table or furnace of a test world, waits for the game itself to make the result, and saves
 *  that part of the screen as <recipe>.png. Ends with a file named complete, or failed with the reason. */
final class RecipePictureCapture {
    private static final int SCALE = 4;
    private static final int FURNACE_TICKS = 300; // One item done, the second half way.
    private static final int TIMEOUT = 200;

    /** What to cut out of a container screen, in GUI pixels from its corner. */
    private record Crop(int x, int y, int width, int height) { }
    private static final Crop CRAFTING = new Crop(26, 3, 124, 69);
    private static final Crop SMITHING = new Crop(4, 3, 116, 69);
    private static final Crop FURNACE = new Crop(44, 3, 100, 69);

    private enum Stage { TITLE, JOINING, SMELTING, LAYING, WAITING, CAPTURING, DONE }

    private final Path out;
    private final List<String> recipes;
    private final List<String> furnaces = new ArrayList<>();
    private volatile Stage stage = Stage.TITLE;
    private volatile List<ItemStack> expected = List.of(); // The ingredients and the result, as the server has them.
    private volatile Crop crop = CRAFTING;
    private volatile String failure;
    private volatile long lit = Long.MAX_VALUE - FURNACE_TICKS;
    private BlockPos origin;
    private int next;
    private int ticks;
    private boolean ready;

    private RecipePictureCapture(Path out) throws IOException {
        this.out = out;
        recipes = Files.readAllLines(out.resolve("recipes.txt")).stream().filter(line -> !line.isBlank()).toList();
    }

    static void register() {
        String directory = System.getProperty("agartha.recipePictures", "");
        if (directory.isEmpty()) return;
        try {
            var capture = new RecipePictureCapture(Path.of(directory));
            NeoForge.EVENT_BUS.addListener(capture::tick);
            NeoForge.EVENT_BUS.addListener(capture::frame);
        } catch (IOException e) {
            throw new IllegalStateException("No recipes.txt in " + directory, e);
        }
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (stage == Stage.TITLE) {
            if (client.isGameLoadFinished()) ItemRenderCheck.skipOnboarding(client);
            if (!client.isGameLoadFinished() || !(client.screen instanceof TitleScreen)) return;
            stage = Stage.JOINING;
            client.options.pauseOnLostFocus = false;
            client.options.guiScale().set(SCALE);
            var settings = new LevelSettings("Recipe Pictures", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("recipe_pictures", settings, new WorldOptions(0, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), client.screen);
            return;
        }
        var server = client.getSingleplayerServer();
        if (stage == Stage.DONE || client.player == null || server == null) return;
        if (client.screen instanceof PauseScreen) client.setScreen(null);
        if (failure != null) {
            finish(client, "failed", failure);
            return;
        }
        ticks++;
        switch (stage) {
            case JOINING -> {
                if (ticks < 40) return;
                if (client.getWindow().getGuiScale() != SCALE) {
                    failure = "The window is too small for GUI scale " + SCALE;
                    return;
                }
                origin = client.player.blockPosition();
                go(Stage.SMELTING);
                onServer(client, server, this::loadFurnaces);
            }
            case SMELTING -> {
                // By the server's clock, which falls behind the client's on a busy machine.
                if (server.overworld().getGameTime() < lit + FURNACE_TICKS) return;
                // Stops every furnace with its arrow half way. Menus keep working in a frozen world.
                onServer(client, server, (level, player) -> level.getServer().tickRateManager().setFrozen(true));
                go(Stage.LAYING);
            }
            case LAYING -> {
                if (next == recipes.size()) {
                    finish(client, "complete", recipes.size() + " recipes");
                    return;
                }
                expected = List.of();
                ready = false;
                go(Stage.WAITING);
                onServer(client, server, this::lay);
            }
            case WAITING -> {
                // A few ticks after opening, everything on the screen has arrived with the result.
                if (shown(client)) ready = ticks >= 4 && !mouseInside(client);
                else if (ticks > TIMEOUT) failure = recipes.get(next) + ": the recipe did not reach the screen";
            }
            default -> { }
        }
    }

    private void go(Stage to) {
        stage = to;
        ticks = 0;
    }

    private void finish(Minecraft client, String file, String text) {
        go(Stage.DONE);
        try {
            Files.writeString(out.resolve(file), text + "\n");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        client.stop();
    }

    private interface Work { void run(ServerLevel level, ServerPlayer player); }

    private void onServer(Minecraft client, MinecraftServer server, Work work) {
        var id = client.player.getUUID();
        server.execute(() -> {
            try {
                var player = server.getPlayerList().getPlayer(id);
                work.run(player.serverLevel(), player);
            } catch (RuntimeException e) {
                Agartha.LOGGER.error("[RecipePictures]", e);
                failure = (next < recipes.size() ? recipes.get(next) + ": " : "") + e;
            }
        });
    }

    private Recipe<?> recipe(ServerLevel level, String id) {
        return level.getServer().getRecipeManager().byKey(ResourceLocation.parse(id))
                .orElseThrow(() -> new IllegalStateException("no such recipe")).value();
    }

    private static ItemStack one(Ingredient ingredient) {
        return ingredient.getItems()[0].copyWithCount(1);
    }

    /** 1.21.1 only tells whether an item fits a smithing slot. */
    private static ItemStack fitting(Predicate<ItemStack> slot) {
        return BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(slot).findFirst().orElse(ItemStack.EMPTY);
    }

    /** Each smelting recipe has a furnace of its own, so that all of them burn at the same time. */
    private BlockPos furnace(String id) {
        int index = furnaces.indexOf(id);
        return origin.offset(index % 5 - 2, index / 5, 2);
    }

    private void loadFurnaces(ServerLevel level, ServerPlayer player) {
        for (String id : recipes) if (recipe(level, id) instanceof SmeltingRecipe) furnaces.add(id);
        for (String id : furnaces) {
            var at = furnace(id);
            level.setBlock(at, Blocks.FURNACE.defaultBlockState(), Block.UPDATE_ALL);
            var furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(at);
            furnace.setItem(0, one(((SmeltingRecipe) recipe(level, id)).getIngredients().getFirst()).copyWithCount(2));
            furnace.setItem(1, new ItemStack(Items.COAL, 2));
        }
        level.setBlock(origin.offset(1, 0, -2), Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(origin.offset(-1, 0, -2), Blocks.SMITHING_TABLE.defaultBlockState(), Block.UPDATE_ALL);
        lit = level.getGameTime();
    }

    private void lay(ServerLevel level, ServerPlayer player) {
        player.closeContainer();
        player.getInventory().clearContent();
        var recipe = recipe(level, recipes.get(next));
        switch (recipe) {
            case CraftingRecipe crafting -> {
                open(level, player, origin.offset(1, 0, -2), CRAFTING);
                place(player, 1, grid(crafting));
                result(player, 0, 10);
            }
            case SmithingRecipe smithing -> {
                open(level, player, origin.offset(-1, 0, -2), SMITHING);
                place(player, 0, List.of(fitting(smithing::isTemplateIngredient), fitting(smithing::isBaseIngredient),
                        fitting(smithing::isAdditionIngredient)));
                result(player, 3, 4);
            }
            case SmeltingRecipe smelting -> {
                open(level, player, furnace(recipes.get(next)), FURNACE);
                result(player, 2, 3);
            }
            default -> throw new IllegalStateException("no picture for a " + recipe.getType());
        }
    }

    private void open(ServerLevel level, ServerPlayer player, BlockPos at, Crop part) {
        crop = part;
        player.openMenu(level.getBlockState(at).getMenuProvider(level, at));
    }

    private static void place(ServerPlayer player, int first, List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) player.containerMenu.getSlot(first + i).set(stacks.get(i));
    }

    /** The nine slots of the grid: a shape in its place, narrow ones in the middle column; loose items in a block. */
    private static List<ItemStack> grid(CraftingRecipe recipe) {
        var slots = new ArrayList<>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
        if (recipe instanceof ShapedRecipe shaped) {
            int left = shaped.getWidth() == 1 ? 1 : 0;
            int top = shaped.getHeight() == 1 ? 1 : 0;
            for (int i = 0; i < shaped.getIngredients().size(); i++) {
                var ingredient = shaped.getIngredients().get(i);
                int slot = (top + i / shaped.getWidth()) * 3 + left + i % shaped.getWidth();
                if (!ingredient.isEmpty()) slots.set(slot, one(ingredient));
            }
            return slots;
        }
        var loose = recipe.getIngredients().stream().filter(i -> !i.isEmpty()).map(RecipePictureCapture::one).toList();
        int width = loose.size() == 4 ? 2 : 3;
        for (int i = 0; i < loose.size(); i++) slots.set(i / width * 3 + i % width, loose.get(i));
        return slots;
    }

    /** Remembers what is in the menu's own slots, the first ones, once the game has made something. */
    private void result(ServerPlayer player, int slot, int count) {
        ItemStack made = player.containerMenu.getSlot(slot).getItem();
        if (made.isEmpty()) throw new IllegalStateException("the game made nothing");
        Agartha.LOGGER.info("[RecipePictures] {} makes {}", recipes.get(next), made);
        expected = player.containerMenu.slots.subList(0, count).stream().map(s -> s.getItem().copy()).toList();
    }

    /** Whether everything has arrived: a result is sent ahead of the slots, and a furnace's arrow after them. */
    private boolean shown(Minecraft client) {
        if (expected.isEmpty() || !(client.screen instanceof AbstractContainerScreen<?> screen)
                || screen.getMenu().slots.size() < expected.size()) return false;
        for (int i = 0; i < expected.size(); i++)
            if (!ItemStack.matches(screen.getMenu().getSlot(i).getItem(), expected.get(i))) return false;
        return !(screen.getMenu() instanceof AbstractFurnaceMenu furnace) || furnace.isLit() && furnace.getBurnProgress() > 0;
    }

    /** The pointer over the picture would highlight a slot and show a tooltip. */
    private boolean mouseInside(Minecraft client) {
        if (!(client.screen instanceof AbstractContainerScreen<?> screen)) return true;
        double x = client.mouseHandler.xpos() * client.getWindow().getGuiScaledWidth() / client.getWindow().getScreenWidth() - screen.getGuiLeft();
        double y = client.mouseHandler.ypos() * client.getWindow().getGuiScaledHeight() / client.getWindow().getScreenHeight() - screen.getGuiTop();
        return x > 0 && x < 176 && y > 0 && y < crop.y + crop.height + 4;
    }

    private void frame(RenderFrameEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (!ready || stage != Stage.WAITING || !shown(client)) return;
        ready = false;
        var screen = (AbstractContainerScreen<?>) client.screen;
        int left = (screen.getGuiLeft() + crop.x) * SCALE;
        int top = (screen.getGuiTop() + crop.y) * SCALE;
        String id = recipes.get(next);
        go(Stage.CAPTURING);
        try (var image = Screenshot.takeScreenshot(client.getMainRenderTarget());
                var part = new NativeImage(crop.width * SCALE, crop.height * SCALE, false)) {
            image.copyRect(part, left, top, 0, 0, part.getWidth(), part.getHeight(), false, false);
            part.writeToFile(out.resolve(ResourceLocation.parse(id).getPath() + ".png"));
        } catch (IOException e) {
            failure = id + ": " + e;
        }
        next++;
        go(Stage.LAYING);
    }
}
