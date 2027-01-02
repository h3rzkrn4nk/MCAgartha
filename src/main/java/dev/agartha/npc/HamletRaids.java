package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.entity.CorruptedCreatures;
import dev.agartha.entity.Hollowed;
import dev.agartha.entity.VaelGolem;
import dev.agartha.quest.Endings;
import dev.agartha.quest.SunStages;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.world.structure.HamletWallBlock;
import dev.agartha.world.structure.VaelSettlement;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * One encounter per intact Vael settlement, shared by everyone present, independent of the quest log. It follows vanilla's raids: a
 * bar for the preparation and one for each wave, a horn from where the raiders come, villagers who hide indoors and raiders who hunt
 * them, and a golem that wakes to help.
 */
public final class HamletRaids extends SavedData {
    private static final ResourceLocation VILLAGER = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "villager");
    private static final String RAIDER = "agartha_hamlet_raider", TARGET = "agartha_hamlet_target";
    private static final int RANGE = 48, WARNING_SECONDS = 30;
    static final int WAVE_SECONDS = 90;
    /** From here on the raiders of a wave can be seen through walls. */
    static final int GLOW_SECONDS = WAVE_SECONDS / 2;
    /** How long into the warning the villagers wake their golem, and how long they keep trying to find room for it. */
    private static final int GOLEM_AFTER = 5, GOLEM_TRIES = 15;
    /** How often raiders that swim are looked for: one that can't get out of the water by then arrives anew. */
    private static final int STUCK_SECONDS = 10;
    /** How long the outcome stays on the bar. After a victory the golem stays as long, and the villagers celebrate. */
    static final int AFTERMATH_SECONDS = 20;
    /** How near a player has to come before a raider that hunts villagers turns on them unprovoked. */
    private static final double HUNTER_NOTICES = 5;
    static final int PLANKS = 16;
    private static final long DISCOUNT = 24000L, COOLDOWN = 48000L;
    private static final String CAPTAIN = "agartha_hollow_captain";
    static final int MAX_TIER = 3;
    private static final int OMEN_TICKS = 72000;

    enum Phase implements StringRepresentable {
        WARNING, ATTACK, LOST, SAVED, WITHDRAWN, RESTING;

        @Override public String getSerializedName() { return name(); }
    }

    static final class Raid {
        static final Codec<Raid> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("center").forGetter(r -> r.center),
                Rotation.CODEC.fieldOf("rotation").forGetter(r -> r.rotation),
                StringRepresentable.fromEnum(Phase::values).fieldOf("phase").forGetter(r -> r.phase),
                Codec.intRange(0, 2 + MAX_TIER).fieldOf("wave").forGetter(r -> r.wave),
                Codec.intRange(0, WAVE_SECONDS).fieldOf("seconds").forGetter(r -> r.seconds),
                UUIDUtil.CODEC.listOf(0, 3 + MAX_TIER).fieldOf("raiders").forGetter(r -> r.raiders),
                Codec.LONG.fieldOf("rest_until").forGetter(r -> r.restUntil),
                CompoundTag.CODEC.optionalFieldOf("evacuee").forGetter(r -> r.evacuee),
                StringRepresentable.fromEnum(VaelSettlement::values).optionalFieldOf("site", VaelSettlement.HAMLET).forGetter(r -> r.site),
                Codec.intRange(1, MAX_TIER).optionalFieldOf("tier", 1).forGetter(r -> r.tier),
                Codec.FLOAT.optionalFieldOf("wave_health", 0F).forGetter(r -> r.waveHealth),
                UUIDUtil.CODEC.optionalFieldOf("golem").forGetter(r -> r.golem),
                BlockPos.CODEC.listOf().optionalFieldOf("fallen", List.of()).forGetter(r -> r.fallen)
        ).apply(i, Raid::new));

        final VaelSettlement site;
        final int tier;
        final BlockPos center;
        final Rotation rotation;
        Phase phase;
        int wave;
        int seconds;
        final List<UUID> raiders;
        long restUntil;
        Optional<CompoundTag> evacuee;
        /** The health of the whole wave when it arrived, for the bar. */
        float waveHealth;
        Optional<UUID> golem = Optional.empty();
        /** The homes of the villagers this raid has killed. New people move in when it is over. */
        final List<BlockPos> fallen = new ArrayList<>();
        // From here on not saved: a reloaded raid makes them anew.
        private @Nullable ServerBossEvent bar;
        private int aftermath;
        private @Nullable List<BlockPos> shelters;

        private Raid(BlockPos center, Rotation rotation, Phase phase, int wave, int seconds, List<UUID> raiders, long restUntil,
                Optional<CompoundTag> evacuee, VaelSettlement site, int tier, float waveHealth, Optional<UUID> golem, List<BlockPos> fallen) {
            this(center, rotation, phase, wave, seconds, raiders, restUntil, evacuee, site, tier);
            this.waveHealth = waveHealth;
            this.golem = golem;
            this.fallen.addAll(fallen);
        }

        Raid(BlockPos center, Rotation rotation, Phase phase, int wave, int seconds, List<UUID> raiders,
                long restUntil, Optional<CompoundTag> evacuee) {
            this(center, rotation, phase, wave, seconds, raiders, restUntil, evacuee, VaelSettlement.HAMLET, 1);
        }

        Raid(BlockPos center, Rotation rotation, Phase phase, int wave, int seconds, List<UUID> raiders,
                long restUntil, Optional<CompoundTag> evacuee, VaelSettlement site, int tier) {
            this.site = site;
            this.tier = tier;
            this.center = center;
            this.rotation = rotation;
            this.phase = phase;
            this.wave = wave;
            this.seconds = seconds;
            this.raiders = new ArrayList<>(raiders);
            this.restUntil = restUntil;
            this.evacuee = evacuee;
        }

        int waves() { return tier + 2; }

        boolean active() {
            return phase == Phase.WARNING || phase == Phase.ATTACK;
        }

        boolean grateful(long now) {
            return phase == Phase.SAVED && now < restUntil - COOLDOWN + DISCOUNT;
        }

        boolean resident(VaelNpc npc) {
            return npc.isAlive() && livesHere(npc);
        }

        private boolean livesHere(VaelNpc npc) {
            return npc.profile().equals(VILLAGER) && homeHere(npc);
        }

        private boolean homeHere(VaelNpc npc) {
            return npc.hasRestriction()
                    && center.distManhattan(npc.getRestrictCenter()) <= 36
                    && along(center, npc.getRestrictCenter()) <= 17;
        }

        List<VaelNpc> villagers(ServerLevel level) {
            return level.getEntitiesOfClass(VaelNpc.class, new AABB(center).inflate(64), this::resident);
        }

        /** Whether anyone is left, be it a merchant or a miller. */
        private boolean inhabited(ServerLevel level) {
            return !level.getEntitiesOfClass(VaelNpc.class, new AABB(center).inflate(64), npc -> npc.isAlive() && homeHere(npc)).isEmpty();
        }

        List<ServerPlayer> defenders(ServerLevel level) {
            return level.players().stream().filter(p -> defending(p, center)).toList();
        }

        void announce(ServerLevel level, String message, Object... args) {
            for (ServerPlayer p : defenders(level)) p.sendSystemMessage(Component.translatable("message.agartha.hamlet." + message, args));
        }

        void walls(ServerLevel level) {
            HamletWallBlock.update(level, site, center, rotation, phase == Phase.WARNING, phase == Phase.ATTACK || phase == Phase.LOST);
        }

        /** The preparation, the wave or the outcome, for everyone near enough to see it: also for those who only watch. */
        void show(ServerLevel level) {
            if (phase == Phase.WITHDRAWN || !active() && aftermath <= 0) {
                hide();
                return;
            }
            if (bar == null) bar = new ServerBossEvent(CommonComponents.EMPTY, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
            var name = Component.translatable("bossbar.agartha.raid", Component.translatable("enchantment.level." + tier));
            String time = "%d:%02d".formatted(seconds / 60, seconds % 60);
            switch (phase) {
                case WARNING -> {
                    bar.setName(Component.translatable("bossbar.agartha.raid.warning", name, time));
                    bar.setColor(BossEvent.BossBarColor.YELLOW);
                    bar.setProgress(Mth.clamp(1F - seconds / (float) WARNING_SECONDS, 0F, 1F));
                }
                case ATTACK -> {
                    bar.setName(Component.translatable("bossbar.agartha.raid.wave", name, wave, waves(), raiders.size(), time));
                    bar.setColor(BossEvent.BossBarColor.RED);
                    bar.setProgress(health(level));
                }
                default -> {
                    bar.setName(Component.translatable(phase == Phase.LOST ? "bossbar.agartha.raid.lost" : "bossbar.agartha.raid.saved", name));
                    bar.setColor(phase == Phase.LOST ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN);
                    bar.setProgress(phase == Phase.LOST ? 0F : 1F);
                }
            }
            for (ServerPlayer p : level.players()) {
                if (p.isAlive() && center.distToCenterSqr(p.position()) <= RANGE * RANGE) bar.addPlayer(p);
                else bar.removePlayer(p);
            }
            for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (p.level() != level || p.isRemoved()) bar.removePlayer(p);
        }

        void hide() {
            if (bar != null) bar.removeAllPlayers();
            bar = null;
        }

        @Nullable ServerBossEvent bar() { return bar; }

        /** What is left of the wave. A raider that isn't loaded counts as unhurt. */
        private float health(ServerLevel level) {
            if (waveHealth <= 0) return 1F;
            float left = 0;
            for (UUID id : raiders) left += level.getEntity(id) instanceof Mob mob ? Math.max(0F, mob.getHealth()) : 24F;
            return Mth.clamp(left / waveHealth, 0F, 1F);
        }

        /** Where the villagers can hide: standing room under a roof, with walls all round and away from the doors. */
        List<BlockPos> shelters(ServerLevel level) {
            if (shelters != null) return shelters;
            shelters = new ArrayList<>();
            int r = site.perimeter;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -2, -r), center.offset(r, 6, r)))
                if (!level.canSeeSky(pos) && NpcSpawner.standable(level, pos) && indoors(level, pos)) shelters.add(pos.immutable());
            return shelters;
        }

        void rest(ServerLevel level, Phase outcome) {
            phase = outcome;
            aftermath = outcome == Phase.SAVED ? AFTERMATH_SECONDS : 0;
            restUntil = level.getGameTime() + COOLDOWN;
            walls(level);
        }
    }

    private static final Codec<HamletRaids> CODEC = Raid.CODEC.listOf().fieldOf("hamlets")
            .xmap(HamletRaids::new, data -> List.copyOf(data.sites.values())).codec();
    private static final SavedData.Factory<HamletRaids> FACTORY = new SavedData.Factory<>(() -> new HamletRaids(List.of()),
            (tag, registries) -> CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result().orElseGet(() -> new HamletRaids(List.of())), null);
    private final Map<BlockPos, Raid> sites = new HashMap<>();

    private HamletRaids(List<Raid> saved) {
        for (Raid raid : saved) sites.put(raid.center, raid);
    }

    static HamletRaids get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "agartha_hamlet_raids");
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, this).result().ifPresent(saved -> tag.merge((CompoundTag) saved));
        return tag;
    }

    /** The greatest distance along one axis. */
    private static int along(BlockPos a, BlockPos b) {
        return Math.max(Math.abs(a.getY() - b.getY()), Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())));
    }

    /** The settlement a raider attacks. 1.21.1 does not save a mob's home, so it is kept with the mob. */
    private static BlockPos target(Mob raider) {
        return BlockPos.of(raider.getPersistentData().getLong(TARGET));
    }

    @Nullable Raid at(BlockPos center) {
        return sites.get(center);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(Agartha.AGARTHA_LEVEL)
                    && level.getGameTime() % 5 == 0) {
                HamletRaids data = get(level);
                if (level.getGameTime() % 20 == 0) data.tick(level);
                else for (Raid raid : data.sites.values()) if (raid.phase == Phase.ATTACK) raid.show(level);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HamletRaids::onDeath);
        NeoForge.EVENT_BUS.addListener(HamletRaids::onJoin);
        NeoForge.EVENT_BUS.addListener(HamletRaids::onRepair);
    }

    private static boolean enabled(ServerLevel level) {
        return level.dimension().equals(Agartha.AGARTHA_LEVEL) && level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                && level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)
                && (!AgarthaConfig.SERVER_SPEC.isLoaded() || AgarthaConfig.HAMLET_RAIDS.get())
                && !level.getGameRules().getBoolean(GameRules.RULE_DISABLE_RAIDS)
                && Endings.sun(level.getServer()).isEmpty();
    }

    private static boolean defending(ServerPlayer player, BlockPos center) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
                && center.distToCenterSqr(player.position()) <= RANGE * RANGE;
    }

    /** A carried omen takes precedence over the periodic Eclipse roll. */
    static void consider(ServerLevel level, VaelSettlement site, PoolElementStructurePiece piece) {
        if (!enabled(level)) return;
        var data = get(level);
        BlockPos center = site.center(piece);
        if (data.sites.containsKey(center)) return;
        var bearer = level.players().stream()
                .filter(p -> defending(p, center) && p.hasEffect(AgarthaMagic.HOLLOW_OMEN))
                .max(Comparator.comparingInt(p -> p.getEffect(AgarthaMagic.HOLLOW_OMEN).getAmplifier())).orElse(null);
        if (bearer != null) {
            int tier = Math.clamp(bearer.getEffect(AgarthaMagic.HOLLOW_OMEN).getAmplifier(), 0, MAX_TIER - 1) + 1;
            if (data.begin(level, site, piece, tier)) bearer.removeEffect(AgarthaMagic.HOLLOW_OMEN);
        } else if (level.getGameTime() % 600 == 37 && SunStages.stage(level.getServer()) >= SunStages.ECLIPSE) {
            boolean noon = SunStages.stage(level.getServer()) == SunStages.BLACK_NOON;
            if (level.getRandom().nextInt(noon ? 4 : 6) == 0) data.begin(level, site, piece, noon ? 2 : 1);
        }
    }

    boolean begin(ServerLevel level, VaelSettlement site, PoolElementStructurePiece piece, int tier) {
        BlockPos center = site.center(piece);
        if (!enabled(level) || sites.containsKey(center) || !ready(level, center, site)) return false;
        Raid raid = new Raid(center, piece.getRotation(), Phase.WARNING, 0, WARNING_SECONDS, List.of(), 0, Optional.empty(), site, tier);
        if (raid.defenders(level).isEmpty() || raid.villagers(level).isEmpty()) return false;
        sites.put(center, raid);
        setDirty();
        raid.walls(level);
        raid.announce(level, "warning", tier, raid.waves(), WARNING_SECONDS);
        raid.show(level);
        return true;
    }

    private static boolean ready(ServerLevel level, BlockPos center, VaelSettlement site) {
        int r = Math.max(16, site.perimeter);
        return level.isPositionEntityTicking(center) && level.hasChunksAt(center.offset(-r, 0, -r), center.offset(r, 0, r));
    }

    /** Time on the defence clock only passes while someone is there to defend the settlement. */
    void tick(ServerLevel level) {
        if (sites.isEmpty()) return;
        boolean enabled = enabled(level);
        for (var it = sites.values().iterator(); it.hasNext();) {
            Raid raid = it.next();
            if (raid.aftermath > 0) {
                raid.aftermath--;
                if (raid.phase == Phase.SAVED) celebrate(level, raid);
            }
            if (!enabled && raid.active()) {
                retreat(level, raid);
                // Remember the cancellation even if the walls are unloaded until after raids resume.
                raid.phase = Phase.WITHDRAWN;
                setDirty();
            }
            if (step(level, raid)) {
                raid.hide();
                it.remove();
                setDirty();
            } else raid.show(level);
        }
    }

    /** One second of a raid. Returns whether nothing is left to remember of it. */
    private boolean step(ServerLevel level, Raid raid) {
        if (raid.phase == Phase.WITHDRAWN) {
            if (ready(level, raid.center, raid.site)) {
                raid.rest(level, Phase.RESTING);
                raid.announce(level, "withdrawn");
                setDirty();
            }
            return false;
        }
        if (!raid.active()) {
            if (raid.phase == Phase.LOST || level.getGameTime() < raid.restUntil) return false;
            if (raid.fallen.isEmpty()) return true;
            if (!ready(level, raid.center, raid.site)) return false;
            settle(level, raid);
            return true;
        }
        if (!ready(level, raid.center, raid.site)) return false;
        if (raid.defenders(level).isEmpty()) return false;
        setDirty();
        if (raid.phase == Phase.WARNING) {
            // The alarm bell: three strokes.
            if (raid.seconds > WARNING_SECONDS - 3) level.playSound(null, raid.center, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 3F, 1F);
            int waited = WARNING_SECONDS - raid.seconds;
            if (raid.golem.isEmpty() && waited >= GOLEM_AFTER && waited < GOLEM_AFTER + GOLEM_TRIES) wakeGolem(level, raid);
            if (--raid.seconds <= 0) wave(level, raid);
        } else if (raid.raiders.isEmpty()) {
            if (raid.wave < raid.waves()) wave(level, raid);
            else {
                raid.rest(level, Phase.SAVED);
                raid.announce(level, "saved");
            }
        } else {
            var people = raid.villagers(level);
            boolean deserted = people.isEmpty() && !raid.fallen.isEmpty() && !raid.inhabited(level);
            if (deserted || --raid.seconds <= 0) {
                retreat(level, raid);
                evacuate(level, raid);
                raid.phase = Phase.LOST;
                raid.aftermath = AFTERMATH_SECONDS;
                raid.walls(level);
                raid.announce(level, deserted ? "deserted" : "lost", PLANKS);
                return false;
            }
            List<Mob> near = new ArrayList<>();
            for (UUID id : raid.raiders) {
                if (!(level.getEntity(id) instanceof Mob mob) || !mob.isAlive()) continue;
                near.add(mob);
                if (raid.seconds <= GLOW_SECONDS) mob.setGlowingTag(true);
                if (mob.getTarget() == null) hunt(mob, people, raid.center);
                // Out of a mill race or a river between steep banks there is no way back: they come at the settlement again from outside.
                if (raid.seconds % STUCK_SECONDS == 0 && mob.isInWater()) {
                    BlockPos pos = spot(level, raid.center, raid.site.perimeter - 2, raid.site.perimeter + 4);
                    if (pos != null) mob.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                }
            }
            if (raid.golem.isPresent() && level.getEntity(raid.golem.get()) instanceof VaelGolem golem && golem.standing()) defend(level, raid.center, golem, near);
        }
        return false;
    }

    /** With nobody in sight, a raider searches the houses: it walks to the nearest villager it may hurt and can get to. */
    private static void hunt(Mob mob, List<VaelNpc> people, BlockPos center) {
        Path way = mob.getNavigation().getPath();
        if (way != null && way.canReach() && !way.isDone()) return;
        for (VaelNpc prey : people.stream().filter(VaelNpc::harmable).sorted(Comparator.comparingDouble(mob::distanceToSqr)).limit(3).toList()) {
            way = mob.getNavigation().createPath(prey, 1);
            if (way != null && way.canReach() && mob.getNavigation().moveTo(way, 1.0)) return;
        }
        if (!center.closerThan(mob.blockPosition(), 5))
            mob.getNavigation().moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 1.0);
    }

    /** The golem goes for the nearest raider in the settlement, seen or not, and lets one go that leads it away while another is close. */
    private static void defend(ServerLevel level, BlockPos center, VaelGolem golem, List<Mob> raiders) {
        if (golem.isUnderWater()) {
            // Too heavy to swim: the ground takes it back and gives it up again in the yard.
            if (inYard(level, center, golem)) golem.riseAgain();
            return;
        }
        LivingEntity target = golem.getTarget();
        raiders.stream().filter(mob -> golem.isWithinRestriction(mob.blockPosition())).min(Comparator.comparingDouble(golem::distanceToSqr))
                .filter(mob -> target == null || !target.isAlive() || golem.distanceToSqr(mob) * 4 < golem.distanceToSqr(target))
                .ifPresent(golem::setTarget);
    }

    /** Each tier adds a mixed wave and a bodyguard. Only the last wave of level III includes an Evoker. */
    private static void wave(ServerLevel level, Raid raid) {
        int wave = raid.wave + 1;
        List<EntityType<? extends Mob>> attackers = new ArrayList<>();
        attackers.add(AgarthaEntities.HOLLOWED.get());
        if (wave == raid.waves()) {
            attackers.add(AgarthaEntities.HOLLOWED_CASTER.get());
            attackers.add(EntityType.VINDICATOR);
            if (raid.tier >= 2) attackers.add(EntityType.PILLAGER);
            if (raid.tier >= 3) attackers.add(AgarthaEntities.HOLLOWED_ARCHER.get());
            attackers.add(switch (raid.tier) {
                case 1 -> EntityType.PILLAGER;
                case 2 -> EntityType.VINDICATOR;
                case 3 -> EntityType.EVOKER;
                default -> throw new IllegalStateException("Invalid raid level " + raid.tier);
            });
        } else {
            attackers.add(wave % 2 == 1 ? EntityType.PILLAGER : EntityType.VINDICATOR);
            if (wave >= 2) attackers.add(AgarthaEntities.HOLLOWED_ARCHER.get());
            if (wave >= 3) attackers.add(AgarthaEntities.HOLLOWED_CASTER.get());
            if (wave >= 4) attackers.add(EntityType.PILLAGER);
        }
        // They come together from one side, unless there is no room for them on it.
        double side = level.getRandom().nextDouble() * 2 * Math.PI;
        raid.waveHealth = 0;
        for (var type : attackers) {
            BlockPos pos = spot(level, raid.center, raid.site.perimeter - 2, raid.site.perimeter + 4, side, Math.PI / 5);
            if (pos == null) pos = spot(level, raid.center, raid.site.perimeter - 2, raid.site.perimeter + 4);
            if (pos == null) break;
            Mob mob = type.create(level);
            if (mob == null) break;
            mob.moveTo(pos, level.getRandom().nextFloat() * 360F, 0F);
            mob.addTag(RAIDER);
            EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            if (mob.isSpawnCancelled()) break;
            mob.setPersistenceRequired();
            mob.restrictTo(raid.center, 36);
            mob.getPersistentData().putLong(TARGET, raid.center.asLong());
            if (mob instanceof AbstractIllager illager) {
                illager.setCanJoinRaid(false);
                CorruptedCreatures.corruptRaider(illager);
            }
            if (mob instanceof Evoker) {
                mob.setCustomName(Component.translatable("entity.agartha.hamlet_lieutenant"));
                mob.setCustomNameVisible(true);
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
                mob.getAttribute(Attributes.SCALE).setBaseValue(1.12);
                mob.setHealth(mob.getMaxHealth());
            }
            if (!level.noCollision(mob) || !level.addFreshEntity(mob)) break;
            raid.raiders.add(mob.getUUID());
            raid.waveHealth += mob.getHealth();
            if (raid.raiders.size() == 1) horn(level, raid, mob.position());
        }
        // Never award a defence for an empty wave or retry indefinitely in a built-over village.
        if (raid.raiders.size() != attackers.size()) {
            retreat(level, raid);
            raid.rest(level, Phase.RESTING);
            raid.announce(level, "withdrawn");
            return;
        }
        raid.phase = Phase.ATTACK;
        raid.wave = wave;
        raid.seconds = WAVE_SECONDS;
        if (wave == 1) raid.walls(level);
    }

    /** As in vanilla's raids, everyone hears the horn from the direction the wave comes from. */
    private static void horn(ServerLevel level, Raid raid, Vec3 from) {
        long seed = level.getRandom().nextLong();
        for (ServerPlayer p : level.players()) {
            if (raid.center.distToCenterSqr(p.position()) > RANGE * RANGE) continue;
            Vec3 toward = from.subtract(p.position()).multiply(1, 0, 1).normalize().scale(13);
            p.connection.send(new ClientboundSoundPacket(SoundEvents.RAID_HORN, SoundSource.NEUTRAL, p.getX() + toward.x, p.getY(), p.getZ() + toward.z, 64F, 1F, seed));
        }
    }

    /** The villagers call a golem out of the ground of their yard. Where there is no room for one they do without. */
    private static void wakeGolem(ServerLevel level, Raid raid) {
        VaelGolem golem = AgarthaEntities.VAEL_GOLEM.get().create(level);
        if (golem == null) return;
        if (!inYard(level, raid.center, golem)) return;
        golem.restrictTo(raid.center, raid.site.perimeter + 6);
        golem.rise(raid.tier);
        if (!level.addFreshEntity(golem)) return;
        raid.golem = Optional.of(golem.getUUID());
        raid.villagers(level).stream().min(Comparator.comparingDouble(golem::distanceToSqr)).ifPresent(npc -> npc.callOut(golem));
        raid.announce(level, "golem");
    }

    /** Puts the golem on open ground near the middle of the settlement. False if there is no room for it. */
    private static boolean inYard(ServerLevel level, BlockPos center, VaelGolem golem) {
        Vec3 before = golem.position();
        for (int i = 0; i < 24; i++) {
            BlockPos pos = spot(level, center, 1, 10);
            if (pos == null) break;
            golem.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
            if (level.canSeeSky(pos) && level.noCollision(golem)) return true;
        }
        golem.setPos(before);
        return false;
    }

    /** Whether the settlement that woke {@code golem} still needs it. */
    public static boolean called(ServerLevel level, VaelGolem golem) {
        Raid raid = get(level).sites.get(golem.getRestrictCenter());
        return raid != null && raid.golem.filter(golem.getUUID()::equals).isPresent() && (raid.active() || raid.phase == Phase.SAVED && raid.aftermath > 0);
    }

    /** Vanilla's villagers fire rockets when a raid is won, and so do these. */
    private static void celebrate(ServerLevel level, Raid raid) {
        for (VaelNpc npc : raid.villagers(level)) {
            if (level.getRandom().nextInt(4) != 0 || !level.canSeeSky(npc.blockPosition().above())) continue;
            var burst = new FireworkExplosion(FireworkExplosion.Shape.BURST,
                    IntList.of(DyeColor.values()[level.getRandom().nextInt(DyeColor.values().length)].getFireworkColor()), IntList.of(), false, false);
            ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
            rocket.set(DataComponents.FIREWORKS, new Fireworks(level.getRandom().nextInt(3), List.of(burst)));
            level.addFreshEntity(new FireworkRocketEntity(level, npc, npc.getX(), npc.getEyeY(), npc.getZ(), rocket));
            npc.callOut(null);
        }
    }

    private static boolean indoors(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) if (level.getBlockState(pos.relative(side)).getBlock() instanceof DoorBlock) return false;
        int walls = 0;
        var at = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) continue;
            for (int i = 1; i <= 7; i++) {
                at.setWithOffset(pos, dx * i, 1, dz * i);
                if (level.getBlockState(at).getCollisionShape(level, at).isEmpty()) continue;
                walls++;
                break;
            }
        }
        return walls >= 7;
    }

    private static @Nullable BlockPos spot(ServerLevel level, BlockPos center, int min, int max) {
        return spot(level, center, min, max, 0, Math.PI);
    }

    /** A free place to stand between {@code min} and {@code max} blocks away, within {@code spread} of the direction {@code side}. */
    private static @Nullable BlockPos spot(ServerLevel level, BlockPos center, int min, int max, double side, double spread) {
        for (int i = 0; i < 48; i++) {
            double angle = side + (level.getRandom().nextDouble() * 2 - 1) * spread;
            int range = min + level.getRandom().nextInt(max - min + 1);
            BlockPos feet = center.offset((int) Math.round(Math.cos(angle) * range), 0, (int) Math.round(Math.sin(angle) * range));
            if (!level.isPositionEntityTicking(feet)) continue;
            for (int y : new int[]{0, 1, -1, 2, -2}) {
                BlockPos pos = feet.above(y);
                if (NpcSpawner.standable(level, pos) && level.getBlockState(pos.above(2)).isAir()
                        && level.getEntities(null, new AABB(pos).expandTowards(0, 1, 0)).isEmpty()) return pos;
            }
        }
        return null;
    }

    /** Only deaths clear a wave. An unloaded raider is still in it, and can never be replaced for extra loot. */
    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        if (mob instanceof VaelNpc npc) {
            for (Raid raid : get(level).sites.values()) {
                if (!raid.active() || !raid.livesHere(npc)) continue;
                raid.fallen.add(npc.getRestrictCenter().immutable());
                raid.announce(level, "fallen", npc.getDisplayName());
                get(level).setDirty();
                return;
            }
            return;
        }
        if (!mob.getTags().contains(RAIDER)) {
            if ((mob.getTags().contains(CAPTAIN) || CorruptedCreatures.marking(mob) == CorruptedCreatures.Marking.ELITE)
                    && event.getSource().getEntity() instanceof ServerPlayer player && !player.isCreative()
                    && !player.isSpectator() && enabled(level)) {
                var old = player.getEffect(AgarthaMagic.HOLLOW_OMEN);
                int amplifier = old == null ? 0 : Math.min(MAX_TIER - 1, old.getAmplifier() + 1);
                if (player.addEffect(new MobEffectInstance(AgarthaMagic.HOLLOW_OMEN, OMEN_TICKS, amplifier)))
                    player.sendSystemMessage(Component.translatable("message.agartha.hamlet.omen", amplifier + 1));
            }
            return;
        }
        HamletRaids data = get(level);
        Raid raid = data.sites.get(target(mob));
        if (raid != null && raid.raiders.remove(mob.getUUID())) data.setDirty();
    }

    public static boolean raider(Entity entity) {
        return entity.getTags().contains(RAIDER);
    }

    public static boolean raidIllager(Mob mob) {
        return mob instanceof AbstractIllager && mob.getTags().contains(RAIDER);
    }

    /** A straggler whose chunk was unloaded when its raid ended must also withdraw. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!mob.getTags().contains(RAIDER)) {
            if (!event.loadedFromDisk() && mob.getSpawnType() == MobSpawnType.NATURAL
                    && mob.getType() == AgarthaEntities.HOLLOWED.get() && !mob.hasCustomName()
                    && enabled(level) && mob.getRandom().nextInt(12) == 0) promoteCaptain(level, mob);
            return;
        }
        if (mob instanceof Evoker) {
            // Evoker's summon (4) and sheep recolouring (6) goals. Keep the fangs, including after reload.
            mob.goalSelector.getAvailableGoals().removeIf(goal -> goal.getPriority() == 4 || goal.getPriority() == 6);
        }
        if (event.loadedFromDisk()) {
            Raid raid = get(level).sites.get(target(mob));
            if (raid == null || !raid.raiders.contains(mob.getUUID())) {
                event.setCanceled(true);
                return;
            }
            mob.restrictTo(raid.center, 36);
        }
        if (mob instanceof PathfinderMob raider) incite(raider);
    }

    /**
     * What raiders do that their kind doesn't do elsewhere: they go for the villagers and their golem, and they open doors. The ones that
     * fight hand to hand hunt villagers. They pass the golem by until it strikes them, and players until one comes close; the others attack whoever they see.
     */
    private static void incite(PathfinderMob mob) {
        boolean hunter = mob.getType() == AgarthaEntities.HOLLOWED.get() || mob instanceof Vindicator;
        mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(Math.max(32, mob.getAttributeBaseValue(Attributes.FOLLOW_RANGE)));
        // The way to a door may lead round the whole house.
        mob.getNavigation().setMaxVisitedNodesMultiplier(4F);
        mob.targetSelector.removeAllGoals(goal -> goal instanceof NearestAttackableTargetGoal || goal instanceof HurtByTargetGoal);
        // An arrow that strays into another raider starts no fight between them.
        var strikesBack = new HurtByTargetGoal(mob) {
            @Override
            public boolean canUse() {
                return mob.getLastHurtByMob() != null && !raider(mob.getLastHurtByMob()) && super.canUse();
            }
        };
        mob.targetSelector.addGoal(1, mob instanceof AbstractIllager ? strikesBack.setAlertOthers() : strikesBack);
        mob.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(mob, LivingEntity.class, 5, false, false,
                target -> prey(mob, target, hunter)));
        // A Vindicator forgets every tick that it can open doors. Target goals run before the ones that plan its way.
        mob.targetSelector.addGoal(0, new Goal() {
            @Override
            public boolean canUse() {
                return true;
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }

            @Override
            public void tick() {
                if (mob.getNavigation() instanceof GroundPathNavigation ground) ground.setCanOpenDoors(true);
            }
        });
        // It leaves the doors open behind it.
        mob.goalSelector.addGoal(1, new OpenDoorGoal(mob, true) {
            @Override
            public void stop() {
            }
        });
    }

    private static boolean prey(Mob mob, LivingEntity target, boolean hunter) {
        if (target instanceof VaelGolem golem) return !hunter && golem.standing();
        if (target instanceof VaelNpc npc) return npc.harmable();
        return target instanceof Player player && !(mob instanceof Hollowed && Hollowed.kin(player))
                && (!hunter || mob.distanceToSqr(player) <= HUNTER_NOTICES * HUNTER_NOTICES);
    }

    private static void promoteCaptain(ServerLevel level, Mob mob) {
        mob.addTag(CAPTAIN);
        mob.setCustomName(Component.translatable("entity.agartha.hollow_captain"));
        mob.setCustomNameVisible(true);
        mob.getAttribute(Attributes.SCALE).setBaseValue(1.15);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(36);
        mob.setHealth(mob.getMaxHealth());
        // Its patrol can only join once the captain is in the world itself.
        var server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (mob instanceof Hollowed captain && captain.isAlive() && captain.level() == level && level.getEntity(captain.getUUID()) == captain)
                patrol(level, captain);
        }));
    }

    /** Two or three Hollowed march with a captain, one of them an archer or a caster. Only the captain itself carries the omen. */
    static List<Hollowed> patrol(ServerLevel level, Hollowed captain) {
        List<Hollowed> patrol = new ArrayList<>();
        captain.march(captain.getUUID());
        int size = level.getDifficulty() == Difficulty.EASY ? 2 : 3;
        for (int i = 0; i < size; i++) {
            BlockPos pos = spot(level, captain.blockPosition(), 2, 6);
            if (pos == null) break;
            EntityType<? extends Hollowed> type = i != 1 ? AgarthaEntities.HOLLOWED.get()
                    : level.getRandom().nextBoolean() ? AgarthaEntities.HOLLOWED_ARCHER.get() : AgarthaEntities.HOLLOWED_CASTER.get();
            Hollowed member = type.create(level);
            if (member == null) break;
            member.moveTo(pos, level.getRandom().nextFloat() * 360F, 0F);
            EventHooks.finalizeMobSpawn(member, level, level.getCurrentDifficultyAt(pos), MobSpawnType.PATROL, null);
            if (member.isSpawnCancelled() || !level.noCollision(member)) continue;
            member.march(captain.getUUID());
            if (level.addFreshEntity(member)) patrol.add(member);
        }
        return patrol;
    }

    private static void retreat(ServerLevel level, Raid raid) {
        for (UUID id : raid.raiders) {
            if (level.getEntity(id) instanceof Mob mob && mob.getTags().contains(RAIDER)) mob.discard();
        }
        raid.raiders.clear();
    }

    private static void evacuate(ServerLevel level, Raid raid) {
        List<VaelNpc> people = raid.villagers(level);
        if (people.size() < 2) return;
        VaelNpc villager = people.getFirst();
        if (villager.getTradingPlayer() != null) villager.getTradingPlayer().closeContainer();
        raid.evacuee = Optional.of(villager.saveWithoutId(new CompoundTag()));
        villager.discard();
    }

    static @Nullable Raid home(ServerLevel level, VaelNpc npc) {
        if (!level.dimension().equals(Agartha.AGARTHA_LEVEL) || !npc.profile().equals(VILLAGER)) return null;
        for (Raid raid : get(level).sites.values()) if (raid.resident(npc)) return raid;
        return null;
    }

    /** The raid that anyone at {@code pos} should hide from, if there is one. */
    static @Nullable Raid threat(ServerLevel level, BlockPos pos) {
        if (!level.dimension().equals(Agartha.AGARTHA_LEVEL)) return null;
        for (Raid raid : get(level).sites.values()) if (raid.active() && raid.center.closerThan(pos, RANGE + 16)) return raid;
        return null;
    }

    public static boolean underAttack(ServerLevel level, BlockPos pos) {
        for (Raid raid : get(level).sites.values()) if (raid.active() && raid.center.closerThan(pos, RANGE)) return true;
        return false;
    }

    static Component greeting(ServerLevel level, @Nullable Raid raid, Component normal) {
        if (raid == null) return normal;
        return switch (raid.phase) {
            case WARNING -> Component.translatable("dialogue.agartha.hamlet.warning");
            case ATTACK -> Component.translatable("dialogue.agartha.hamlet.attack");
            case LOST -> Component.translatable("dialogue.agartha.hamlet.lost", PLANKS);
            case SAVED -> raid.grateful(level.getGameTime()) ? Component.translatable("dialogue.agartha.hamlet.saved") : normal;
            case RESTING, WITHDRAWN -> normal;
        };
    }

    /** A cracked wall also accepts planks if the last resident has since died. */
    private static void onRepair(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown() || !player.getMainHandItem().is(ItemTags.PLANKS)
                || !player.level().getBlockState(event.getPos()).is(AgarthaBlocks.HAMLET_WALL)
                || !player.level().getBlockState(event.getPos()).getValue(HamletWallBlock.CRACKED)) return;
        for (Raid raid : get(player.serverLevel()).sites.values()) {
            if (raid.phase == Phase.LOST && along(raid.center, event.getPos()) <= Math.max(16, raid.site.perimeter)) {
                repair(player, raid);
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
        }
    }

    static void repair(ServerPlayer player, @Nullable Raid raid) {
        ServerLevel level = player.serverLevel();
        ItemStack stack = player.getMainHandItem();
        if (raid == null || raid.phase != Phase.LOST || get(level).sites.get(raid.center) != raid || player.isSpectator()) return;
        if (!stack.is(ItemTags.PLANKS) || stack.getCount() < PLANKS) {
            player.displayClientMessage(Component.translatable("message.agartha.hamlet.need_planks", PLANKS), true);
            return;
        }
        if (!ready(level, raid.center, raid.site) || !returnHome(level, raid)) {
            player.displayClientMessage(Component.translatable("message.agartha.hamlet.no_room"), true);
            return;
        }
        settle(level, raid);
        stack.consume(PLANKS, player);
        raid.rest(level, Phase.RESTING);
        get(level).setDirty();
        raid.announce(level, "rebuilt");
    }

    /** New people move into the homes of those the raiders killed. */
    private static void settle(ServerLevel level, Raid raid) {
        for (BlockPos home : raid.fallen) {
            BlockPos pos = spot(level, home, 0, 4);
            if (pos != null) NpcSpawner.spawn(level, VILLAGER, pos, VaelNpc.HOME_RADIUS);
        }
        raid.fallen.clear();
    }

    private static boolean returnHome(ServerLevel level, Raid raid) {
        if (raid.evacuee.isEmpty()) return true;
        VaelNpc npc = AgarthaEntities.VAEL_NPC.get().create(level);
        if (npc == null) return false;
        npc.load(raid.evacuee.get());
        BlockPos nearHome = spot(level, npc.getRestrictCenter(), 0, 4);
        if (nearHome == null) return false;
        npc.moveTo(nearHome.getX() + 0.5, nearHome.getY(), nearHome.getZ() + 0.5, npc.getYRot(), 0F);
        if (!level.noCollision(npc) || !level.addFreshEntity(npc)) return false;
        raid.evacuee = Optional.empty();
        return true;
    }
}
