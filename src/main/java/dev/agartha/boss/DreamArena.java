package dev.agartha.boss;

import net.minecraft.core.BlockPos;
import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/** Bounded, reusable greybox cells. All coordinates below are relative to the spawn floor. */
public final class DreamArena {
    public static final int BOUNDS = 248;
    public static final int FIRE_CENTER_Z = 184, FIRE_CRATER_RADIUS = 8, FIRE_LAVA_Y = -7;
    public static final int FIRE_SUMMIT_Z = 175, FIRE_SUMMIT_HEIGHT = 20;
    public static final int FIRE_PATH_START_HALF_WIDTH=6, FIRE_PATH_TAPER_LENGTH=40;
    /** Lava pits {side, start z, length}: two blocks wide (the side lane and the middle lane);
     *  the opposite side lane always supplies a dry stepped exit. */
    public static final int[][] FIRE_PITS={{-1,28,3},{1,57,3},{-1,94,3},{1,123,3}};
    public static final int FIRE_PIT_WIDTH=2;
    public static final int[][] AIR = airRoute();
    public static final int WATER_BOTTOM_Y=-44, WATER_PORTAL_Y=-18, WATER_PORTAL_Z=234;
    public static final int WATER_HALF_WIDTH=120, WATER_END_Z=WATER_PORTAL_Z+8;
    /** Typical pocket radius; generated pockets range from MIN to MAX. Each pocket is {x,y,z,radius}. */
    public static final int WATER_POCKET_RADIUS=6, WATER_POCKET_MIN_RADIUS=4, WATER_POCKET_MAX_RADIUS=8;
    /**
     * A pocket of radius r rings its route at r+{@link #WATER_POCKET_RING_GAP} and must stay at least
     * r+{@link #WATER_POCKET_ROUTE_GAP} from every route, so routes run through open tubes of bubbles.
     */
    static final double WATER_POCKET_RING_GAP=4.5, WATER_POCKET_ROUTE_GAP=3.6, WATER_POCKET_SPACING=8;
    /** Each route keeps to its own lane and depth band, so routes only cross once or twice. */
    static final int[] WATER_ROUTE_LANES={-72,-24,24,72}, WATER_ROUTE_DEPTHS={-14,-32,-14,-32};
    static final int WATER_ROUTE_WANDER=36, WATER_ROUTE_DEPTH_WANDER=6, WATER_ROUTE_MAX_CROSSINGS=2;
    /** Where two routes cross they must be at least this far apart in depth. */
    static final int WATER_ROUTE_CROSSING_DEPTH=14;
    static final int WATER_POCKET_RING_POINTS=8;
    public static final int WATER_ROUTE_COUNT=4, WATER_ROUTE_MARKER_SPACING=12, WATER_ROUTE_MARKER_KEEP=4;
    /**
     * Each route has its own start, spread across the ocean ahead of the spawn around half depth
     * (y=-16), so the four paths are told apart from the first lantern. The last route is the decoy.
     */
    public static final int[][] WATER_ROUTE_STARTS={{-24,-12,18},{-8,-19,22},{8,-13,16},{24,-20,20}};
    public static final int GUARDIAN_RADIUS=32;
    /** Routes join for the portal approach; crossings there are expected and not counted. */
    static final int WATER_ROUTE_APPROACH=58, WATER_ROUTE_CONVERGENCE_Z=WATER_PORTAL_Z-WATER_ROUTE_APPROACH;

