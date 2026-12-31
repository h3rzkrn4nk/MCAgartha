package dev.agartha.compat.jade;

import dev.agartha.entity.wildlife.LandWildlife;
import dev.agartha.entity.wildlife.WildlifeKind;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilCrystalBlock;
import dev.agartha.vril.WayshrineBlock;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** The lines Agartha adds to Jade's tooltips. Client only. */
final class JadeLines {
    private JadeLines() {
    }

    /** Lit or dormant, and how many Kindlings are left: the header of the shrine's own screen. */
    enum Shrine implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            BlockState state = accessor.getBlockState();
            Component lit = Component.translatable(state.getValue(WayshrineBlock.LIT)
                    ? "screen.agartha.wayshrine.kindled" : "screen.agartha.wayshrine.dormant");
            tooltip.add(WayshrineBlock.unlimited(state) ? Component.translatable("screen.agartha.wayshrine.state_unlimited", lit)
                    : !WayshrineBlock.limitRolled(state) ? Component.translatable("screen.agartha.wayshrine.state_unknown", lit)
                    : Component.translatable("screen.agartha.wayshrine.state_left", lit, WayshrineBlock.kindlingsLeft(state)));
        }

        @Override
        public ResourceLocation getUid() {
            return AgarthaJadePlugin.SHRINE;
        }
    }

    enum Crystal implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            tooltip.add(Component.translatable("jade.agartha.crystal", accessor.getBlockState().getValue(VrilCrystalBlock.CHARGE),
                    VrilBalance.CRYSTAL_MAX_CHARGE));
        }

        @Override
        public ResourceLocation getUid() {
            return AgarthaJadePlugin.CRYSTAL;
        }
    }

    enum Harvest implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (!(accessor.getEntity() instanceof LandWildlife animal) || animal.isBaby()
                    || animal.kind().tool == WildlifeKind.Tool.NONE) return;
            // Nothing to say until the server has answered, or if it runs without Jade.
            if (accessor.getServerData().contains(AgarthaJadePlugin.REGROW)) {
                int ticks = accessor.getServerData().getInt(AgarthaJadePlugin.REGROW);
                if (ticks > 0) {
                    int seconds = (ticks + 19) / 20;
                    tooltip.add(Component.translatable("jade.agartha.harvest.growing",
                            String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)));
                } else {
                    tooltip.add(Component.translatable("jade.agartha.harvest.ready", Component.translatable(
                            "jade.agartha.harvest.tool." + animal.kind().tool.name().toLowerCase(Locale.ROOT))));
                }
            }
        }

        @Override
        public ResourceLocation getUid() {
            return AgarthaJadePlugin.HARVEST;
        }
    }
}
