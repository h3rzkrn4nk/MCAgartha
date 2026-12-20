package dev.agartha.client;

import dev.agartha.climbing.Climbing;
import dev.agartha.climbing.IronPitonBlock;
import dev.agartha.climbing.RopeClip;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaItems;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Additional end-to-end cases. World edits only arrange fixtures; actions use client packets. */
final class ClimbingLiveScenarios {
    private final BiConsumer<Boolean, String> check;
    private final Consumer<String> capture;
    private final boolean gearOnly = Boolean.parseBoolean(System.getenv("AGARTHA_CLIMBING_GEAR_ONLY"));
    int phase = -1, ticks;
    boolean done;
    private volatile boolean ready;
    private boolean reopening, reloading, respawning, respawned, disconnecting;
    private volatile boolean reloadComplete;
    private int sequence = 10_000, previousEntityId;
    private double startY;
    private float beforeStamina;
    private int beforeRope, beforePitons;
    private UUID id;
    private long phaseStarted;
    private String previousScreen = "";
    private final BlockPos anchor = new BlockPos(0, 115, 0);

    ClimbingLiveScenarios(BiConsumer<Boolean, String> check, Consumer<String> capture) {
        this.check = check;
        this.capture = capture;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.Clone.class, event -> respawned = true);
        configure(17);
    }

    void tick(Minecraft mc) {
        if (disconnecting) return;
        String screen = mc.screen == null ? "none" : mc.screen.getClass().getSimpleName();
        if (!screen.equals(previousScreen)) {
            dev.agartha.Agartha.LOGGER.info("[ClimbingLiveScenarios] phase={} screen={}", phase, screen);
            previousScreen = screen;
        }
        if (System.currentTimeMillis() - phaseStarted > 180_000) {
            check.accept(false, "scenario timeout " + phase); done = true; return;
        }
        if (phase == 13 && reopening) {
            if (mc.screen instanceof TitleScreen) {
                reopening = false;
                mc.createWorldOpenFlows().openWorld("climbing_live_check", () -> {
                    check.accept(false, "reconnect world open cancelled"); done = true;
                });
            }
            return;
        }
        if (phase == 16 && respawning && mc.player != null && !mc.player.isAlive()) {
            mc.player.respawn();
            respawning = false;
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.screen != null || !ready) return;
        ticks++;
        if (ticks == 1) { mc.player.setDeltaMovement(Vec3.ZERO); mc.player.resetFallDistance(); }
        if (!mc.player.isAlive()) { check.accept(false, "extended scenario death " + phase); done = true; return; }
        if (phase >= 17) {
            gearInteractions(mc);
            return;
        }
        if (phase <= 6) {
            if (ticks == 8) startY = mc.player.getY();
            if (ticks == 15) {
                boolean gripping = phase <= 2;
                check.accept(Climbing.gripsWall(mc.player) == gripping, "grip matrix " + gripName() + " contact");
                check.accept(Climbing.axeClimbInput(mc.player) == (phase == 2 || phase == 6), "grip matrix " + gripName() + " swing input");
                check.accept(gripping ? Math.abs(mc.player.getY() - startY) < .05 : startY - mc.player.getY() > .5,
                        "grip matrix " + gripName() + " physical hold/release");
                configure(phase + 1);
            }
            return;
        }
        if (ticks == 30 && (phase == 8 || phase >= 12)) server(p -> {
            p.teleportTo(p.serverLevel(), .5, 113.1, .5, -90, 0);
            p.resetFallDistance();
        });
        switch (phase) {
            case 7 -> swings(mc);
            case 8 -> clipping(mc);
            case 9 -> placement(mc);
            case 10, 11 -> anchors(mc);
            case 12 -> recovery(mc);
            case 13 -> reconnect(mc);
            case 14 -> reload(mc);
            case 15 -> dimensions(mc);
            case 16 -> death(mc);
            default -> { }
        }
    }

    /** The normal Minecraft use-key dispatcher, including input events and both hands. */
    private void rightClick(Minecraft mc, BlockPos pos, boolean hold) {
        var previous = mc.hitResult;
        Direction face = phase == 28 ? Direction.SOUTH : Direction.WEST;
        mc.hitResult = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, .25), face, pos, false);
        mc.options.keyUse.setDown(hold);
        try {
            var use = Minecraft.class.getDeclaredMethod("startUseItem");
            use.setAccessible(true);
            use.invoke(mc);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot dispatch live right-click", e);
        } finally {
            mc.hitResult = previous;
        }
    }

    private BlockPos gearTarget() {
        return switch (phase) {
            case 23 -> new BlockPos(0, 112, 2);
            case 24 -> new BlockPos(0, 112, 1);
            case 25 -> new BlockPos(0, 112, 0);
            case 28, 29 -> new BlockPos(0, 111, 0);
            default -> anchor.below(3);
        };
    }

    private void gearInteractions(Minecraft mc) {
        if (phase == 26) {
            if (ticks == 25) {
                check.accept(RopeClip.clipped(mc.player) && !Climbing.onRope(mc.player), "live free descent starts clipped off fixed rope");
                startY = mc.player.getY();
                mc.options.keyShift.setDown(true);
            }
            if (ticks == 155) {
                mc.options.keyShift.setDown(false);
                check.accept(startY - mc.player.getY() > 10, "live clipped free descent exceeds eight lengths");
                check.accept(RopeClip.ropeOut(mc.player) > 8 && RopeClip.clipped(mc.player), "live long descent pays out rope without unclipping");
                check.accept(accounted(mc) == 32, "live long descent conserves rope");
                capture.accept("long-free-descent");
                configure(27);
            }
            return;
        }
        if (phase == 27) {
            if (ticks == 25) {
                check.accept(Climbing.gearHang(mc.player) && !Climbing.axeClimbInput(mc.player), "paired axes plus offhand piton reserve gear hand");
                startY = mc.player.getY();
                mc.options.keyShift.setDown(true);
            }
            if (ticks == 55) {
                check.accept(Math.abs(mc.player.getY() - startY) < .1, "paired axes plus offhand piton prevent descent");
                server(p -> p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Climbing.ropeItem(), 8)));
            }
            if (ticks == 85) {
                check.accept(Climbing.gearHang(mc.player) && !Climbing.axeClimbInput(mc.player), "paired axes plus offhand rope reserve gear hand");
                check.accept(Math.abs(mc.player.getY() - startY) < .1, "paired axes plus offhand rope prevent descent");
                server(p -> p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY));
                startY = mc.player.getY();
            }
            if (ticks == 105) {
                check.accept(startY - mc.player.getY() > .5, "stowing offhand gear resumes paired-axe descent");
                mc.options.keyShift.setDown(false);
                configure(28);
            }
            return;
        }
        BlockPos target = gearTarget();
        boolean piton = phase == 17 || phase == 18 || phase == 23 || phase == 28;
        BlockPos placement = phase == 28 ? target.south() : target.relative(Direction.WEST);
        String name = switch (phase) {
            case 17 -> "main-hand piton into vertical rope";
            case 18 -> "offhand piton with paired axes into vertical rope";
            case 19 -> "main-hand rope extends vertical rope";
            case 20 -> "offhand rope with single axe extends vertical rope";
            case 21 -> "offhand rope with paired axes extends vertical rope";
            case 22 -> "empty-hand retrieval beside rough rock";
            case 23 -> "offhand piton into traverse";
            case 24 -> "main-hand rope extends traverse";
            case 25 -> "offhand rope with paired axes on bare anchor";
            case 28 -> "piton placement beside another piton";
            case 29 -> "empty-hand piton turn beside rough rock";
            default -> throw new IllegalStateException("unknown gear scenario " + phase);
        };
        if (ticks == 25) {
            check.accept(phase == 25 || phase == 28 || phase == 29 ? mc.level.getBlockState(target).is(AgarthaBlocks.IRON_PITON.get())
                    : mc.level.getBlockState(target).is(Climbing.ropeBlock()), name + " fixture ready");
            beforeRope = mc.player.getInventory().countItem(Climbing.ropeItem());
            beforePitons = mc.player.getInventory().countItem(AgarthaBlocks.IRON_PITON.get().asItem());
            rightClick(mc, target, piton);
        }
        if (piton && ticks == 30) {
            check.accept(placement.equals(dev.agartha.climbing.IronPitonItem.turningAt(mc.player)), name + " begins timed setting");
            check.accept(phase == 28 ? mc.level.getBlockState(target).is(AgarthaBlocks.IRON_PITON.get())
                    : mc.level.getBlockState(target).is(Climbing.ropeBlock()), name + " existing block remains during setting");
        }
        if (ticks == 43) mc.options.keyUse.setDown(false);
        if (ticks == 55) {
            int rope = mc.player.getInventory().countItem(Climbing.ropeItem());
            dev.agartha.Agartha.LOGGER.info("[ClimbingLiveGear] {} inventory rope={} -> {} main={} off={} target={} extra={}",
                    name, beforeRope, rope, mc.player.getMainHandItem(), mc.player.getOffhandItem(), mc.level.getBlockState(target),
                    mc.level.getBlockState(phase == 24 ? new BlockPos(0, 112, 4) : target.below()));
            if (phase == 28) {
                check.accept(mc.level.getBlockState(placement).is(AgarthaBlocks.IRON_PITON.get())
                        && mc.level.getBlockState(target).is(AgarthaBlocks.IRON_PITON.get()), name + " installs adjacent anchor without removing original");
                check.accept(mc.player.getInventory().countItem(AgarthaBlocks.IRON_PITON.get().asItem()) == beforePitons - 1, name + " consumes one piton");
            } else if (phase == 29) {
                var state = mc.level.getBlockState(target);
                check.accept(state.is(AgarthaBlocks.IRON_PITON.get()) && state.getValue(IronPitonBlock.TURNED), name + " turns anchor instead of swinging");
            } else if (piton) {
                var state = mc.level.getBlockState(placement);
                check.accept(state.is(AgarthaBlocks.IRON_PITON.get()), name + " installs anchor beside the rope");
                check.accept(rope == beforeRope && mc.player.getInventory().countItem(AgarthaBlocks.IRON_PITON.get().asItem()) == beforePitons - 1,
                        name + " consumes one piton and preserves the rope");
                check.accept(mc.level.getBlockState(placement).is(AgarthaBlocks.IRON_PITON.get()),
                        name + " places piton beside the existing rope");
                check.accept(phase == 23
                                ? dev.agartha.climbing.Traverse.isTraverse(mc.level.getBlockState(target))
                                : Climbing.verticalRope(mc.level.getBlockState(target)),
                        name + " preserves the existing rope");
                check.accept(phase == 23 ? dev.agartha.climbing.Traverse.isTraverse(mc.level.getBlockState(target.north()))
                                && dev.agartha.climbing.Traverse.isTraverse(mc.level.getBlockState(target.south()))
                                : Climbing.verticalRope(mc.level.getBlockState(target.above()))
                                        && Climbing.verticalRope(mc.level.getBlockState(target.below())), name + " adjacent line preserved");
            } else if (phase == 22) {
                check.accept(!mc.level.getBlockState(target).is(Climbing.ropeBlock()) && rope == beforeRope + 4, name + " recovers all four lengths");
                check.accept(mc.level.getBlockState(anchor).is(AgarthaBlocks.IRON_PITON.get()), name + " preserves anchor");
            } else if (phase == 24) {
                check.accept(dev.agartha.climbing.Traverse.isTraverse(mc.level.getBlockState(new BlockPos(0, 112, 4)))
                        && dev.agartha.climbing.Traverse.isTraverse(mc.level.getBlockState(new BlockPos(0, 112, 5))) && rope == beforeRope - 2,
                        name + " adds two lengths without retrieving old span");
            } else {
                BlockPos top = phase == 25 ? gearTarget() : anchor;
                boolean all = true;
                for (int n = 1; n <= 8; n++) all &= Climbing.verticalRope(mc.level.getBlockState(top.below(n)));
                check.accept(all, name + " pays out a full eight-length pitch");
                check.accept(rope == beforeRope - (phase == 25 ? 8 : 4), name + " consumes only new lengths");
            }
            if (piton || phase == 24) capture.accept("gear-interaction-" + phase);
            if (phase == 29 && gearOnly) done = true;
            else configure(phase == 29 ? 0 : phase + 1);
        }
    }

    private String gripName() {
        return new String[]{"main axe", "offhand axe", "paired axes", "facing away", "smooth stone", "no axe", "exhausted"}[phase];
    }

    private void swings(Minecraft mc) {
        if (ticks == 25) {
            boolean accepted = swing(mc, false);
            check.accept(accepted, "network swing accepted");
            check.accept(!Climbing.trySwing(mc.player, InteractionHand.OFF_HAND, Climbing.CLIENT_SWINGS, mc.level.getGameTime()),
                    "client swing cooldown refuses immediate alternate hand");
        }
        if (ticks == 35) rawSwing(false);
        if (ticks == 42) {
            check.accept(mc.player.getMainHandItem().getDamageValue() == 1, "server refuses repeated hand without extra wear");
            check.accept(swing(mc, true), "alternate hand accepted after cooldown");
        }
        if (ticks == 54) {
            check.accept(mc.player.getMainHandItem().getDamageValue() == 2, "paired axe wear synchronized for both hands");
            server(p -> Climbing.setStamina(p, Climbing.SWING_COST - 1));
        }
        if (ticks == 62) {
            check.accept(!Climbing.trySwing(mc.player, InteractionHand.MAIN_HAND, Climbing.CLIENT_SWINGS, mc.level.getGameTime()),
                    "client refuses swing below stamina cost");
            rawSwing(false);
        }
        if (ticks == 68) {
            check.accept(mc.player.getMainHandItem().getDamageValue() == 2, "server rejects insufficient stamina swing without wear");
            check.accept(Climbing.clientStamina < Climbing.SWING_COST, "rejected swing stamina remains synchronized");
            configure(8);
        }
    }

    private void clipping(Minecraft mc) {
        if (ticks == 25) action();
        if (ticks == 40) {
            check.accept(RopeClip.clipped(mc.player), "action payload clips harness");
            check.accept(accounted(mc) == 32, "rope inventory conserved when clipping");
            check.accept(RopeClip.CLIENT_ROPES.containsKey(mc.player.getId()), "harness renderer receives rope state");
            server(p -> {
                Climbing.retrieve(p.level(), anchor.below(), p);
                check.accept(Climbing.verticalRope(p.level().getBlockState(anchor.below())), "occupied line retrieval refused over live connection");
            });
        }
        if (ticks == 55) action();
        if (ticks == 70) {
            check.accept(!RopeClip.clipped(mc.player), "action payload unclips harness");
            check.accept(accounted(mc) == 32, "unclipping returns all personal rope");
            check.accept(!RopeClip.CLIENT_ROPES.containsKey(mc.player.getId()), "unclip clears render state");
            server(p -> { p.teleportTo(p.serverLevel(), .5, 114.1, .5, -90, 0); p.resetFallDistance(); });
        }
        if (ticks == 80) action();
        if (ticks == 90) {
            check.accept(RopeClip.clipped(mc.player), "reclip succeeds before anchor removal");
            server(p -> p.level().removeBlock(anchor, false));
        }
        if (ticks == 105) {
            check.accept(!RopeClip.clipped(mc.player), "anchor removal unclips live player");
            check.accept(accounted(mc) == 32, "anchor loss refunds personal rope");
            check.accept(!RopeClip.CLIENT_ACTIVE.containsKey(mc.player.getId()), "anchor loss clears active render anchor");
            configure(9);
        }
    }

    private void placement(Minecraft mc) {
        var support = new BlockPos(1, 111, 0);
        var target = support.west();
        if (ticks == 25) use(mc, support, Direction.WEST);
        if (ticks == 31) {
            mc.options.keyUse.setDown(false);
            mc.gameMode.releaseUsingItem(mc.player);
        }
        if (ticks == 40) {
            check.accept(!mc.level.getBlockState(target).is(AgarthaBlocks.IRON_PITON.get()), "early piton release places nothing");
            check.accept(mc.player.getMainHandItem().getCount() == 2, "cancelled piton placement consumes nothing");
            use(mc, support, Direction.WEST);
        }
        if (ticks == 65) {
            mc.options.keyUse.setDown(false);
            check.accept(mc.level.getBlockState(target).is(AgarthaBlocks.IRON_PITON.get()), "held client use installs piton");
            check.accept(mc.player.getInventory().countItem(AgarthaBlocks.IRON_PITON.get().asItem()) == 1, "piton placement consumes exactly one");
            server(p -> {
                p.getInventory().setItem(1, p.getMainHandItem().copy());
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 10));
                // Clear the drop below the piton and stand beside it for the client click.
                p.serverLevel().removeBlock(new BlockPos(0, 109, 0), false);
                p.teleportTo(p.serverLevel(), -1.5, 110, .5, -90, 0);
            });
        }
        if (ticks == 78) { use(mc, target, Direction.WEST); mc.options.keyUse.setDown(false); }
        if (ticks == 90) {
            int lengths = 0;
            for (int n = 1; n <= 10; n++) if (Climbing.verticalRope(mc.level.getBlockState(target.below(n)))) lengths++;
            check.accept(lengths == Climbing.MAX_PITCH, "client rope click pays out full pitch");
            check.accept(mc.player.getMainHandItem().getCount() == 2, "rope click consumes exactly eight lengths");
            check.accept(mc.level.getBlockState(target.below(8)).getValue(dev.agartha.climbing.ExpeditionRopeBlock.BOTTOM), "client sees bottom knot");
            capture.accept("placement-pitch");
            server(p -> {
                p.getInventory().setItem(2, p.getMainHandItem().copy());
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            });
        }
        if (ticks == 103) use(mc, target.below(), Direction.WEST);
        if (ticks == 115) {
            mc.options.keyUse.setDown(false);
            check.accept(!Climbing.verticalRope(mc.level.getBlockState(target.below())), "client retrieves unoccupied pitch");
            check.accept(mc.player.getInventory().countItem(AgarthaBlocks.EXPEDITION_ROPE.get().asItem()) == 10, "pitch retrieval returns all lengths");
            check.accept(mc.level.getBlockState(target).is(AgarthaBlocks.IRON_PITON.get()), "pitch retrieval leaves anchor in place");
            configure(10);
        }
    }

    private void anchors(Minecraft mc) {
        String kind = phase == 10 ? "ceiling" : "floor edge";
        BlockPos strand = phase == 10 ? anchor.below(3) : anchor.south().below(3);
        if (ticks == 25) {
            check.accept(Climbing.onRope(mc.player), kind + " line holds live player");
            var side = mc.level.getBlockState(strand).getValue(dev.agartha.climbing.ExpeditionRopeBlock.SIDE);
            check.accept(side == (phase == 10 ? dev.agartha.climbing.ExpeditionRopeBlock.Side.NONE
                    : dev.agartha.climbing.ExpeditionRopeBlock.Side.SOUTH), kind + " rope attachment alignment");
            startY = mc.player.getY();
            mc.options.keyJump.setDown(true);
        }
        if (ticks == 35) {
            check.accept(mc.player.getY() - startY > .5, kind + " line jump climbs");
            mc.options.keyJump.setDown(false);
            startY = mc.player.getY();
            mc.options.keyShift.setDown(true);
        }
        if (ticks == 45) {
            check.accept(startY - mc.player.getY() > .5, kind + " line sneak slides");
            mc.options.keyShift.setDown(false);
            capture.accept(phase == 10 ? "ceiling-pitch" : "floor-edge-pitch");
            configure(phase + 1);
        }
    }

    private void recovery(Minecraft mc) {
        // The teleport can reach the client before the block updates that clear the previous
        // fixture's stone, pushing the player off the rope: seat them again once blocks have synced.
        if (ticks == 8) server(p -> {
            p.teleportTo(p.serverLevel(), .5, 114.8, .5, -90, 0);
            p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance();
        });
        if (ticks == 15) action();
        if (ticks == 25) {
            check.accept(RopeClip.clipped(mc.player), "live exhaustion fixture is clipped");
            server(p -> Climbing.setStamina(p, 0));
        }
        if (ticks == 40) {
            check.accept(Climbing.clientExhausted, "exhaustion reaches live client");
            check.accept(RopeClip.hanging(mc.player), "exhausted player caught in harness");
            check.accept(!mc.player.onClimbable(), "exhaustion releases fixed line grip");
            startY = mc.player.getY();
            mc.options.keyJump.setDown(true);
        }
        if (ticks == 50) {
            check.accept(mc.player.getY() - startY < .1, "exhausted jump cannot haul");
            mc.options.keyJump.setDown(false);
            beforeStamina = Climbing.clientStamina;
            server(p -> p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AgarthaItems.ROPE_BRAKE.get())));
        }
        if (ticks == 200) {
            check.accept(Climbing.clientStamina > beforeStamina + 20, "braked harness rest recovers stamina");
            check.accept(!Climbing.clientExhausted, "rest restores grip after exhaustion");
            server(p -> {
                p.teleportTo(p.serverLevel(), -1.5, 100, .5, 0, 0);
                p.resetFallDistance();
                RopeClip.unclip(p, null);
            });
        }
        if (ticks == 285) {
            check.accept(Climbing.clientStamina == Climbing.MAX_STAMINA, "ground rest restores full stamina");
            check.accept(!Climbing.clientExhausted, "ground rest clears exhaustion");
            configure(13);
        }
    }

    private void reconnect(Minecraft mc) {
        if (ticks == 25 && id == null) action();
        if (ticks == 70) {
            check.accept(RopeClip.clipped(mc.player) && RopeClip.hanging(mc.player), "reconnect fixture hanging");
            beforeRope = accounted(mc);
            startY = mc.player.getY();
            id = mc.player.getUUID();
            ready = false;
            reopening = true;
            ticks = -1;
            disconnecting = true;
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
            disconnecting = false;
            ready = true;
        }
        if (ticks == 30 && id != null) {
            check.accept(mc.player.getUUID().equals(id), "reconnect restores same player");
            check.accept(RopeClip.clipped(mc.player), "real reconnect restores clip");
            check.accept(RopeClip.anchors(mc.player).contains(anchor), "real reconnect restores anchor chain");
            check.accept(Math.abs(mc.player.getY() - startY) < .15, "real reconnect preserves caught height");
            check.accept(accounted(mc) == beforeRope, "real reconnect conserves personal rope");
            capture.accept("reconnected-harness");
            configure(14);
        }
    }

    private void reload(Minecraft mc) {
        if (ticks == 25) action();
        if (ticks == 65 && !reloading) {
            reloading = true;
            startY = mc.player.getY();
            mc.reloadResourcePacks().whenComplete((unused, failure) -> {
                check.accept(failure == null, "resource reload completes while hanging");
                reloadComplete = true;
            });
        }
        if (ticks > 80 && reloadComplete) {
            check.accept(RopeClip.clipped(mc.player), "resource reload preserves clip");
            check.accept(Math.abs(mc.player.getY() - startY) < .15, "resource reload preserves hang position");
            check.accept(RopeClip.CLIENT_ROPES.containsKey(mc.player.getId()), "resource reload preserves renderer state");
            capture.accept("reloaded-harness");
            configure(15);
        }
    }

    private void dimensions(Minecraft mc) {
        if (ticks == 25) action();
        if (ticks == 60) {
            check.accept(RopeClip.clipped(mc.player), "dimension transfer starts clipped");
            server(p -> {
                var nether = mc.getSingleplayerServer().getLevel(Level.NETHER);
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                    nether.setBlock(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState(), 3);
                    for (int y = 100; y <= 103; y++) nether.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
                p.teleportTo(nether, .5, 100, .5, 0, 0);
            });
        }
        if (ticks > 80 && mc.level.dimension() == Level.NETHER) {
            check.accept(!RopeClip.clipped(mc.player), "dimension change releases harness");
            check.accept(RopeClip.CLIENT_ROPES.isEmpty(), "dimension change clears rope rendering");
            check.accept(accounted(mc) == 32, "dimension change refunds personal rope");
            server(p -> p.teleportTo(mc.getSingleplayerServer().overworld(), -1.5, 100, .5, 0, 0));
            configure(16);
        }
    }

    private void death(Minecraft mc) {
        if (ticks == 25) action();
        if (ticks == 55) {
            check.accept(RopeClip.clipped(mc.player), "death fixture starts clipped");
            previousEntityId = mc.player.getId();
            respawning = true;
            server(p -> p.getServer().getCommands().performPrefixedCommand(p.getServer().createCommandSourceStack(), "kill " + p.getScoreboardName()));
        }
        if (ticks > 60 && !respawning && respawned && mc.player.isAlive()) {
            check.accept(!RopeClip.clipped(mc.player), "respawn clears personal clip");
            check.accept(!RopeClip.CLIENT_ROPES.containsKey(previousEntityId), "respawn removes old render rope");
            check.accept(Climbing.CLIENT_SWINGS.lastHand() == 0, "respawn resets alternating swing state");
            check.accept(!Climbing.clientExhausted, "respawn stamina is usable");
            done = true;
        }
    }

    private boolean swing(Minecraft mc, boolean off) {
        var hand = off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        boolean accepted = Climbing.trySwing(mc.player, hand, Climbing.CLIENT_SWINGS, mc.level.getGameTime());
        if (accepted) rawSwing(off);
        return accepted;
    }

    private void rawSwing(boolean off) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.agartha.network.IceAxeSwingPayload(off, ++sequence));
    }

    private void action() {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new dev.agartha.network.VrilActionPayload(dev.agartha.network.VrilActionPayload.BLOODLETTING, 0));
    }

    private void use(Minecraft mc, BlockPos pos, Direction face) {
        mc.options.keyUse.setDown(true);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(face, .5), face, pos, false));
    }

    private int accounted(Minecraft mc) {
        return mc.player.getInventory().countItem(AgarthaBlocks.EXPEDITION_ROPE.get().asItem())
                + RopeClip.ropeOut(mc.player) + RopeClip.chainRope(mc.player);
    }

    private void server(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance();
        var uuid = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(uuid);
            if (player != null) action.accept(player);
        });
    }

    /** Only the disposable fixtures: neighbor updates during teardown can drop rope or pitons. */
    static void clearFixtureDrops(Level level) {
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(-4, 85, -4, 4, 125, 8)).forEach(item -> item.discard());
    }

    private void configure(int next) {
        phase = next; ticks = 0; ready = false; phaseStarted = System.currentTimeMillis();
        if (next == 16) respawned = false;
        var mc = Minecraft.getInstance();
        mc.options.keyJump.setDown(false); mc.options.keyShift.setDown(false);
        mc.options.keyUp.setDown(false); mc.options.keyUse.setDown(false);
        Climbing.CLIENT_SWINGS.reset();
        server(p -> {
            var level = p.serverLevel();
            RopeClip.unclip(p, null);
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.setHealth(20); p.getFoodData().setFoodLevel(20);
            // Only this disposable world: avoid the experimental backup prompt on reconnect.
            if (level.getServer().getWorldData() instanceof net.minecraft.world.level.storage.PrimaryLevelData data)
                data.withConfirmedWarning(true);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 6; z++) {
                level.setBlock(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 100; y <= 122; y++) level.setBlock(new BlockPos(x, y, z),
                        x == 1 ? (next == 4 ? Blocks.STONE : Blocks.PACKED_ICE).defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            Climbing.setStamina(p, Climbing.MAX_STAMINA);
            var piton = AgarthaBlocks.IRON_PITON.get().defaultBlockState().setValue(IronPitonBlock.FACING, Direction.WEST);
            level.setBlock(anchor, piton, 3);
            if (next <= 7) {
                p.setItemInHand(next == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND,
                        next == 5 ? ItemStack.EMPTY : new ItemStack(next <= 1 ? AgarthaItems.ICE_AXE.get() : AgarthaItems.PAIRED_ICE_AXES.get()));
            }
            if (next >= 17) {
                // Stable standing fixtures next to an unoccupied rope; the client performs all use actions.
                double x = .5, y = 110, z = 1.5;
                for (int dy = 86; dy <= 122; dy++) for (int dz = 0; dz <= 6; dz++) {
                    level.setBlock(new BlockPos(0, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(new BlockPos(-2, dy, dz), Blocks.PACKED_ICE.defaultBlockState(), 3);
                    level.setBlock(new BlockPos(1, dy, dz), (next == 22 || next == 29 ? Blocks.COBBLESTONE : Blocks.PACKED_ICE).defaultBlockState(), 3);
                }
                level.setBlock(anchor, piton, 3);
                level.setBlock(new BlockPos(0, 109, 1), Blocks.STONE.defaultBlockState(), 3);
                if (next == 23 || next == 24) {
                    var turned = piton.setValue(IronPitonBlock.TURNED, true);
                    BlockPos first = new BlockPos(0, 112, 0);
                    BlockPos second = first.south(next == 23 ? 4 : 3);
                    level.setBlock(first, turned, 3);
                    level.setBlock(second, turned, 3);
                    if (next == 24) level.setBlock(first.south(6), turned, 3);
                    if (!dev.agartha.climbing.Traverse.stretch(level, first, Direction.SOUTH, Direction.WEST, p,
                            new ItemStack(Climbing.ropeItem(), 8))) throw new IllegalStateException("gear traverse fixture refused");
                    y = 111; z = next == 23 ? 2.5 : 1.5;
                    level.setBlock(new BlockPos(0, 110, (int) z), Blocks.STONE.defaultBlockState(), 3);
                } else if (next == 25) {
                    level.setBlock(new BlockPos(0, 112, 0), piton, 3);
                } else if (next == 28 || next == 29) {
                    level.setBlock(new BlockPos(0, 111, 0), piton, 3);
                } else {
                    int length = next == 26 || next == 27 ? 1 : 4;
                    Climbing.payOut(level, anchor.below(), p, new ItemStack(Climbing.ropeItem(), length), length);
                }
                switch (next) {
                    case 17, 28 -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.IRON_PITON.get(), 2));
                    case 18, 23 -> {
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.PAIRED_ICE_AXES.get()));
                        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AgarthaBlocks.IRON_PITON.get(), 2));
                    }
                    case 19, 24 -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Climbing.ropeItem(), 12));
                    case 20, 21, 25 -> {
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(next == 21 || next == 25 ? AgarthaItems.PAIRED_ICE_AXES.get() : AgarthaItems.ICE_AXE.get()));
                        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Climbing.ropeItem(), 12));
                    }
                    case 26, 27 -> {
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.PAIRED_ICE_AXES.get()));
                        if (next == 27) p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AgarthaBlocks.IRON_PITON.get(), 2));
                        p.getInventory().setItem(9, new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
                        p.getInventory().setItem(10, new ItemStack(Climbing.ropeItem(), 32));
                        y = 113; z = .5;
                    }
                    default -> { }
                }
                clearFixtureDrops(level);
                p.teleportTo(level, x, y, z, -90, 0);
                p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance();
                if (next == 26 || next == 27) RopeClip.clipTo(p, anchor);
                ready = true;
                return;
            }
            double x = .5, y = 110, z = .5;
            if (next == 6) Climbing.setStamina(p, 0);
            if (next == 9) {
                for (int fx = -2; fx <= 0; fx++) for (int fz = -2; fz <= 2; fz++)
                    level.setBlock(new BlockPos(fx, 109, fz), Blocks.STONE.defaultBlockState(), 3);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.IRON_PITON.get(), 2));
            }
            if (next == 10) {
                level.setBlock(anchor.above(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(anchor, piton.setValue(IronPitonBlock.CEILING, true), 3);
                Climbing.payOut(level, anchor.below(), p, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 8), 8);
                y = 111;
            } else if (next == 11) {
                level.setBlock(anchor.below(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(anchor, piton.setValue(IronPitonBlock.FLOOR, true).setValue(IronPitonBlock.FACING, Direction.SOUTH), 3);
                Climbing.payOut(level, anchor.south().below(), p, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 8), 8);
                y = 111; z = 1.5;
            } else if (next >= 8 && next != 9) {
                Climbing.payOut(level, anchor.below(), p, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get()), 1);
                p.getInventory().setItem(9, new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
                p.getInventory().setItem(10, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 32));
                y = 114.8;
            }
            clearFixtureDrops(level);
            p.teleportTo(level, x, y, z, next == 3 ? 90 : -90, 0);
            p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance(); p.setOnGround(false);
            ready = true;
        });
    }
}