    /** The four route polylines plus the dives from the spawn platform to each route's start. */
    static final int[][][] WATER_CLEARANCE=waterClearance();
    public static final int[][] WATER_POCKETS=waterPockets();
    /**
     * Air pockets encase all four routes: every {@link #WATER_POCKET_SPACING} blocks a ring of pockets
     * surrounds the route, so neighbouring bubbles merge into a tube wall. Pockets keep clear of every
     * route, so the paths themselves stay open. Above the surface and below the floor the water itself
     * closes the tube.
     */
    private static int[][] waterPockets() {
        int[][][] clear=WATER_CLEARANCE;
        int[][][] routes=java.util.Arrays.copyOf(clear,WATER_ROUTE_COUNT);
        java.util.Random sizes=new java.util.Random(0x504F434BL);
        java.util.ArrayList<int[]> pockets=new java.util.ArrayList<>();
        for(int[][] route:routes) for(int segment=1;segment<route.length;segment++) {
            int[] from=route[segment-1],to=route[segment];
            double dx=to[0]-from[0],dy=to[1]-from[1],dz=to[2]-from[2];
            double length=Math.sqrt(dx*dx+dy*dy+dz*dz),horizontal=Math.hypot(dx,dz);
            if(horizontal==0) continue;
            // n: horizontal normal; b: the second normal, mostly vertical.
            double nx=-dz/horizontal,nz=dx/horizontal;
            double bx=dy*nz/length,by=(dz*nx-dx*nz)/length,bz=-dy*nx/length;
            double bl=Math.sqrt(bx*bx+by*by+bz*bz);bx/=bl;by/=bl;bz/=bl;
            int steps=Math.max(1,(int)Math.round(length/WATER_POCKET_SPACING));
            for(int step=segment==1?0:1;step<=steps;step++) {
                double t=step/(double)steps;
                double cx=from[0]+dx*t,cy=from[1]+dy*t,cz=from[2]+dz*t;
                for(int k=0;k<WATER_POCKET_RING_POINTS;k++) {
                    int r=WATER_POCKET_MIN_RADIUS+sizes.nextInt(WATER_POCKET_MAX_RADIUS-WATER_POCKET_MIN_RADIUS+1);
                    double ring=r+WATER_POCKET_RING_GAP;
                    double angle=(k+(step%2)*.5)*2*Math.PI/WATER_POCKET_RING_POINTS;
                    double cos=Math.cos(angle)*ring,sin=Math.sin(angle)*ring;
                    int px=(int)Math.round(cx+cos*nx+sin*bx);
                    int py=(int)Math.round(cy+sin*by);
                    int pz=(int)Math.round(cz+cos*nz+sin*bz);
                    if(py-r<WATER_BOTTOM_Y+2 || py+r>-2) continue;
                    if(Math.abs(px)+r>WATER_HALF_WIDTH-2 || pz-r<-10 || pz+r>WATER_END_Z-2) continue;
                    if(Math.sqrt(sq(px)+sq(py)+sq(pz))<r+6) continue; // spawn and sinking start
                    if(Math.sqrt(sq(px)+sq(py-WATER_PORTAL_Y)+sq(pz-WATER_PORTAL_Z))<r+8) continue; // just outside the portal halo
                    if(waterRouteDistance(clear,px,py,pz)<r+WATER_POCKET_ROUTE_GAP) continue;
                    boolean apart=true;
                    for(int[] q:pockets) if(sq(px-q[0])+sq(py-q[1])+sq(pz-q[2])<sq(Math.max(r,q[3])+1)) { apart=false; break; }
                    if(apart) pockets.add(new int[]{px,py,pz,r});
                }
            }
        }
        return pockets.toArray(int[][]::new);
    }
    private static int[][][] waterClearance() {
        int[][][] routes=waterRoutes(12345);
        // Clearance also covers the dive from the spawn platform to where each route begins.
        int[][][] clear=java.util.Arrays.copyOf(routes,routes.length+WATER_ROUTE_STARTS.length);
        for(int i=0;i<WATER_ROUTE_STARTS.length;i++)
            clear[routes.length+i]=new int[][]{{0,-1,0},WATER_ROUTE_STARTS[i].clone()};
        return clear;
    }
    /** Least distance from a point to the lantern paths, including the opening dives. */
    public static double waterPathDistance(double x,double y,double z) {
        return waterRouteDistance(WATER_CLEARANCE,x,y,z);
    }
    /** The closest point on any lantern path (including the opening dives) to the given point. */
    public static double[] waterNearestPathPoint(double x,double y,double z) {
        double best=Double.MAX_VALUE; double[] point={0,-1,0};
        for(int[][] route:WATER_CLEARANCE) for(int i=1;i<route.length;i++) {
            int[] a=route[i-1],b=route[i];
            double ex=b[0]-a[0],ey=b[1]-a[1],ez=b[2]-a[2];
            double lengthSquared=ex*ex+ey*ey+ez*ez;
            double t=lengthSquared==0 ? 0 : Math.clamp(((x-a[0])*ex+(y-a[1])*ey+(z-a[2])*ez)/lengthSquared,0,1);
            double px=a[0]+ex*t,py=a[1]+ey*t,pz=a[2]+ez*t,d=sq(x-px)+sq(y-py)+sq(z-pz);
            if(d<best) { best=d; point=new double[]{px,py,pz}; }
        }
        return point;
    }
    /** True inside the air of any pocket (pockets may merge). */
    public static boolean waterPocketAir(int x,int y,int z) {
        for(int[] q:WATER_POCKETS) if(waterPocketInterior(x-q[0],y-q[1],z-q[2],q[3])) return true;
        return false;
    }
    private static double sq(double v) { return v*v; }

