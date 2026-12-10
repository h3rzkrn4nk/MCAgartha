package dev.agartha;

import dev.agartha.command.AgarthaCommands;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.crossing.AgarthaCrossing;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaCreativeTabs;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.world.AgarthaWorldgenFeatures;
import dev.agartha.world.WorldgenProfiler;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entrypoint. Mechanics only; content lives in data/agartha. */
@Mod(Agartha.MOD_ID)
public class Agartha {
    public static final String MOD_ID = "agartha";
    public static final Logger LOGGER = LoggerFactory.getLogger("Agartha");
    private static final ResourceKey<Level> AGARTHA_LEVEL = ResourceKey.create(
        Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(MOD_ID, "agartha"));

    public Agartha(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, AgarthaConfig.SERVER_SPEC);
        dev.agartha.registry.AgarthaFlora.register();
        modBus.addListener(dev.agartha.registry.AgarthaFlora::addEntityBlocks);
        AgarthaBlocks.BLOCKS.register(modBus);
        AgarthaBlocks.ITEMS.register(modBus);
        AgarthaItems.ITEMS.register(modBus);
        AgarthaItems.registerMaterials(modBus);
        dev.agartha.recipe.AgarthaRecipes.register(modBus);
        dev.agartha.registry.AgarthaMagic.register(modBus);
        dev.agartha.quest.QuestEvents.register(modBus);
        dev.agartha.registry.AgarthaEntities.register(modBus);
        dev.agartha.world.structure.AgarthaStructures.register(modBus);
        dev.agartha.npc.Dialogues.register();
        dev.agartha.npc.KeeperCamp.register();
        modBus.addListener(dev.agartha.vril.VrilRegistries::register);
        modBus.addListener(dev.agartha.npc.NpcRegistries::register);
        dev.agartha.vril.VrilEvents.register();
        dev.agartha.vril.Deeds.register();
        dev.agartha.vril.HollowSleep.register();
        dev.agartha.vril.Hindsight.register();
        dev.agartha.boss.DreamEncounterManager.register();
        AgarthaParticles.PARTICLES.register(modBus);
        AgarthaAttachments.ATTACHMENTS.register(modBus);
        AgarthaWorldgenFeatures.FEATURES.register(modBus);
        dev.agartha.world.DuskwoodFoliagePlacer.PLACERS.register(modBus);
        dev.agartha.world.AgarthaTreeTypes.TRUNKS.register(modBus);
        dev.agartha.world.AgarthaTreeTypes.DECORATORS.register(modBus);
        dev.agartha.world.AgarthaBiomeSource.SOURCES.register(modBus);
        dev.agartha.world.AgarthaPlacements.MODIFIERS.register(modBus);
        dev.agartha.world.ColumnCacheDensity.TYPES.register(modBus);
        AgarthaCreativeTabs.register(modBus);
        NeoForge.EVENT_BUS.addListener(AgarthaCommands::register);
        NeoForge.EVENT_BUS.addListener(dev.agartha.validation.SeedValidator::onServerStarted);
        NeoForge.EVENT_BUS.addListener(dev.agartha.validation.WorldgenBenchmark::onServerStarted);
        NeoForge.EVENT_BUS.addListener(Agartha::onGiantFernUse);
        NeoForge.EVENT_BUS.addListener(Agartha::onMonsterSpawn);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Agartha::onSleepFinished);
        NeoForge.EVENT_BUS.addListener(dev.agartha.registry.AgarthaFlora::strip);
        dev.agartha.effect.ToxicWater.register();
        dev.agartha.effect.HealingWater.register();
        NeoForge.EVENT_BUS.addListener(dev.agartha.world.LeylineParticles::onPlayerTick);
        dev.agartha.item.VaelWingAnvil.register();
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class,
            event -> WorldgenProfiler.onServerTickPre());
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            dev.agartha.validation.GeyserValidation.onTick(event);
            int pendingTasks = 0;
            int loadedChunks = 0;
            for (var level : event.getServer().getAllLevels()) {
                var chunkSource = level.getChunkSource();
                int levelPending = chunkSource.getPendingTasksCount();
                int levelLoaded = chunkSource.getLoadedChunksCount();
                pendingTasks += levelPending;
                loadedChunks += levelLoaded;
                WorldgenProfiler.recordLevelSnapshot(
                    level.dimension().location().toString(), levelPending, levelLoaded);
            }
            int serverMainPending = event.getServer().getPendingTasksCount();
            WorldgenProfiler.onServerTickPost(pendingTasks, loadedChunks, serverMainPending);
        });
        AgarthaCrossing.register(modBus);
    }

    /**
     * 1.21.1: Agartha reads the overworld clock through derived level data, which ignores
     * setDayTime, so sleeping through the night there never ended it: every later sleep was the
     * same night, with no new dream roll. On 26.1 the shared world clock advances instead.
     */
    private static void onSleepFinished(net.neoforged.neoforge.event.level.SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !level.dimension().location().equals(ResourceLocation.fromNamespaceAndPath(MOD_ID, "agartha"))) return;
        level.getServer().overworld().setDayTime(event.getNewTime());
    }

    private static void onMonsterSpawn(FinalizeSpawnEvent event) {
        EntityType<?> type = event.getEntity().getType();
        if (type.getCategory() != MobCategory.MONSTER
                || !event.getLevel().getLevel().dimension().equals(AGARTHA_LEVEL)
                || !EntityType.getKey(type).getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
            return;
        }

        switch (event.getSpawnType()) {
            case COMMAND, SPAWN_EGG, DISPENSER -> { }
            default -> event.setSpawnCancelled(true);
        }
    }

    private static void onGiantFernUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer)
                || event.getHand() != InteractionHand.MAIN_HAND
                || !event.getEntity().getItemInHand(event.getHand()).isEmpty()
                || !event.getEntity().level().getBlockState(event.getPos()).is(AgarthaBlocks.GIANT_FERN)) {
            return;
        }
        if (AgarthaBlocks.growGiantFern(event.getEntity().level(), event.getPos())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }
}
