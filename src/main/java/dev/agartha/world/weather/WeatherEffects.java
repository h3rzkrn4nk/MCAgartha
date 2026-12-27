package dev.agartha.world.weather;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.agartha.Agartha;
import dev.agartha.network.WeatherOrderPayload;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilRain;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** What {@link RegionalWeather} does to those out in it, and the Vril rains that fall by themselves. */
public final class WeatherEffects {
    private static final int INTERVAL = 40;
    /** A natural Vril rain: one chance in {@code CHANCE} each {@code EVERY} ticks, near someone in Agartha. */
    private static final int RAIN_EVERY = 1200, RAIN_CHANCE = 45, RAIN_LENGTH = 2400, RAIN_OFFSET = 48;
    private static final double FOG_SIGHT = 0.6;

    private WeatherEffects() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(WeatherEffects::onLevelTick);
        NeoForge.EVENT_BUS.addListener(WeatherEffects::onVisibility);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> RegionalWeather.clearForced());
    }

    public static float at(RegionalWeather.Kind kind, Level level, BlockPos pos) {
        if (!level.dimension().equals(Agartha.AGARTHA_LEVEL)) return 0;
        float strength = RegionalWeather.strength(kind, level.getGameTime(), level.getOverworldClockTime());
        if (strength <= 0) return 0;
        return level.getBiome(pos).unwrapKey().filter(key -> key.identifier().getNamespace().equals(Agartha.MOD_ID)
                && kind.biomes.contains(key.identifier().getPath())).isPresent() ? strength : 0;
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Agartha.AGARTHA_LEVEL)) return;
        long now = level.getGameTime();
        if (now % INTERVAL == 0) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && level.canSeeSky(player.blockPosition().above())) outside(level, player);
            }
        }
        if (now % RAIN_EVERY == 0 && !level.players().isEmpty() && level.getRandom().nextInt(RAIN_CHANCE) == 0) {
            ServerPlayer player = level.players().get(level.getRandom().nextInt(level.players().size()));
            BlockPos centre = player.blockPosition().offset(level.getRandom().nextInt(2 * RAIN_OFFSET + 1) - RAIN_OFFSET, 0,
                    level.getRandom().nextInt(2 * RAIN_OFFSET + 1) - RAIN_OFFSET);
            if (level.canSeeSky(player.blockPosition().above()) && !VrilRain.near(level, centre, VrilBalance.RAIN_SPACING)) {
                VrilRain.start(level, centre, RAIN_LENGTH, VrilBalance.RAIN_RADIUS);
                player.sendOverlayMessage(Component.translatable("message.agartha.weather.vril_rain"));
            }
        }
    }

    private static void outside(ServerLevel level, ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        if (at(RegionalWeather.Kind.ASH_FALL, level, pos) > 0.5F && player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                && !player.getAbilities().instabuild) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 3 * INTERVAL, 0, true, true));
        }
        float aurora = at(RegionalWeather.Kind.AURORA, level, pos);
        if (aurora > 0) {
            VrilData data = Spells.data(player);
            if (data.vril() < data.maxVril() && !data.burntOut()) {
                data.setVril(data.vril() + aurora * VrilBalance.RAIN_VRIL_PER_SECOND * INTERVAL / 20F);
                Spells.sync(player);
            }
        }
    }

    private static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        var hidden = event.getEntity();
        if (hidden instanceof ServerPlayer && at(RegionalWeather.Kind.FOG_BANK, hidden.level(), hidden.blockPosition()) > 0.5F) {
            event.modifyVisibility(FOG_SIGHT);
        }
    }

    /** {@code /agartha weather <kind> start [seconds] | stop}: for testing and for building scenes. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        var root = Commands.literal("weather");
        for (RegionalWeather.Kind kind : RegionalWeather.Kind.values()) {
            root.then(Commands.literal(kind.id())
                    .then(Commands.literal("start").executes(c -> order(c.getSource(), kind, true, 300))
                            .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 86_400))
                                    .executes(c -> order(c.getSource(), kind, true, IntegerArgumentType.getInteger(c, "seconds")))))
                    .then(Commands.literal("stop").executes(c -> order(c.getSource(), kind, false, 1200))));
        }
        return root;
    }

    private static int order(CommandSourceStack source, RegionalWeather.Kind kind, boolean on, int seconds) {
        long until = source.getLevel().getGameTime() + seconds * 20L;
        RegionalWeather.force(kind, on, until);
        PacketDistributor.sendToAllPlayers(new WeatherOrderPayload(kind.ordinal(), on, until));
        source.sendSuccess(() -> Component.translatable("command.agartha.weather." + (on ? "start" : "stop"),
                Component.translatable("weather.agartha." + kind.id()), seconds), true);
        return 1;
    }
}