    /** Least distance from a point to any of the route polylines. */
    static double waterRouteDistance(int[][][] routes,double x,double y,double z) {
        double best=Double.MAX_VALUE;
        for(int[][] route:routes) for(int i=1;i<route.length;i++) {
            int[] a=route[i-1],b=route[i];
            double ex=b[0]-a[0],ey=b[1]-a[1],ez=b[2]-a[2];
            double lengthSquared=ex*ex+ey*ey+ez*ez;
            double t=lengthSquared==0 ? 0 : Math.clamp(((x-a[0])*ex+(y-a[1])*ey+(z-a[2])*ez)/lengthSquared,0,1);
            best=Math.min(best,Math.sqrt(sq(x-a[0]-ex*t)+sq(y-a[1]-ey*t)+sq(z-a[2]-ez*t)));
        }
        return best;
    }
    static final int SCRIPTED_FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE
            |Block.UPDATE_SUPPRESS_DROPS|dev.agartha.compat.SkipOnPlace.FLAG;
    /** Relative inclusive bounds; the manager derives acquisition and release from this same data. */
    public static int[] bounds(String stage) {
        if(DreamLessons.isLesson(stage)) return LessonArenas.bounds(stage);
        return switch(stage) {
            case "air" -> new int[]{-24,0,-40,24,16,154};
            case "mirror" -> new int[]{-7,0,-8,7,7,230};
            case "fire" -> new int[]{-96,-10,-24,96,32,232};
            case "water" -> new int[]{-WATER_HALF_WIDTH-2,WATER_BOTTOM_Y-1,-12,WATER_HALF_WIDTH+2,6,WATER_END_Z};
            case "guardian" -> new int[]{-34,-5,-34,34,30,34};
            default -> throw new IllegalArgumentException("Unknown dream stage: "+stage);
        };
    }
    private static int[][] airRoute() {
        int[][] route=new int[31][3];
        int[] sides={0,2,0,-2};
        for(int i=0;i<route.length;i++) route[i]=new int[]{sides[i%4],i/6,i*5};
        route[route.length-1][0]=0;
        return route;
    }
    public static int introTicks(String stage) {
        return switch (stage) {
            case "air" -> 90;
            case "fire" -> 120;
            default -> DreamBalance.INTRO_TICKS;
        };
    }
    /** Tick at which the intro camera finishes turning back to the route. */
    public static int introTurnEnd(String stage) { return stage.equals("fire") ? 80 : introTicks(stage); }

    /** Ease into the turn and settle facing down the route before releasing input. */
    public static float introYaw(String stage, float ticks) {
        if (stage.equals("guardian")) return 0;
        float remaining = Math.clamp((introTurnEnd(stage) - ticks) / 32F, 0F, 1F);
        return 180F * remaining * remaining * (3F - 2F * remaining);
    }
    private DreamArena() {}

    public static BlockPos origin(int slot) {
        if (slot < 0 || slot > 50000) throw new IllegalArgumentException("Invalid dream arena slot");
        return new BlockPos(slot * 512, 80, 0);
    }

