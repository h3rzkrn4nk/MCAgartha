package dev.agartha.quest;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.entity.DrownedWarden;
import dev.agartha.boss.HeartOfTheSun;
import dev.agartha.boss.AvatarFight;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.npc.DialogueCondition;
import dev.agartha.npc.NpcRegistries;
import dev.agartha.npc.VaelNpc;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.Spells;
import dev.agartha.vril.Standing;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilEvents;
import dev.agartha.world.structure.WreckEncounters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The quest engine. Progress is per player ({@link QuestLog}); a shared world shares only the
 * Sun's ending. Steps that happen at a moment (a kill, a block used, a story event) are heard as
 * events; the rest are looked at once a second.
 */
public final class Quests {
    /** Entity tags naming the quest and player a boss, raider or escorted traveller belongs to. */
    static final String FOE_TAG = "agartha_foe|", ESCORT_TAG = "agartha_escort|";
    private static final ResourceLocation LOST_SOUNDING = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "the_lost_sounding");
    private static final double FOE_RANGE = 96;
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<UUID, net.minecraft.world.phys.Vec3> LAST_SEEN = new HashMap<>();

    private Quests() {
    }

    /** See {@link dev.agartha.config.AgarthaConfig#questsEnabled()}. */
    public static boolean enabled() {
        return dev.agartha.config.AgarthaConfig.questsEnabled();
    }

    public static void register() {
        SurvivalJobs.register();
        NeoForge.EVENT_BUS.addListener(Quests::onTick);
        NeoForge.EVENT_BUS.addListener(Quests::onDeath);
        NeoForge.EVENT_BUS.addListener(Quests::onUseBlock);
        NeoForge.EVENT_BUS.addListener(Quests::onInteract);
    }

    public static QuestLog log(ServerPlayer player) {
        return player.getData(AgarthaAttachments.QUESTS);
    }

    public static net.minecraft.core.Registry<QuestDef> all(ServerPlayer player) {
        return player.level().registryAccess().registryOrThrow(NpcRegistries.QUEST);
    }

    public static Optional<QuestDef> get(ServerPlayer player, ResourceLocation id) {
        return all(player).getOptional(id);
    }

    public static Component title(ResourceLocation id) {
        return Component.translatable("quest.agartha." + id.getPath() + ".title");
    }

    public static Component text(ResourceLocation id, String what) {
        return Component.translatable("quest.agartha." + id.getPath() + "." + what);
    }

    private static long day(ServerPlayer player) {
        return player.level().getGameTime() / 24000L;
    }

    /** Whether the quest can be taken now. */
    public static boolean available(ServerPlayer player, ResourceLocation id, QuestDef quest) {
        QuestLog log = log(player);
        if (log.active.containsKey(id)) return false;
        Long finished = log.done.get(id);
        if (finished != null && (!quest.daily() || finished == day(player))) return false;
        return DialogueCondition.all(quest.requires(), player);
    }

    public static void start(ServerPlayer player, ResourceLocation id) {
        QuestDef quest = get(player, id).orElse(null);
        if (quest == null) return;
        log(player).active.put(id, new QuestLog.Active());
        player.sendSystemMessage(Component.translatable("message.agartha.quest.started", title(id)));
        player.level().playSound(null, player.blockPosition(), dev.agartha.registry.AgarthaSounds.cue("quest.start"), net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1F);
        player.sendSystemMessage(text(id, "step.0").copy().withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** Gives up a quest under way (a refused offer); it can be taken again. */
    public static void drop(ServerPlayer player, ResourceLocation id) {
        log(player).active.remove(id);
    }

    /** The current step of an active quest, if it is still a step of it. */
    static Optional<QuestDef.Step> step(ServerPlayer player, ResourceLocation id) {
        QuestLog.Active active = log(player).active.get(id);
        if (active == null) return Optional.empty();
        return get(player, id).filter(q -> active.step < q.steps().size()).map(q -> q.steps().get(active.step));
    }

    /** Finishes the current step: the next begins, or the quest pays out. */
    public static void advance(ServerPlayer player, ResourceLocation id) {
        QuestLog log = log(player);
        QuestLog.Active active = log.active.get(id);
        QuestDef quest = get(player, id).orElse(null);
        if (active == null || quest == null) return;
        if (quest.chain().equals("campaign")) player.getData(AgarthaAttachments.ADVENTURE).resetQuietDays();
        active.nextStep();
        if (active.step < quest.steps().size()) {
            player.sendSystemMessage(Component.translatable("message.agartha.quest.updated", title(id)));
            player.level().playSound(null, player.blockPosition(), dev.agartha.registry.AgarthaSounds.cue("quest.step"), net.minecraft.sounds.SoundSource.PLAYERS, 0.5F, 1F);
            player.sendSystemMessage(text(id, "step." + active.step).copy().withStyle(net.minecraft.ChatFormatting.GRAY));
            return;
        }
        log.active.remove(id);
        if (raid(id)) {
            String other = id.getPath().equals("the_raid") ? "the_hollow_raid" : "the_raid";
            ResourceLocation opposite = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), other);
            if (log.active.remove(opposite) != null)
                foes((ServerLevel) player.level(), player, opposite).forEach(Entity::discard);
            player.sendSystemMessage(Component.translatable("story.agartha." + id.getPath() + ".3"));
            log.flags.add("raid_aftermath:" + id.getPath());
        }
        log.done.put(id, day(player));
        AdventureEvents.checkQuests(player);
        player.sendSystemMessage(Component.translatable("message.agartha.quest.done", title(id)));
        player.sendSystemMessage(text(id, "done").copy().withStyle(net.minecraft.ChatFormatting.ITALIC));
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("quest.done"),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1F);
        pay(player, quest.rewards());
    }

    private static void pay(ServerPlayer player, QuestDef.Rewards rewards) {
        VrilData data = Spells.data(player);
        rewards.standing().forEach((faction, delta) -> Standing.change(player, faction, delta));
        for (var template : rewards.items()) {
            ItemStack stack = template.copy();
            player.sendSystemMessage(Component.translatable("message.agartha.dialogue.received", stack.getCount(),
                    stack.getDisplayName()));
            player.getInventory().placeItemBackInInventory(stack);
        }
        if (rewards.attunement() > 0) data.addAttunement(rewards.attunement());
        if (rewards.insight() > 0) data.addInsight(rewards.insight());
        rewards.glyphs().forEach(data::learn);
        if (rewards.cleanse() > 0) {
            data.addCorruption(-rewards.cleanse());
            VrilEvents.updateCorruptionEffect(player, data);
        }
        log(player).flags.addAll(rewards.flags());
        if (rewards.dream()) DreamEncounterManager.unlock(player);
        rewards.ending().ifPresent(ending -> Endings.confirm(player, ending));
        Spells.sync(player);
    }

    // ---- Places and things ----

    /** Whether {@code pos} lies at a location (see {@link QuestDef}). */
    public static boolean at(ServerLevel level, BlockPos pos, String location) {
        if (location.startsWith("biome:")) {
            var id = ResourceLocation.parse(location.substring(6));
            return level.getBiome(pos).is(ResourceKey.create(Registries.BIOME, id));
        }
        if (location.startsWith("#")) {
            var tag = TagKey.create(Registries.STRUCTURE, ResourceLocation.parse(location.substring(1)));
            return level.structureManager().getStructureWithPieceAt(pos, tag).isValid();
        }
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse(location));
        return structure != null && level.structureManager().getStructureWithPieceAt(pos, structure).isValid();
    }

    static boolean matches(EntityType<?> type, String target) {
        if (target.startsWith("#")) {
            return type.builtInRegistryHolder().is(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(target.substring(1))));
        }
        return EntityType.getKey(type).toString().equals(target);
    }

    static boolean matches(ItemStack stack, String item) {
        if (stack.isEmpty()) return false;
        if (item.startsWith("#")) return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(item.substring(1))));
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(item);
    }

    static int count(ServerPlayer player, String item) {
        int found = 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (matches(stack, item)) found += stack.getCount();
        }
        return found;
    }

    public static boolean has(ServerPlayer player, List<QuestDef.Need> needs) {
        return needs.stream().allMatch(n -> count(player, n.item()) >= n.count());
    }

    static void take(ServerPlayer player, List<QuestDef.Need> needs) {
        var inventory = player.getInventory();
        for (QuestDef.Need need : needs) {
            int left = need.count();
            for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (!matches(stack, need.item())) continue;
                int taken = Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
        }
    }

    /** Night, a whale to ride and company: the conditions any step can add. */
    private static boolean circumstances(ServerPlayer player, QuestDef.Step step) {
        ServerLevel level = player.serverLevel();
        if (step.night() && !AdventureProgress.isNight(level.getServer().overworld().getDayTime())) return false;
        if (step.riding() && !(player.getVehicle() instanceof dev.agartha.entity.SkyWhale)) return false;
        if (step.near().isPresent() && level.getEntities((Entity) null, player.getBoundingBox().inflate(48),
                e -> matches(e.getType(), step.near().get())).isEmpty()) {
            return false;
        }
        return step.at().isEmpty() || at(level, player.blockPosition(), step.at().get());
    }

    // ---- Once a second ----

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0
                || player.isSpectator() || !player.isAlive() || DreamEncounterManager.inDream(player)) {
            return;
        }
        WreckEncounters.visit(player, player.blockPosition(), false);
        if (enabled()) look(player);
    }

    /** Starts what can start by itself and checks the steps that are looked for. */
    public static void look(ServerPlayer player) {
        var quests = all(player);
        QuestLog log = log(player);
        if (player.tickCount % 100 == 0 || log.active.isEmpty()) {
            for (var entry : quests.entrySet()) {
                ResourceLocation id = entry.getKey().location();
                if (entry.getValue().giver().isEmpty() && available(player, id, entry.getValue())) start(player, id);
            }
        }
        var last = LAST_SEEN.put(player.getUUID(), player.position());
        double moved = last == null ? 0 : Math.min(last.distanceTo(player.position()), 60);
        for (ResourceLocation id : List.copyOf(log.active.keySet())) {
            QuestDef.Step step = step(player, id).orElse(null);
            if (step != null) look(player, id, step, log.active.get(id), moved);
        }
    }

    private static void look(ServerPlayer player, ResourceLocation id, QuestDef.Step step, QuestLog.Active active, double moved) {
        ServerLevel level = player.serverLevel();
        AvatarFight.Ending route = id.getNamespace().equals(Agartha.MOD_ID) ? AvatarFight.Ending.of(id.getPath()) : null;
        if (route != null) {
            if (!Endings.sun(level.getServer()).isEmpty()) {
                drop(player, id);
                return;
            }
            // Old saves may have reached the vigil by defending against the placeholder waves.
            if (active.step == 1 && !HeartOfTheSun.passed(player, route)) {
                active.step = active.count = 0;
                active.seen.clear();
                return;
            }
        }
        switch (step.type()) {
            case EVENT -> {
                if (route != null && HeartOfTheSun.passed(player, route)) advance(player, id);
                else if (log(player).flags.contains("witnessed:" + step.target()) && circumstances(player, step))
                    advance(player, id);
            }
            case HAVE -> {
                if (count(player, step.target()) >= step.count() && circumstances(player, step)) advance(player, id);
            }
            case VISIT -> {
                if ((step.target().isEmpty() || at(level, player.blockPosition(), step.target()))
                        && circumstances(player, step)) {
                    advance(player, id);
                }
            }
            case ADVANCEMENT -> {
                var holder = level.getServer().getAdvancements().get(ResourceLocation.parse(step.target()));
                if (holder != null && player.getAdvancements().getOrStartProgress(holder).isDone()) advance(player, id);
            }
            case TRAVEL -> {
                if (!circumstances(player, step)) return;
                active.count += (int) Math.round(moved);
                if (active.count >= step.count()) advance(player, id);
            }
            case VIGIL -> {
                if (!player.isShiftKeyDown() || !circumstances(player, step)
                        || (route != null && !HeartOfTheSun.canConfirm(player, route))) {
                    active.count = 0;
                    return;
                }
                active.count += 20;
                if (active.count >= step.count()) advance(player, id);
                else player.displayClientMessage(Component.translatable("message.agartha.quest.vigil",
                        (step.count() - active.count) / 20), true);
            }
            case ESCORT -> escort(player, id, step);
            case BOSS -> {
                // The wreck owns this encounter even if nobody is on the campaign yet.
                if (id.equals(LOST_SOUNDING)) return;
                if (circumstances(player, step) && foes(level, player, id).isEmpty()) {
                    spawnFoe(player, id, step.target(), step.foe(), step.health(), true);
                }
            }
            case DEFEND -> {
                if (circumstances(player, step) && foes(level, player, id).isEmpty()) wave(player, id, step, active);
            }
            default -> {
            }
        }
        foes(level, player, id).forEach(foe -> {
            if (foe instanceof Mob mob && mob.getTarget() == null && !player.isCreative()) mob.setTarget(player);
            ServerBossEvent bar = BARS.get(foe.getUUID());
            if (bar != null && foe instanceof LivingEntity living) {
                bar.setProgress(living.getHealth() / living.getMaxHealth());
                bar.addPlayer(player);
            }
        });
    }

    // ---- Foes and travellers ----

    private static String tag(String kind, ServerPlayer player, ResourceLocation quest) {
        return kind + quest.getPath() + "|" + player.getUUID();
    }

    private static List<Entity> tagged(ServerLevel level, ServerPlayer player, String tag) {
        return level.getEntities((Entity) null, player.getBoundingBox().inflate(FOE_RANGE),
                e -> e.isAlive() && e.getTags().contains(tag));
    }

    static List<Entity> foes(ServerLevel level, ServerPlayer player, ResourceLocation quest) {
        return tagged(level, player, tag(FOE_TAG, player, quest));
    }

    /** A spot on the ground a few blocks off, or beside the player under a roof. */
    private static BlockPos spot(ServerPlayer player, int distance) {
        ServerLevel level = player.serverLevel();
        var random = player.getRandom();
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            BlockPos base = player.blockPosition().offset((int) (Math.cos(angle) * distance), 0,
                    (int) (Math.sin(angle) * distance));
            // The neighboring chunk can still be loading when a player enters a site.
            // Hidden entities cannot be found by the following wave or escort check.
            if (!level.isPositionEntityTicking(base)) continue;
            for (int dy = 4; dy >= -6; dy--) {
                BlockPos at = base.above(dy);
                if (level.getBlockState(at.below()).isSolid() && level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                        && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) {
                    return at;
                }
            }
        }
        return player.blockPosition();
    }

    /** Whether this is a quest's boss, one with a bar. */
    public static boolean boss(Entity entity) {
        return BARS.containsKey(entity.getUUID());
    }

    private static void spawnFoe(ServerPlayer player, ResourceLocation quest, String type, Optional<String> name, float health,
            boolean bar) {
        ServerLevel level = player.serverLevel();
        var entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(type)).orElse(null);
        if (entityType == null) return;
        Entity entity = entityType.create(level);
        if (!(entity instanceof Mob mob)) return;
        BlockPos at = spot(player, bar ? 6 : 9);
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getRandom().nextFloat() * 360F, 0F);
        mob.addTag(tag(FOE_TAG, player, quest));
        mob.setPersistenceRequired();
        if (health > 0 && mob.getAttribute(Attributes.MAX_HEALTH) != null) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            mob.setHealth(health);
        }
        if (bar) {
            Component title = Component.translatable(name.orElse("quest.agartha.foe"));
            mob.setCustomName(title);
            mob.setCustomNameVisible(true);
            if (mob.getAttribute(Attributes.SCALE) != null) mob.getAttribute(Attributes.SCALE).setBaseValue(1.6);
            ServerBossEvent event = new ServerBossEvent(title, BossEvent.BossBarColor.PURPLE,
                    BossEvent.BossBarOverlay.PROGRESS);
            event.addPlayer(player);
            BARS.put(mob.getUUID(), event);
        }
        level.addFreshEntity(mob);
        if (!player.isCreative()) mob.setTarget(player);
    }

    private static boolean raid(ResourceLocation id) {
        return id.getNamespace().equals(Agartha.MOD_ID)
                && (id.getPath().equals("the_hollow_raid") || id.getPath().equals("the_raid"));
    }

    /** The next wave of a defence; {@code active.count} is how many have been sent. */
    private static void wave(ServerPlayer player, ResourceLocation id, QuestDef.Step step, QuestLog.Active active) {
        if (active.count >= step.waves().size()) {
            advance(player, id);
            return;
        }
        for (String part : step.waves().get(active.count).split(",")) {
            String[] kind = part.split("\\*");
            for (int i = 0; i < Integer.parseInt(kind[1]); i++) {
                spawnFoe(player, id, kind[0], Optional.empty(), 0F, false);
            }
        }
        if (raid(id)) {
            player.sendSystemMessage(Component.translatable("story.agartha." + id.getPath() + "." + active.count));
        }
        active.count++;
        player.displayClientMessage(Component.translatable("message.agartha.quest.wave", active.count, step.waves().size()), true);
    }

    /** Keeps the traveller being escorted at the player's side until they reach the place. */
    private static void escort(ServerPlayer player, ResourceLocation id, QuestDef.Step step) {
        ServerLevel level = player.serverLevel();
        String tag = tag(ESCORT_TAG, player, id);
        List<Entity> found = tagged(level, player, tag);
        if (found.isEmpty()) {
            if (step.items().isEmpty() || has(player, step.items())) spawnTraveller(player, step.target(), tag);
            return;
        }
        if (!(found.getFirst() instanceof Mob mob)) return;
        if (step.at().isPresent() && at(level, mob.blockPosition(), step.at().get())) {
            mob.discard();
            advance(player, id);
            return;
        }
        double distance = mob.distanceTo(player);
        if (distance > 24) {
            BlockPos at = spot(player, 3);
            mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, mob.getYRot(), 0F);
        } else if (distance > 3) {
            mob.getNavigation().moveTo(player, 1.1);
        }
    }

    /** {@code target} is an NPC profile ({@code npc:agartha:x}) or an entity id. */
    private static void spawnTraveller(ServerPlayer player, String target, String tag) {
        ServerLevel level = player.serverLevel();
        BlockPos at = spot(player, 3);
        Mob mob;
        if (target.startsWith("npc:")) {
            VaelNpc npc = AgarthaEntities.VAEL_NPC.get().create(level);
            npc.setProfile(ResourceLocation.parse(target.substring(4)));
            mob = npc;
        } else {
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(target)).orElse(null);
            if (type == null || !(type.create(level) instanceof Mob made)) return;
            mob = made;
        }
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        mob.addTag(tag);
        mob.setPersistenceRequired();
        mob.setInvulnerable(true);
        level.addFreshEntity(mob);
    }

    // ---- Events ----

    public static boolean awaitingEvent(ServerPlayer player, String target) {
        return log(player).active.keySet().stream().anyMatch(id -> step(player, id)
                .filter(s -> s.type() == QuestDef.Type.EVENT && target.equals(s.target()) && circumstances(player, s))
                .isPresent());
    }

    /** A story event ({@link QuestEvents}) happened to {@code player}. */
    static void onEvent(ServerPlayer player, String event) {
        // Unique sites may already be cleared when a player finds the corresponding record.
        if (event.equals("sunwarden_victory") || event.equals("hollow_king_victory") || event.equals("unsung_gale_victory"))
            log(player).flags.add("witnessed:" + event);
        if (!enabled()) return;
        for (ResourceLocation id : List.copyOf(log(player).active.keySet())) {
            QuestDef.Step step = step(player, id).orElse(null);
            if (step != null && step.type() == QuestDef.Type.EVENT && step.target().equals(event)
                    && circumstances(player, step)) {
                count(player, id, step, null);
            }
        }
    }

    /** One more of a counted step; {@code key}, if any, counts only once. */
    private static boolean count(ServerPlayer player, ResourceLocation id, QuestDef.Step step, Long key) {
        QuestLog.Active active = log(player).active.get(id);
        if (key != null && !active.seen.add(key)) return false;
        active.count++;
        if (id.getNamespace().equals(Agartha.MOD_ID) && id.getPath().equals("a_city_below_the_reflection")
                && step.type() == QuestDef.Type.USE)
            player.sendSystemMessage(Component.translatable("story.agartha.archive." + active.count));
        if (active.count >= step.count()) {
            advance(player, id);
        } else {
            player.displayClientMessage(Component.translatable("message.agartha.quest.count", title(id), active.count,
                    step.count()), true);
        }
        return true;
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) return;
        ServerBossEvent bar = BARS.remove(dead.getUUID());
        if (bar != null) bar.removeAllPlayers();
        if (dead instanceof DrownedWarden) {
            // A shared Warden can predate the quest. Give campaign credit or drop one physical key.
            if (!enabled() || !foeFell(level, dead, LOST_SOUNDING)) {
                dead.spawnAtLocation(new ItemStack(dev.agartha.registry.AgarthaItems.THRESHOLD_FRAGMENT.get()));
            }
        } else {
            for (String tag : dead.getTags()) {
                if (tag.startsWith(FOE_TAG)) {
                    foeFell(level, dead, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, tag.split("\\|")[1]));
                }
            }
        }
        if (!enabled() || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        for (ResourceLocation id : List.copyOf(log(player).active.keySet())) {
            QuestDef.Step step = step(player, id).orElse(null);
            if (step != null && step.type() == QuestDef.Type.KILL && matches(dead.getType(), step.target())
                    && circumstances(player, step)) {
                count(player, id, step, null);
            }
        }
    }

    /** A boss or a raider died: everyone nearby on that step shares the credit. */
    private static boolean foeFell(ServerLevel level, LivingEntity foe, ResourceLocation id) {
        boolean credited = false;
        for (ServerPlayer player : new ArrayList<>(level.players())) {
            if (player.distanceTo(foe) > FOE_RANGE) continue;
            QuestDef.Step step = step(player, id).orElse(null);
            if (step != null && step.type() == QuestDef.Type.BOSS) {
                advance(player, id);
                credited = true;
            }
        }
        return credited;
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND) return;
        boolean shell = player.getMainHandItem().is(net.minecraft.world.item.Items.NAUTILUS_SHELL);
        if (WreckEncounters.visit(player, event.getPos(), shell) && shell) {
            event.setCanceled(true);
            return;
        }
        if (!enabled()) return;
        var state = player.level().getBlockState(event.getPos());
        for (ResourceLocation id : List.copyOf(log(player).active.keySet())) {
            QuestDef.Step step = step(player, id).orElse(null);
            if (step == null || step.type() != QuestDef.Type.USE || !circumstances(player, step)) continue;
            boolean hit = step.target().startsWith("#")
                    ? state.is(TagKey.create(Registries.BLOCK, ResourceLocation.parse(step.target().substring(1))))
                    : List.of(step.target().split(",")).contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
            if (hit) count(player, id, step, event.getPos().asLong());
        }
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!enabled() || !(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND) return;
        Entity target = event.getTarget() instanceof net.neoforged.neoforge.entity.PartEntity<?> part
                ? part.getParent() : event.getTarget();
        for (ResourceLocation id : List.copyOf(log(player).active.keySet())) {
            QuestDef.Step step = step(player, id).orElse(null);
            if (step == null || step.type() != QuestDef.Type.INTERACT || !matches(target.getType(), step.target())
                    || !circumstances(player, step)) {
                continue;
            }
            QuestDef.Need need = step.items().isEmpty() ? null : step.items().getFirst();
            if (need != null && !matches(event.getItemStack(), need.item())) continue;
            QuestLog.Active active = log(player).active.get(id);
            // The same creature counts once, unless the step is about offering things to it.
            Long key = need != null ? null : target.getUUID().getLeastSignificantBits();
            if (key != null && active.seen.contains(key)) continue;
            if (need != null && !player.isCreative()) event.getItemStack().shrink(1);
            count(player, id, step, key);
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
    }
}
