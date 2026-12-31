package dev.agartha.npc;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;
import dev.agartha.Agartha;
import dev.agartha.vril.Faction;
import dev.agartha.vril.Spells;
import dev.agartha.vril.Standing;
import dev.agartha.vril.VrilBalance;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import javax.annotation.Nullable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;

/**
 * A Vael NPC (design §11, §15.7): a person defined by an {@link NpcProfile} (name, skin,
 * dialogue). They can't be pushed, never despawn, keep near the spot they were placed and turn to
 * talk when used ({@link Dialogues#open}). Essential people can't be hurt either; the rest can,
 * and harming or killing one costs standing with their people.
 */
public final class VaelNpc extends PathfinderMob implements GeoEntity, Merchant {
    private static final EntityDataAccessor<String> TEXTURE =
            SynchedEntityData.defineId(VaelNpc.class, EntityDataSerializers.STRING);
    /** Crouched in a corner while raiders are about. */
    private static final EntityDataAccessor<Boolean> COWERING =
            SynchedEntityData.defineId(VaelNpc.class, EntityDataSerializers.BOOLEAN);
    /** How far a Vael NPC strays from where it was placed. */
    public static final int HOME_RADIUS = 5;
    public static final ResourceLocation DEFAULT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/npc/keeper.png");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation INTERACT = RawAnimation.begin().thenPlay("misc.interact");
    private static final RawAnimation POINT = RawAnimation.begin().thenPlay("misc.point");
    private static final RawAnimation COWER = RawAnimation.begin().thenLoop("misc.cower");
    /** How far from home a raid may drive someone, and the share of a raider's blow that gets through: they are no fighters. */
    private static final int FLIGHT_RANGE = 48;
    /** With a raider right behind them: hardly faster than the raider, so that they need help, or luck. */
    private static final double FLIGHT_SPEED = 1.3;
    private static final float RAIDER_DAMAGE = 0.5F;
    /** How long an NPC keeps pointing after the conversation that asked for the way ends. */
    static final int POINT_LINGER_TICKS = 200;
    private static final int TRADE_STANDING = 2;
    private static final int HARM_COOLDOWN_TICKS = 200;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private ResourceLocation profile = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "keeper");
    /** Game time until which the NPC stands still, facing whoever it talks to. */
    private long talkingUntil;
    /** Game time until which the NPC points at {@link #pointYaw}; held while the conversation lasts. */
    private long pointingUntil;
    private float pointYaw;
    /** The skin and name this NPC drew from a generic profile; empty for named people. */
    private String skin = "";
    private String givenName = "";
    private @Nullable Player tradingPlayer;
    private MerchantOffers offers = new MerchantOffers();
    /** Which row of the trade table each shown offer is. */
    private final List<Integer> offerRows = new ArrayList<>();
    /** Uses of each table row since {@link #restockDay}. */
    private int[] used = new int[0];
    /** Demand on each table row (NpcTrades.price): rises after a sold-out day, falls after one with stock left. */
    private int[] demand = new int[0];
    private long restockDay;
    /** Unharmable. Holds until a known, non-essential profile says otherwise. */
    private boolean essential = true;
    /** How far this one usually strays from home, while a raid lets them run further; -1 in peace. */
    private int peaceRange = -1;
    /** Where they hide, or are running to. */
    private @Nullable BlockPos refuge;
    /** Game time before which further blows on this NPC cost no more standing. */
    private long harmCountedUntil;

    public VaelNpc(EntityType<? extends VaelNpc> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TEXTURE, DEFAULT_TEXTURE.toString());
        builder.define(COWERING, false);
    }

    public ResourceLocation profile() {
        return profile;
    }

    /** Becomes {@code id}: takes its name and skin (server side). */
    public void setProfile(ResourceLocation id) {
        setProfile(id, null);
    }

    /** As {@link #setProfile(ResourceLocation)}, with a name of their own instead of one the profile draws. */
    public void setProfile(ResourceLocation id, @Nullable String fixedName) {
        this.profile = id;
        this.skin = "";
        this.givenName = "";
        this.used = new int[0];
        if (level() instanceof ServerLevel level) NpcRegistries.profile(level, id).ifPresent(p -> {
            if (!p.textures().isEmpty()) {
                skin = p.textures().get(getRandom().nextInt(p.textures().size())).toString();
            }
            if (!p.names().isEmpty()) {
                givenName = fixedName == null ? p.names().get(getRandom().nextInt(p.names().size())) : fixedName;
                AttributeInstance scale = getAttribute(Attributes.SCALE);
                if (scale != null) scale.setBaseValue(0.93 + getRandom().nextDouble() * 0.12);
            }
        });
        applyProfile();
    }

    /** The people this NPC belongs to, if any. */
    public @Nullable Faction faction(ServerLevel level) {
        return NpcRegistries.profile(level, profile).flatMap(NpcProfile::faction).orElse(null);
    }

    /** Whether messages call this NPC "she": by the name it drew, or by its profile. */
    public boolean isFemale() {
        return level() instanceof ServerLevel level && NpcRegistries.profile(level, profile)
                .map(p -> givenName.isEmpty() ? p.female() : p.femaleNames().contains(givenName)).orElse(false);
    }

    /** The name without the faction colour, as the dialogue panel and trade screen show it. */
    Component plainName(NpcProfile p) {
        return givenName.isEmpty() ? p.name() : Component.literal(givenName);
    }

    private void applyProfile() {
        if (!(level() instanceof ServerLevel level)) return;
        NpcRegistries.profile(level, profile).ifPresentOrElse(p -> {
            essential = p.essential();
            setInvulnerable(essential); // also lifts the flag saved by versions where nobody could be hurt
            setCustomName(p.faction().<Component>map(faction -> plainName(p).copy().withStyle(colour(faction)))
                    .orElseGet(() -> plainName(p)));
            setCustomNameVisible(true);
            entityData.set(TEXTURE, skin.isEmpty() ? p.texture().toString() : skin);
        }, () -> Agartha.LOGGER.warn("Vael NPC {} has an unknown profile {}", getUUID(), profile));
    }

    private static ChatFormatting colour(Faction faction) {
        return switch (faction) {
            case KEEPERS -> ChatFormatting.GOLD;
            case HOLLOWED -> ChatFormatting.LIGHT_PURPLE;
            case WAYFARERS -> ChatFormatting.GREEN;
            case SEEKERS -> ChatFormatting.AQUA;
        };
    }

    /** The skin to draw. */
    public ResourceLocation texture() {
        ResourceLocation id = ResourceLocation.tryParse(entityData.get(TEXTURE));
        return id == null ? DEFAULT_TEXTURE : id;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.8));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Monster.class, HamletRaids::raider, 6F, 1.15, FLIGHT_SPEED, entity -> true) {
            @Override
            public boolean canUse() {
                return peaceRange >= 0 && super.canUse();
            }
        });
        goalSelector.addGoal(3, new ShelterGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5, 0.002F) {
            @Override
            public boolean canUse() {
                return !isTalking() && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    /** Whether raiders can do this one any harm. */
    boolean harmable() {
        return !essential;
    }

    /** Raises an arm, toward {@code whom} if anyone. */
    void callOut(@Nullable Entity whom) {
        if (whom != null) getLookControl().setLookAt(whom);
        triggerAnim("interact", "greet");
    }

    boolean cowering() {
        return entityData.get(COWERING);
    }

    private void cower(boolean down) {
        if (cowering() != down) entityData.set(COWERING, down);
    }

    /** From the alarm bell until the raid is over: off into a house, through its door, and down in a corner. Then back home. */
    private final class ShelterGoal extends Goal {
        private static final int SEARCHES = 4, HOMEWARD_TRIES = 40;
        private final Set<BlockPos> unreachable = new HashSet<>();
        private int wait, homeward;

        ShelterGoal() {
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (--wait > 0 || !(level() instanceof ServerLevel level)) return false;
            wait = reducedTickDelay(20);
            HamletRaids.Raid raid = HamletRaids.threat(level, blockPosition());
            if (raid == null) return peaceRange >= 0;
            // Before the raiders come there is time to finish a trade or a talk.
            return raid.phase != HamletRaids.Phase.WARNING || tradingPlayer == null && !Dialogues.inConversation(VaelNpc.this);
        }

        @Override
        public boolean canContinueToUse() {
            return level() instanceof ServerLevel level && (peaceRange >= 0 || HamletRaids.threat(level, blockPosition()) != null);
        }

        @Override
        public void start() {
            wait = homeward = 0;
            if (peaceRange < 0) {
                peaceRange = hasRestriction() ? (int) getRestrictRadius() : HOME_RADIUS;
                // They run about their settlement, not off into the wilds with the raiders behind them.
                HamletRaids.Raid raid = level() instanceof ServerLevel level ? HamletRaids.threat(level, blockPosition()) : null;
                restrictTo(hasRestriction() ? getRestrictCenter() : blockPosition(), raid == null ? FLIGHT_RANGE : raid.site.perimeter + 6);
            }
            doors(true);
        }

        @Override
        public void stop() {
            cower(false);
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (--wait > 0 || !(level() instanceof ServerLevel level)) return;
            wait = adjustedTickDelay(10);
            HamletRaids.Raid raid = HamletRaids.threat(level, blockPosition());
            if (raid == null) goHome();
            else hide(level, raid);
        }

        private void hide(ServerLevel level, HamletRaids.Raid raid) {
            if (raid.phase == HamletRaids.Phase.ATTACK && tradingPlayer != null) tradingPlayer.closeContainer();
            if (refuge != null && refuge.closerToCenterThan(position(), 1.3)) {
                getNavigation().stop();
                cower(true);
                return;
            }
            cower(false);
            if (refuge != null && !getNavigation().isDone()) return;
            Path way = refuge == null ? null : getNavigation().createPath(refuge, 0);
            if (way == null || !way.canReach()) way = search(level, raid);
            if (way != null) getNavigation().moveTo(way, 1.7);
            // Nowhere to go: down where they are.
            else cower(true);
        }

        /** The nearest free corner that can be walked to. */
        private @Nullable Path search(ServerLevel level, HamletRaids.Raid raid) {
            if (refuge != null) unreachable.add(refuge);
            refuge = null;
            List<BlockPos> taken = level.getEntitiesOfClass(VaelNpc.class, new AABB(raid.center).inflate(FLIGHT_RANGE),
                    npc -> npc != VaelNpc.this && npc.refuge != null).stream().map(npc -> npc.refuge).toList();
            List<BlockPos> free = raid.shelters(level).stream()
                    .filter(pos -> !unreachable.contains(pos) && taken.stream().noneMatch(other -> other.closerThan(pos, 1.5)))
                    .sorted(Comparator.comparingDouble(pos -> pos.distToCenterSqr(position()))).limit(SEARCHES).toList();
            // Everything was tried once: the way may be free by now.
            if (free.isEmpty()) unreachable.clear();
            for (BlockPos pos : free) {
                Path way = getNavigation().createPath(pos, 0);
                if (way != null && way.canReach()) {
                    refuge = pos;
                    return way;
                }
                unreachable.add(pos);
            }
            return null;
        }

        private void goHome() {
            cower(false);
            refuge = null;
            unreachable.clear();
            BlockPos home = getRestrictCenter();
            if (home.closerToCenterThan(position(), 2) || ++homeward > HOMEWARD_TRIES) {
                restrictTo(home, peaceRange);
                peaceRange = -1;
                doors(false);
            } else if (getNavigation().isDone()) {
                getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.1);
            }
        }
    }

    /** In peace the doors keep everyone near where they belong. */
    private void doors(boolean open) {
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(open);
        // In 1.21.1 a mob plans its way as far as it follows.
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(open ? FLIGHT_RANGE : 16);
    }

    private boolean isTalking() {
        return tradingPlayer != null || level().getGameTime() < talkingUntil || isPointing();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        getNavigation().stop();
        getLookControl().setLookAt(player);
        talkingUntil = level().getGameTime() + 200;
        triggerAnim("interact", "greet");
        playSound(voice("greet"), 1.0F, getVoicePitch());
        Dialogues.open(serverPlayer, this);
        return InteractionResult.SUCCESS;
    }

    // ---- Trading ----

    /** Opens the barter screen for {@code player}, if this NPC trades and will deal with them. */
    public void openTrade(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        NpcProfile p = NpcRegistries.profile(level, profile).orElse(null);
        if (p == null) return;
        NpcTrades table = p.trades().flatMap(id -> NpcRegistries.trades(level, id)).orElse(null);
        if (table == null) return;
        Faction.Level standing = p.faction()
                .map(faction -> Standing.level(Spells.data(player), faction))
                .orElse(Faction.Level.NEUTRAL);
        if (standing.compareTo(Faction.Level.NEUTRAL) < 0) {
            playSound(voice("refuse"), 1.0F, getVoicePitch());
            player.displayClientMessage(Component.translatable("message.agartha.trade.refused" + (isFemale() ? ".she" : ".he")), true);
            return;
        }
        if (tradingPlayer != null && tradingPlayer != player) {
            player.displayClientMessage(Component.translatable("message.agartha.trade.busy" + (isFemale() ? ".she" : ".he")), true);
            return;
        }
        prepareOffers(player, table, standing, level.getGameTime() / 24000L);
        setTradingPlayer(player);
        openTradingScreen(player, plainName(p), 1);
    }

    /** The offers out today. Stock refills each morning; an offer that sold out costs more the next day
     *  (NpcTrades.price). With reputation on, standing gates rows and the Revered pay a quarter less. */
    private void prepareOffers(ServerPlayer player, NpcTrades table, Faction.Level standing, long day) {
        int rows = table.offers().size();
        if (demand.length != rows) demand = new int[rows];
        if (used.length != rows) {
            used = new int[rows];
            restockDay = day;
        } else if (day != restockDay) {
            for (int row = 0; row < rows; row++)
                demand[row] = NpcTrades.nextDemand(demand[row], used[row] >= table.offers().get(row).maxUses());
            used = new int[rows];
            restockDay = day;
        }
        offers = new MerchantOffers();
        offerRows.clear();
        // What a finished quest unlocks is always out, on top of the day's stock.
        List<Integer> available = stock(table, standing, day);
        for (int row = 0; row < table.offers().size(); row++) {
            var offer = table.offers().get(row);
            if (offer.standing().compareTo(standing) <= 0
                    && offer.quest().filter(dev.agartha.quest.Quests.log(player).done::containsKey).isPresent()) available.add(row);
        }
        HamletRaids.Raid raid = HamletRaids.home(player.serverLevel(), this);
        boolean grateful = raid != null && raid.grateful(player.level().getGameTime());
        for (int row : available) {
            NpcTrades.Offer offer = table.offers().get(row);
            // What the NPC sells gets dearer with demand; what it buys (for emeralds) keeps its price.
            boolean buying = offer.result().is(net.minecraft.world.item.Items.EMERALD);
            int price = buying ? offer.cost().count() : NpcTrades.price(offer.cost().count(), demand[row]);
            if (standing == Faction.Level.REVERED) price = (price * 3 + 3) / 4;
            if (grateful) price = Math.max(1, price * 3 / 4);
            offers.add(new MerchantOffer(offer.cost().of(price), offer.costB().map(b -> b.of(b.count())),
                    offer.result().copy(), used[row], offer.maxUses(), 0, 0F));
            offerRows.add(row);
        }
    }

    /** The rows this NPC has out today: every offer its standing allows (all, with reputation off); a rotating
     *  table shows about three in five of them, at least one. */
    private List<Integer> stock(NpcTrades table, Faction.Level standing, long day) {
        List<Integer> stock = new ArrayList<>();
        for (Faction.Level tier : Faction.Level.values()) {
            if (dev.agartha.vril.Standing.enabled() && tier.compareTo(standing) > 0) break;
            List<Integer> rows = new ArrayList<>();
            for (int row = 0; row < table.offers().size(); row++) {
                if (table.offers().get(row).quest().isEmpty() && table.offers().get(row).standing() == tier) rows.add(row);
            }
            if (rows.isEmpty()) continue;
            int keep = table.rotating() ? Math.max(1, Math.round(rows.size() * 0.6F)) : rows.size();
            RandomSource random = dice(day, -1 - tier.ordinal());
            while (rows.size() > keep) rows.remove(random.nextInt(rows.size()));
            stock.addAll(rows);
        }
        return stock;
    }

    /** The same rolls for this NPC all day, so reopening the screen changes nothing. */
    private RandomSource dice(long day, int salt) {
        return RandomSource.create(getUUID().getLeastSignificantBits() + day * 0x9E3779B97F4A7C15L + salt * 341873128712L);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        this.tradingPlayer = player;
    }

    @Override
    public @Nullable Player getTradingPlayer() {
        return tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        int shown = offers.indexOf(offer);
        if (shown >= 0 && shown < offerRows.size()) used[offerRows.get(shown)] = offer.getUses();
        if (tradingPlayer instanceof ServerPlayer player) {
            // A first trade of the day with the Wayfarers' people is remembered well.
            boolean wayfarer = NpcRegistries.profile(player.serverLevel(), profile).flatMap(NpcProfile::faction)
                    .filter(faction -> faction == Faction.WAYFARERS).isPresent();
            if (wayfarer && NpcSpawner.get(player.level().getServer().overworld())
                    .firstTradeOfDay(player.getUUID(), player.level().getGameTime() / 24000L)) {
                Standing.change(player, Faction.WAYFARERS, TRADE_STANDING);
                Spells.sync(player);
            }
        }
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    void sayFarewell() {
        playSound(voice("farewell"), 1.0F, getVoicePitch());
    }

    private SoundEvent voice(String sound) {
        return dev.agartha.registry.AgarthaSounds.voice(isFemale() ? "vael_woman" : "vael_man", sound);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isSleeping() ? null : voice("ambient");
    }

    /** Settlements are crowded, so each of the Vael speaks up only now and then. */
    @Override
    public int getAmbientSoundInterval() {
        return 1200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return voice("hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return voice("death");
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return voice("accept");
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide();
    }

    public boolean stillValid(Player player) {
        return tradingPlayer == player && isAlive()
                && distanceToSqr(player) <= Dialogues.TALK_RANGE * Dialogues.TALK_RANGE;
    }

    /** Turns toward ({@code x}, {@code z}) and holds an arm out that way while the conversation
     *  lasts and for {@link #POINT_LINGER_TICKS} after it ends. */
    public void pointAt(double x, double z) {
        pointYaw = (float) (Math.toDegrees(Math.atan2(z - getZ(), x - getX())) - 90.0);
        pointingUntil = Long.MAX_VALUE;
        getNavigation().stop();
        triggerAnim("interact", "point");
    }

    /** Lowers the arm at once (the player asked about something else). */
    public void stopPointing() {
        // Not isPointing(): once the time is up that is already false, and the arm would stay out.
        if (pointingUntil == 0) return;
        pointingUntil = 0;
        stopTriggeredAnim("interact", "point");
    }

    private boolean isPointing() {
        return level().getGameTime() < pointingUntil;
    }

    @Override
    public void tick() {
        super.tick();
        if (pointingUntil != 0 && !isPointing()) stopPointing();
        if (pointingUntil == Long.MAX_VALUE && !Dialogues.inConversation(this))
            pointingUntil = level().getGameTime() + POINT_LINGER_TICKS;
        if (isPointing()) {
            // Override the look goals: body and head face the way she points.
            setYRot(pointYaw);
            setYBodyRot(pointYaw);
            setYHeadRot(pointYaw);
            setXRot(0);
            return;
        }
        if (isTalking() && level() instanceof ServerLevel level) {
            Player near = level.getNearestPlayer(this, 6.0);
            if (near != null) getLookControl().setLookAt(near);
        }
    }

    /** Only the void and commands remove an essential Vael NPC. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (essential) return !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
        return super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() != null && HamletRaids.raider(source.getEntity())) amount *= RAIDER_DAMAGE;
        boolean hurt = super.hurt(source, amount);
        // A killing blow is paid for in die(); a flurry of hits counts once.
        if (hurt && !isDeadOrDying() && level() instanceof ServerLevel level && level.getGameTime() >= harmCountedUntil
                && source.getEntity() instanceof ServerPlayer player) {
            harmCountedUntil = level.getGameTime() + HARM_COOLDOWN_TICKS;
            answerHarm(level, player, VrilBalance.STANDING_HARM_PERSON);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && source.getEntity() instanceof ServerPlayer player) {
            answerHarm(level, player, VrilBalance.STANDING_KILL_PERSON);
            NpcRegistries.profile(level, profile).ifPresent(p -> p.mournedBy().forEach(faction -> {
                if (Standing.harm(player, faction, VrilBalance.STANDING_KILL_PERSON)) Spells.sync(player);
            }));
        }
    }

    private void answerHarm(ServerLevel level, ServerPlayer player, int delta) {
        Faction faction = faction(level);
        if (faction != null && Standing.harm(player, faction, delta)) Spells.sync(player);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.putString("profile", profile.toString());
        output.putString("skin", skin);
        output.putString("given_name", givenName);
        tag.putIntArray("trade_uses", used);
        tag.putIntArray("trade_demand", demand);
        output.putLong("trade_day", restockDay);
        // 1.21.1 does not save a mob's home, as 26.1.2 does.
        if (hasRestriction()) {
            tag.putLong("home", getRestrictCenter().asLong());
            tag.putInt("home_radius", (int) getRestrictRadius());
        }
        output.putInt("peace_range", peaceRange);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        ResourceLocation saved = ResourceLocation.tryParse(input.getStringOr("profile", ""));
        if (saved != null) profile = saved;
        skin = input.getStringOr("skin", "");
        givenName = input.getStringOr("given_name", "");
        used = tag.getIntArray("trade_uses");
        demand = tag.getIntArray("trade_demand");
        restockDay = input.getLongOr("trade_day", 0L);
        // Without one, from before homes were saved: where it stands.
        restrictTo(tag.contains("home") ? net.minecraft.core.BlockPos.of(tag.getLong("home")) : blockPosition(),
                tag.contains("home_radius") ? tag.getInt("home_radius") : HOME_RADIUS);
        peaceRange = input.getIntOr("peace_range", -1);
        if (peaceRange >= 0) doors(true);
        applyProfile();
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<VaelNpc>(this, "move", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : cowering() ? COWER : IDLE)));
        controllers.add(new AnimationController<VaelNpc>(this, "interact", 2, test -> PlayState.STOP)
                .triggerableAnim("greet", INTERACT)
                .triggerableAnim("point", POINT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