    public static void build(ServerLevel level, int slot, String stage) {
        if (DreamLessons.of(stage).isPresent()) {
            clear(level, slot, stage);
            LessonArenas.build(level, origin(slot), stage);
            return;
        }
        if (!java.util.Set.of("air", "mirror", "fire", "water", "guardian").contains(stage))
            throw new IllegalArgumentException("Unknown dream stage: " + stage);
        BlockPos o = origin(slot);
        clear(level, slot, stage);
        switch (stage) {
            case "air" -> {
                // The opening jump exists before transfer; subsequent segments assemble on demand.
                airPlatform(level,o,0,Blocks.SMOOTH_QUARTZ);
                airPlatform(level,o,1,Blocks.LIGHT_BLUE_STAINED_GLASS);
                fill(level,o,-2,0,-32,2,0,-2,Blocks.SMOOTH_QUARTZ);
                doorway(level,o,0,1,-20);
            }
            case "mirror" -> {
                fill(level,o,-6,0,-6,6,0,120,Blocks.BARRIER);
                fill(level,o,-6,1,-6,-6,6,120,AgarthaBlocks.MIRROR.get());
                fill(level,o,6,1,-6,6,6,120,AgarthaBlocks.MIRROR.get());
                fill(level,o,-6,7,-6,6,7,120,AgarthaBlocks.MIRROR.get());
            }
            case "fire" -> fire(level,o);
            case "water" -> {
                fill(level,o,-WATER_HALF_WIDTH,WATER_BOTTOM_Y,-12,-WATER_HALF_WIDTH,0,WATER_END_Z,Blocks.BARRIER);
                fill(level,o,WATER_HALF_WIDTH,WATER_BOTTOM_Y,-12,WATER_HALF_WIDTH,0,WATER_END_Z,Blocks.BARRIER);
                fill(level,o,-WATER_HALF_WIDTH+1,WATER_BOTTOM_Y,-12,WATER_HALF_WIDTH-1,0,-12,Blocks.BARRIER);
                fill(level,o,-WATER_HALF_WIDTH+1,WATER_BOTTOM_Y,WATER_END_Z,WATER_HALF_WIDTH-1,0,WATER_END_Z,Blocks.BARRIER);
                // No floor: a swimmer who goes too deep sinks out of the ocean into the void (and fails).
                fill(level,o,-WATER_HALF_WIDTH+1,WATER_BOTTOM_Y+1,-11,WATER_HALF_WIDTH-1,0,WATER_END_Z-1,Blocks.WATER);
                // Merged pockets: every shell first, then every interior, so touching bubbles share one hollow.
                var interiors=new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
                for(int[] pocket:WATER_POCKETS) {
                    int r=pocket[3];
                    for(int dx=-r;dx<=r;dx++) for(int dy=-r;dy<=r;dy++) for(int dz=-r;dz<=r;dz++) {
                        long at=BlockPos.asLong(pocket[0]+dx,pocket[1]+dy,pocket[2]+dz);
                        if(waterPocketInterior(dx,dy,dz,r)) interiors.add(at);
                    }
                }
                // No shell: the air sits directly in the water, so what you see is what you touch. Water is
                // placed without fluid ticks (SCRIPTED_FLAGS), so it never flows into the pockets.
                for(long at:interiors) block(level,o,BlockPos.getX(at),BlockPos.getY(at),BlockPos.getZ(at),Blocks.AIR);
                        waterPathMarkers(level,o,waterRoutes(12345));
                // A glowing frame with a lantern halo, so the portal reads from a distance in dark water.
                for(int x=-2;x<=2;x++) {
                    block(level,o,x,WATER_PORTAL_Y-4,WATER_PORTAL_Z,Blocks.CRYING_OBSIDIAN);
                    block(level,o,x,WATER_PORTAL_Y+4,WATER_PORTAL_Z,Blocks.CRYING_OBSIDIAN);
                }
                for(int y=WATER_PORTAL_Y-3;y<=WATER_PORTAL_Y+3;y++) {
                    block(level,o,-2,y,WATER_PORTAL_Z,Blocks.CRYING_OBSIDIAN);
                    block(level,o,2,y,WATER_PORTAL_Z,Blocks.CRYING_OBSIDIAN);
                }
                for(int[] corner:new int[][]{{-2,-4},{2,-4},{-2,4},{2,4}})
                    block(level,o,corner[0],WATER_PORTAL_Y+corner[1],WATER_PORTAL_Z,Blocks.SEA_LANTERN);
                for(int i=0;i<12;i++) {
                    double a=i*Math.PI/6;
                    block(level,o,(int)Math.round(Math.cos(a)*7),WATER_PORTAL_Y+(int)Math.round(Math.sin(a)*7),
                            WATER_PORTAL_Z,Blocks.SEA_LANTERN);
                }
                fill(level,o,-2,0,-2,2,0,2,Blocks.SMOOTH_QUARTZ);
            }
            case "guardian" -> {
                for(int x=-GUARDIAN_RADIUS;x<=GUARDIAN_RADIUS;x++) for(int z=-GUARDIAN_RADIUS;z<=GUARDIAN_RADIUS;z++) {
                    if(x*x+z*z<=GUARDIAN_RADIUS*GUARDIAN_RADIUS) block(level,o,x,0,z,Blocks.BARRIER);
                    if(guardianRim(x,z)) fill(level,o,x,1,z,x,5,z,Blocks.BARRIER);
                }
            }
            default -> throw new IllegalStateException(stage);
        }
        if (!stage.equals("water") && !stage.equals("guardian") && !stage.equals("mirror"))
            fill(level,o,-2,0,-5,2,0,-2,Blocks.SMOOTH_QUARTZ);
        if (!stage.equals("air") && !stage.equals("guardian")) doorway(level,o,0,1,stage.equals("fire")?-24:-5);
    }

