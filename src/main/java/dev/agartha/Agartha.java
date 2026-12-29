package dev.agartha;

import dev.agartha.command.AgarthaCommands;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.crossing.AgarthaCrossing;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaCreativeTabs;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.registry.AgarthaSounds;
import dev.agartha.world.AgarthaWorldgenFeatures;
import dev.agartha.world.WorldgenProfiler;
import dev.agartha.world.structure.HollowedWarrenStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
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
    public static final ResourceKey<Level> AGARTHA_LEVEL = ResourceKey.create(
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
        AgarthaSounds.register(modBus);
        dev.agartha.item.VaelSet.register();
        dev.agartha.registry.AgarthaMagic.register(modBus);
        NeoForge.EVENT_BUS.addListener(dev.agartha.world.structure.MillWheel::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(dev.agartha.world.structure.MillWheel::onServerTick);
        dev.agartha.quest.QuestEvents.register(modBus);
        dev.agartha.quest.AdventureEvents.register();
        dev.agartha.quest.Quests.register();
        dev.agartha.quest.Endings.register();
        dev.agartha.quest.SunStages.register();
        dev.agartha.entity.SkyLife.register();
        dev.agartha.world.structure.CastleShade.register();
        dev.agartha.world.puzzle.PuzzleDoors.register();
        dev.agartha.world.puzzle.SunTempleTrial.register();
        dev.agartha.boss.HeartOfTheSun.register();
        dev.agartha.entity.WhaleDeckPhysics.register();
        dev.agartha.entity.WhalePlots.register();
        dev.agartha.boss.WorldBosses.register();
        dev.agartha.item.ExecutionerHands.register();
        dev.agartha.boss.HollowThrone.register();
        dev.agartha.boss.SkyCastle.register();
        dev.agartha.world.structure.AtlantisCity.register();
        dev.agartha.quest.SunLens.register();
        dev.agartha.registry.AgarthaEntities.register(modBus);
        dev.agartha.registry.AgarthaDinosaurs.register(modBus);
        dev.agartha.registry.AgarthaWildlife.register(modBus);
        dev.agartha.registry.AgarthaFoods.init();
        dev.agartha.registry.AgarthaWilds.register(modBus);
        dev.agartha.registry.AgarthaMills.register(modBus);
        dev.agartha.registry.AgarthaSeafaring.register(modBus);
        dev.agartha.quest.FieldGuide.register();
        dev.agartha.world.structure.AgarthaStructures.register(modBus);
        dev.agartha.npc.Dialogues.register();
        dev.agartha.npc.KeeperCamp.register();
        dev.agartha.npc.NpcSpawner.register();
        dev.agartha.npc.OverworldTraders.register();
        dev.agartha.world.LargerCreatures.register();
        modBus.addListener(dev.agartha.vril.VrilRegistries::register);
        modBus.addListener(dev.agartha.npc.NpcRegistries::register);
        dev.agartha.vril.VrilEvents.register();
        dev.agartha.vril.FocusEvents.register();
        dev.agartha.vril.Deeds.register();
        dev.agartha.vril.HollowSleep.register();
        dev.agartha.vril.Hindsight.register();
        dev.agartha.boss.DreamEncounterManager.register();
        dev.agartha.boss.RelicEffects.register();
        AgarthaParticles.PARTICLES.register(modBus);
        AgarthaAttachments.ATTACHMENTS.register(modBus);
        dev.agartha.climbing.Climbing.register();
        dev.agartha.climbing.ClimbingTrades.register();
        dev.agartha.crossing.NetherLinks.register();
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
        NeoForge.EVENT_BUS.addListener(dev.agartha.world.structure.ArchiveLift::onUse);
        NeoForge.EVENT_BUS.addListener(dev.agartha.world.structure.ArchiveBookcase::onUse);
        NeoForge.EVENT_BUS.addListener(Agartha::onMonsterSpawn);
        NeoForge.EVENT_BUS.addListener(Agartha::onGeneratedMonsterJoin);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Agartha::onSleepFinished);
        NeoForge.EVENT_BUS.addListener(dev.agartha.entity.dinosaur.KeepDistanceGoal::onJoin);
        NeoForge.EVENT_BUS.addListener(dev.agartha.registry.AgarthaFlora::strip);
        dev.agartha.effect.ToxicWater.register();
        dev.agartha.effect.HealingWater.register();
        dev.agartha.world.weather.WeatherEffects.register();
        dev.agartha.world.weather.VolcanoEruptions.register();
        NeoForge.EVENT_BUS.addListener(dev.agartha.world.LeylineParticles::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(dev.agartha.world.structure.MegastructureFatigue::onPlayerTick);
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

    private static final String PENDING_MONSTER_CAP = "agartha:pending_monster_cap";

    private static final TagKey<Biome> ATLANTIS_OCEANS = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "has_structure/atlantis"));

    private static void onMonsterSpawn(FinalizeSpawnEvent event) {
        if (event.getEntity().getType().getCategory() != MobCategory.MONSTER
                || !event.getLevel().getLevel().dimension().equals(AGARTHA_LEVEL)) {
            return;
        }

        MobSpawnType reason = event.getSpawnType();
        boolean vanilla = EntityType.getKey(event.getEntity().getType()).getNamespace()
                .equals(ResourceLocation.DEFAULT_NAMESPACE);

        // Player-directed spawns are admitted regardless of the current monster count.
        if (reason == MobSpawnType.COMMAND || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.DISPENSER) {
            return;
        }

        // The ocean guardian supplies the tithe's crystals and still counts against the hostile cap.
        if (vanilla && !(reason == MobSpawnType.NATURAL && event.getEntity().getType() == EntityType.GUARDIAN
                && event.getLevel().getBiome(event.getEntity().blockPosition()).is(ATLANTIS_OCEANS))) {
            event.setSpawnCancelled(true);
            return;
        }

        if (!isAmbientSpawn(reason)) return;

        if (event.getLevel() instanceof ServerLevel level) {
            boolean inPenitentsRest = event.getEntity() instanceof dev.agartha.entity.Hollowed
                    && HollowedWarrenStructure.isInPenitentsRest(level, event.getEntity().blockPosition());
            if (inPenitentsRest || monsterCapReached(level)) event.setSpawnCancelled(true);
        } else {
            // Worldgen workers cannot inspect the server's live entity index. Check the cap
            // when the generated entity enters the live level, including after a chunk save.
            event.getEntity().getPersistentData().putBoolean(PENDING_MONSTER_CAP, true);
        }
    }

    private static void onGeneratedMonsterJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !level.dimension().equals(AGARTHA_LEVEL)) return;
        // Retire ordinary guardians saved before Atlantis stopped spawning them. Keep player-kept mobs.
        if (event.getEntity() instanceof Mob mob && mob.getType() == EntityType.GUARDIAN
                && mob.getSpawnType() == MobSpawnType.NATURAL && !mob.isPersistenceRequired() && !mob.hasCustomName()) {
            event.setCanceled(true);
            return;
        }
        if (!event.getEntity().getPersistentData().contains(PENDING_MONSTER_CAP)) {
            return;
        }
        event.getEntity().getPersistentData().remove(PENDING_MONSTER_CAP);
        if (monsterCapReached(level)) event.setCanceled(true);
    }

    private static boolean isAmbientSpawn(MobSpawnType reason) {
        return switch (reason) {
            case NATURAL, CHUNK_GENERATION, SPAWNER, STRUCTURE, TRIAL_SPAWNER, PATROL -> true;
            default -> false;
        };
    }

    private static boolean monsterCapReached(ServerLevel level) {
        int cap = AgarthaConfig.hostileMobCap();
        if (cap == 0) return false;
        java.util.List<Mob> monsters = new java.util.ArrayList<>();
        level.getEntities(EntityTypeTest.forClass(Mob.class),
                mob -> mob.getType().getCategory() == MobCategory.MONSTER, monsters, cap);
        return monsters.size() >= cap;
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