    /** Clears only the selected stage's bounded envelope, skipping empty chunk sections.
     * The manager retains its region tickets until this call returns. No adjacent cell is touched.
     */
    public static void clear(ServerLevel level, int slot, String stage) {
        BlockPos o=origin(slot);
        int[] b=bounds(stage);
        int minX=o.getX()+b[0], maxX=o.getX()+b[3];
        int minZ=o.getZ()+b[2], maxZ=o.getZ()+b[5];
        int minY=o.getY()+b[1], maxY=o.getY()+b[4];
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int cx=Math.floorDiv(minX,16);cx<=Math.floorDiv(maxX,16);cx++)
            for(int cz=Math.floorDiv(minZ,16);cz<=Math.floorDiv(maxZ,16);cz++) {
                var chunk=level.getChunk(cx,cz);
                for(int sy=Math.floorDiv(minY,16);sy<=Math.floorDiv(maxY,16);sy++) {
                    if(chunk.getSection(chunk.getSectionIndex(sy*16)).hasOnlyAir()) continue;
                    for(int y=Math.max(minY,sy*16);y<=Math.min(maxY,sy*16+15);y++)
                        for(int x=Math.max(minX,cx*16);x<=Math.min(maxX,cx*16+15);x++)
                            for(int z=Math.max(minZ,cz*16);z<=Math.min(maxZ,cz*16+15);z++) {
                                pos.set(x,y,z);
                                if(!chunk.getBlockState(pos).isAir()) level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
                            }
                }
            }
        level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class,
                AABB.encapsulatingFullBlocks(o.offset(-127,-55,-248),o.offset(127,59,248)),
                entity -> entity.getTags().contains("agartha_dream_cosmetic"))
                .forEach(net.minecraft.world.entity.Entity::discard);
    }

    private static void fire(ServerLevel l, BlockPos o) {
        // Clear grassland to the right, dark ocean to the left. Neither side contains fire.
        fill(l,o,-1,-2,-24,96,-1,232,Blocks.DIRT);
        fill(l,o,-1,0,-24,96,0,232,Blocks.GRASS_BLOCK);
        fill(l,o,-96,-2,-24,-2,-2,232,Blocks.BLACK_CONCRETE);
        fill(l,o,-96,-1,-24,-96,0,232,Blocks.BARRIER);
        fill(l,o,-95,-1,-24,0,0,-24,Blocks.BARRIER);
        fill(l,o,-95,-1,232,0,0,232,Blocks.BARRIER);
            for(int z=-23;z<=231;z++) {
            int shore=z<136 ? fireCenterX(z)-2 : -2;
            // Source water directly touches the three-block route's left dirt face.
            // Its floor and outer caps seal it; no barrier sits above or beside the route.
            fill(l,o,-95,-1,z,shore,0,z,Blocks.WATER);
        }
        for(int x=4;x<=96;x++) for(int z=-24;z<=232;z++) {
            if(x<=fireCenterX(z)+firePathHalfWidth(z)+1 || Math.hypot(x,z-FIRE_CENTER_Z)<49) continue;
            int ground=forestHeight(x,z);
            if(ground>0) fill(l,o,x,0,z,x,ground-1,z,Blocks.DIRT);
            block(l,o,x,ground,z,Blocks.GRASS_BLOCK);
        }
        for(int z=-16;z<=224;z+=8) for(int x=8;x<=88;x+=8) {
            if(Math.hypot(x,z-FIRE_CENTER_Z)<49) continue;
            int ground=forestHeight(x,z), height=ground+4+l.getRandom().nextInt(3);
            String[] families={"spiritwood","great_tree","pale","dreambloom","duskwood"};
            String family=families[l.getRandom().nextInt(families.length)];
            int lace=l.getRandom().nextInt(3);
            if(lace>0) family=(lace==1?"vael_laced_":"amber_laced_")+family;
            Block log=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha",family+"_log"));
            Block foliage=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha",family+"_leaves"));
            fill(l,o,x,ground+1,z,x,height,z,log);
            for(BlockPos leaves:BlockPos.betweenClosed(o.offset(x-2,height-1,z-2),o.offset(x+2,height+1,z+2)))
                l.setBlock(leaves,foliage.defaultBlockState().setValue(BlockStateProperties.PERSISTENT,true),SCRIPTED_FLAGS);
        }
        // Same concave flank/rib profile as VolcanoConeDensity, with a sealed bounded crater.
        for(int x=-48;x<=48;x++) for(int z=FIRE_CENTER_Z-48;z<=FIRE_CENTER_Z+48;z++) {
            double distance=Math.hypot(x,z-FIRE_CENTER_Z);
            if(distance>48) continue;
            fill(l,o,x,-8,z,x,calderaHeight(x,z),z,
                    Math.floorMod(x+z,5)==0 ? Blocks.CALCITE : Blocks.AMETHYST_BLOCK);
            if(distance<=FIRE_CRATER_RADIUS) {
                fill(l,o,x,FIRE_LAVA_Y+1,z,x,32,z,Blocks.AIR);
                block(l,o,x,FIRE_LAVA_Y,z,Blocks.LAVA);
            }
        }
        for(int z=-2;z<=FIRE_SUMMIT_Z;z++) {
            int y=fireHeight(z), cx=fireCenterX(z), half=firePathHalfWidth(z);
            boolean volcano=fireOnVolcanoSlope(z);
            fill(l,o,cx-half,y-2,z,cx+half,y,z,volcano ? Blocks.BLACKSTONE : Blocks.DIRT);
            for(int x=cx-half;x<=cx+half;x++) block(l,o,x,y,z,volcano ? Blocks.OBSIDIAN : Blocks.GRASS_BLOCK);
        }
        for(int[] pit:FIRE_PITS) for(int z=pit[1];z<pit[1]+pit[2];z++) {
            int y=fireHeight(z), cx=fireCenterX(z);
            // Seal the outer edge even where the left ocean touches the pass; a lane of the wide
            // early path keeps its grass top.
            fill(l,o,cx+pit[0]*2,y-2,z,cx+pit[0]*2,firePathHalfWidth(z)>=2 ? y-1 : y,z,Blocks.AMETHYST_BLOCK);
            // Recess lava one block below the route across the side and middle lanes.
            for(int lane=0;lane<FIRE_PIT_WIDTH;lane++) {
                int x=cx+pit[0]*(1-lane);
                block(l,o,x,y-2,z,Blocks.AMETHYST_BLOCK);
                block(l,o,x,y,z,Blocks.AIR);
                block(l,o,x,y-1,z,Blocks.LAVA);
            }
            // The opposite lane stays dry, with a half-step out of the lava.
            l.setBlock(o.offset(cx-pit[0],y,z),Blocks.STONE_SLAB.defaultBlockState(),SCRIPTED_FLAGS);
        }
        // FIRE is placed only by the running controller, never during preparation/intro.
    }

    private static final net.minecraft.world.level.levelgen.synth.SimplexNoise HILLS=
            new net.minecraft.world.level.levelgen.synth.SimplexNoise(net.minecraft.util.RandomSource.create(0x46495245L));

    /** Rolling forest ground: layered noise rising gently from the route's edge into higher hills. */
    public static int forestHeight(int x,int z) {
        double broad=HILLS.getValue(x/46.0,z/46.0), mid=HILLS.getValue(x/19.0+31.7,z/19.0-12.3),
                fine=HILLS.getValue(x/8.0-7.1,z/8.0+4.9);
        double ridges=1-Math.abs(HILLS.getValue(x/27.0+90.1,z/27.0+55.3));
        double hills=3.2+3.6*broad+2.2*mid+.7*fine+2.6*ridges*ridges+Math.min(5,(x-3)*.06);
        double t=Math.clamp((x-3)/14.0,0,1);
        return (int)Math.round(Math.max(0,hills)*t*t*(3-2*t));
    }

    public static boolean firePitCell(int x,int z) {
        for(int[] pit:FIRE_PITS) {
            if(z<pit[1] || z>=pit[1]+pit[2]) continue;
            int cx=fireCenterX(z);
            for(int lane=0;lane<FIRE_PIT_WIDTH;lane++) if(x==cx+pit[0]*(1-lane)) return true;
        }
        return false;
    }

    public static int firePathHalfWidth(int z) {
        if(z<=0) return FIRE_PATH_START_HALF_WIDTH;
        if(z>=FIRE_PATH_TAPER_LENGTH) return 1;
        int narrowing=(z*5+FIRE_PATH_TAPER_LENGTH-1)/FIRE_PATH_TAPER_LENGTH;
        return FIRE_PATH_START_HALF_WIDTH-narrowing;
    }

    public static boolean waterPocketInterior(int dx,int dy,int dz) { return waterPocketInterior(dx,dy,dz,WATER_POCKET_RADIUS); }
    public static boolean waterPocketShell(int dx,int dy,int dz) { return waterPocketShell(dx,dy,dz,WATER_POCKET_RADIUS); }
    public static boolean waterPocketInterior(int dx,int dy,int dz,int radius) {
        return dx*dx+dy*dy+dz*dz<=(radius-1)*(radius-1);
    }
    public static boolean waterPocketShell(int dx,int dy,int dz,int radius) {
        int distanceSquared=dx*dx+dy*dy+dz*dz;
        return !waterPocketInterior(dx,dy,dz,radius) && distanceSquared<=radius*radius;
    }
    static boolean guardianRim(int x,int z) {
        int distanceSquared=x*x+z*z;
        int inner=GUARDIAN_RADIUS-2;
        return distanceSquared<=GUARDIAN_RADIUS*GUARDIAN_RADIUS && distanceSquared>=inner*inner;
    }

    /**
     * Four routes from their own starts. Each wanders within its lane and depth band; candidate layouts
     * are drawn until every route crosses others at most {@link #WATER_ROUTE_MAX_CROSSINGS} times, ideally
     * at least once, always at a clear depth difference. Three routes converge on the portal.
     */
    public static int[][][] waterRoutes(long seed) {
        int[][][] best=null; double bestScore=Double.MAX_VALUE;
        for(int attempt=0;attempt<400;attempt++) {
            int[][][] candidate=waterRouteCandidate(seed+attempt*0x632BE59BD9B4E019L);
            double score=waterRouteCrossingPenalty(candidate);
            if(score<bestScore) { best=candidate; bestScore=score; }
            if(score==0) break;
        }
        return best;
    }

    private static int[][][] waterRouteCandidate(long seed) {
        int[][][] routes=new int[WATER_ROUTE_COUNT][][];
        for(int route=0;route<routes.length;route++) {
            java.util.Random random=new java.util.Random(seed+route*0x9E3779B97F4A7C15L);
            boolean reachesPortal=route<routes.length-1;
            int endZ=reachesPortal ? WATER_PORTAL_Z : 141+random.nextInt(46);
            int lane=WATER_ROUTE_LANES[route],depth=WATER_ROUTE_DEPTHS[route];
            java.util.ArrayList<int[]> points=new java.util.ArrayList<>();
            int[] start=WATER_ROUTE_STARTS[route%WATER_ROUTE_STARTS.length];
            int x=start[0],y=start[1],z=start[2],wanderX=0,wanderY=0;
            points.add(new int[]{x,y,z});
            while(z<endZ) {
                int nextZ=Math.min(endZ,z+12+random.nextInt(10));
                int remaining=endZ-nextZ,nextX,nextY;
                if(reachesPortal && remaining<WATER_ROUTE_APPROACH) {
                    nextX=approach(x,0,30)+(remaining>0 ? random.nextInt(-3,4) : 0);
                    nextY=approach(y,WATER_PORTAL_Y,9)+(remaining>0 ? random.nextInt(-2,3) : 0);
                } else {
                    wanderX=Math.clamp(wanderX+random.nextInt(-14,15),-WATER_ROUTE_WANDER,WATER_ROUTE_WANDER);
                    wanderY=Math.clamp(wanderY+random.nextInt(-4,5),-WATER_ROUTE_DEPTH_WANDER,WATER_ROUTE_DEPTH_WANDER);
                    nextX=approach(x,lane+wanderX,22);
                    nextY=approach(y,depth+wanderY,7);
                }
                if(nextZ==endZ && reachesPortal) { nextX=0;nextY=WATER_PORTAL_Y; }
                nextX=Math.clamp(nextX,-(WATER_HALF_WIDTH-16),WATER_HALF_WIDTH-16);
                nextY=Math.clamp(nextY,WATER_BOTTOM_Y+4,-4);
                int[] next={nextX,nextY,nextZ};
                if(!waterRouteSegmentClear(x,y,z,next)) throw new IllegalStateException("Invalid Water route segment");
                points.add(next);
                x=next[0];y=next[1];z=next[2];
            }
            routes[route]=points.toArray(int[][]::new);
        }
        return routes;
    }

    /**
     * Crossings of route i with the others, seen from above, outside the shared start fan and the
     * portal approach. {@code depths} (optional) receives the depth difference at each crossing.
     */
    static int[] waterRouteCrossings(int[][][] routes,java.util.List<Double> depths) {
        int[] counts=new int[routes.length];
        for(int a=0;a<routes.length;a++) for(int b=a+1;b<routes.length;b++)
            for(int i=2;i<routes[a].length;i++) for(int j=2;j<routes[b].length;j++) {
                int[] p=routes[a][i-1],q=routes[a][i],r=routes[b][j-1],t=routes[b][j];
                if(Math.min(p[2],r[2])>=WATER_ROUTE_CONVERGENCE_Z) continue;
                double d=(q[0]-p[0])*(double)(t[2]-r[2])-(q[2]-p[2])*(double)(t[0]-r[0]);
                if(d==0) continue;
                double u=((r[0]-p[0])*(double)(t[2]-r[2])-(r[2]-p[2])*(double)(t[0]-r[0]))/d;
                double v=((r[0]-p[0])*(double)(q[2]-p[2])-(r[2]-p[2])*(double)(q[0]-p[0]))/d;
                if(u<0 || u>1 || v<0 || v>1) continue;
                if(p[2]+(q[2]-p[2])*u>=WATER_ROUTE_CONVERGENCE_Z) continue;
                counts[a]++; counts[b]++;
                if(depths!=null) depths.add(Math.abs(p[1]+(q[1]-p[1])*u-(r[1]+(t[1]-r[1])*v)));
            }
        return counts;
    }

    private static double waterRouteCrossingPenalty(int[][][] routes) {
        java.util.List<Double> depths=new java.util.ArrayList<>();
        double penalty=0;
        for(int count:waterRouteCrossings(routes,depths))
            penalty+=count>WATER_ROUTE_MAX_CROSSINGS ? 4*(count-WATER_ROUTE_MAX_CROSSINGS) : count==0 ? .5 : 0;
        for(double depth:depths) if(depth<WATER_ROUTE_CROSSING_DEPTH) penalty+=3;
        return penalty;
    }

    private static int approach(int value,int target,int maximumStep) {
        return value<target ? Math.min(target,value+maximumStep) : Math.max(target,value-maximumStep);
    }

    static boolean waterRouteSegmentClear(int x,int y,int z,int[] end) {
        double dx=end[0]-x,dy=end[1]-y,dz=end[2]-z;
        int samples=(int)Math.ceil(Math.sqrt(dx*dx+dy*dy+dz*dz)/2.0);
        for(int sample=0;sample<=samples;sample++) {
            double t=samples==0 ? 0 : sample/(double)samples;
            double px=x+dx*t,py=y+dy*t,pz=z+dz*t;
            if(!Double.isFinite(px)||!Double.isFinite(py)||!Double.isFinite(pz)) return false;
        }
        return true;
    }

    private static void waterPathMarkers(ServerLevel level,BlockPos origin,int[][][] routes) {
        java.util.HashSet<BlockPos> markers=new java.util.HashSet<>();
        for(int[][] route:routes) {
            int index=0;
            for(int segment=1;segment<route.length;segment++) {
                int[] from=route[segment-1],to=route[segment];
                double dx=to[0]-from[0],dy=to[1]-from[1],dz=to[2]-from[2];
                double length=Math.sqrt(dx*dx+dy*dy+dz*dz);
                int steps=Math.max(1,(int)Math.ceil(length/WATER_ROUTE_MARKER_SPACING));
                for(int step=segment==1?0:1;step<=steps;step++,index++) {
                    // Only every WATER_ROUTE_MARKER_KEEP-th waylight is lit; the route stays readable but dim.
                    if(index%WATER_ROUTE_MARKER_KEEP!=0) continue;
                    double t=step/(double)steps;
                    markers.add(origin.offset((int)Math.round(from[0]+dx*t),
                            (int)Math.round(from[1]+dy*t),(int)Math.round(from[2]+dz*t)));
                }
            }
        }
        for(BlockPos marker:markers) if(Math.abs(marker.getX()-(origin.getX()))>1
                || Math.abs(marker.getY()-(origin.getY()+WATER_PORTAL_Y))>3
                || Math.abs(marker.getZ()-(origin.getZ()+WATER_PORTAL_Z))>1) {
            if(!level.getBlockState(marker).is(Blocks.WATER)) continue;
            level.setBlock(marker,Blocks.SEA_LANTERN.defaultBlockState(),SCRIPTED_FLAGS);
        }
    }

    /** The crater is hollow to its contained lava; the flank cannot write outside radius48. */
    static int calderaHeight(int x,int z) {
        double d=Math.hypot(x,z-FIRE_CENTER_Z);
        if(d<=FIRE_CRATER_RADIUS) return -8;
        if(d>=48) return 0;
        double t=(48-d)/(48-FIRE_CRATER_RADIUS);
        double rib=0.5+0.5*Math.sin(Math.atan2(z-FIRE_CENTER_Z,x)*7);
        return (int)Math.floor(20*Math.pow(t,1.75)*(1-0.14*rib*rib*rib*Math.min(1,(d-8)/16)));
    }
    /** The climb up the volcano starts here; from this row on the path is obsidian. */
    public static boolean fireOnVolcanoSlope(int z) { return z>=FIRE_SUMMIT_Z-39; }
    public static int fireHeight(int z) {
        double t=Math.max(0,Math.min(1,(z-(FIRE_SUMMIT_Z-39))/39.0));
        return (int)Math.floor(FIRE_SUMMIT_HEIGHT*Math.pow(t,1.75));
    }
    public static int fireCenterX(int z) { return z>=136 ? 0 : (int)Math.round(Math.sin(z/17.0)); }
    static void airPlatform(ServerLevel l,BlockPos o,int index,Block material) {
        int[] a=AIR[index];
        fill(l,o,a[0]-1,a[1],a[2]-1,a[0]+1,a[1],a[2]+1,material);
    }

    static void doorway(ServerLevel l, BlockPos o, int x, int y, int z) {
        fill(l,o,x-2,y,z,x-2,y+4,z,Blocks.QUARTZ_PILLAR);
        fill(l,o,x+2,y,z,x+2,y+4,z,Blocks.QUARTZ_PILLAR);
        fill(l,o,x-2,y+4,z,x+2,y+4,z,Blocks.QUARTZ_BLOCK);
    }

    /**
     * Populate a panel with an automatically joined eight-tile perimeter. Panels are seen from their north
     * face (the player walks +z), where a texture's left edge lies on the east (+x) side: maxX is "left".
     */
    static void mirrorPanel(ServerLevel level,BlockPos origin,int minX,int maxX,int minY,int maxY,int z,int corruptedSide) {
        for(int x=minX;x<=maxX;x++) for(int y=minY;y<=maxY;y++) {
            BlockPos pos=origin.offset(x,y,z);
            if(x==minX || x==maxX || y==minY || y==maxY) {
                boolean left=x==maxX, right=x==minX;
                Block frame=y==minY ? left ? AgarthaBlocks.MIRROR_FRAME_CORNER_BOTTOM_LEFT.get()
                    : right ? AgarthaBlocks.MIRROR_FRAME_CORNER_BOTTOM_RIGHT.get()
                    : AgarthaBlocks.MIRROR_FRAME_BOTTOM.get()
                    : y==maxY ? left ? AgarthaBlocks.MIRROR_FRAME_CORNER_TOP_LEFT.get()
                    : right ? AgarthaBlocks.MIRROR_FRAME_CORNER_TOP_RIGHT.get()
                    : AgarthaBlocks.MIRROR_FRAME_TOP.get()
                    : left ? AgarthaBlocks.MIRROR_FRAME_LEFT.get() : AgarthaBlocks.MIRROR_FRAME_RIGHT.get();
                level.setBlock(pos,frame.defaultBlockState(),SCRIPTED_FLAGS);
            } else {
                Block tile=corruptedSide!=0 && Integer.signum(x)==corruptedSide
                        ? AgarthaBlocks.MIRROR_CORRUPTED.get() : AgarthaBlocks.MIRROR.get();
                block(level,origin,x,y,z,tile);
            }
        }
    }
    static void block(ServerLevel l, BlockPos o, int x,int y,int z,Block b) {
        l.setBlock(o.offset(x,y,z),b.defaultBlockState(),SCRIPTED_FLAGS);
    }
    static void fill(ServerLevel l, BlockPos o,int x1,int y1,int z1,int x2,int y2,int z2,Block b) {
        for(BlockPos p : BlockPos.betweenClosed(o.offset(x1,y1,z1),o.offset(x2,y2,z2)))
            l.setBlock(p,b.defaultBlockState(),SCRIPTED_FLAGS);
    }
}
