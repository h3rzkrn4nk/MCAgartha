package dev.agartha.validation;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.agartha.registry.AgarthaBlocks;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Forced placement diagnosis, then 500 real loaded server ticks to observe two cycles. */
public final class GeyserValidation {
    private static BlockPos vent;
    private static ServerLevel level;
    private static MinecraftServer server;
    private static JsonObject report,diagnostic;
    private static Path output;
    private static int ticks,activeTicks,idleTicks,starts,previousPhase=-1;
    private static boolean stop;
    public static boolean start(MinecraftServer s,ServerLevel l,JsonObject r,Path out,boolean shouldStop){
        var biomes=r.getAsJsonObject("biomes");
        if(!biomes.has("hot_springs") || !biomes.getAsJsonObject("hot_springs").get("found").getAsBoolean())return false;
        var p=biomes.getAsJsonObject("hot_springs").getAsJsonArray("position");
        int x=p.get(0).getAsInt(),z=p.get(2).getAsInt();
        var featureKey = net.minecraft.resources.ResourceKey.create(Registries.CONFIGURED_FEATURE,
            ResourceLocation.fromNamespaceAndPath("agartha", "geyser"));
        var feature = l.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(featureKey).value();
        diagnostic=new JsonObject(); int attempts=0,rejected=0;boolean unchanged=true;
        outer:for(int dx=-32;dx<=32;dx+=8)for(int dz=-32;dz<=32;dz+=8){
            var o=new BlockPos(x+dx,l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+dx,z+dz),z+dz);
            long before=footprintHash(l,o);attempts++;
            if(!feature.place(l,l.getChunkSource().getGenerator(),RandomSource.create(12345+attempts),o)){
                rejected++;unchanged&=before==footprintHash(l,o);continue;
            }
            for(int y=o.getY()-5;y<=o.getY();y++)if(l.getBlockState(o.atY(y)).is(AgarthaBlocks.GEYSER_VENT)){
                vent=o.atY(y);break outer;
            }
        }
        diagnostic.addProperty("forced_attempts",attempts);diagnostic.addProperty("rejected",rejected);
        diagnostic.addProperty("rejections_unchanged",unchanged);diagnostic.addProperty("placed",vent!=null);
        r.add("geyser_diagnostic",diagnostic);
        if(vent==null){write(r,out);return false;}
        diagnostic.addProperty("vent",vent.toShortString());
        diagnostic.addProperty("scheduled_initial_tick",l.getBlockTicks().hasScheduledTick(vent,AgarthaBlocks.GEYSER_VENT.get()));
        l.setChunkForced(vent.getX()>>4,vent.getZ()>>4,true);
        server=s;level=l;report=r;output=out;stop=shouldStop;return true;
    }
    private static long footprintHash(ServerLevel l,BlockPos o){
        long hash=1;
        for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++)for(int y=-6;y<=3;y++)hash=31*hash+l.getBlockState(o.offset(x,y,z)).hashCode();
        return hash;
    }
    public static void observe(BlockPos p,int phase,boolean ready){
        if(vent==null || !vent.equals(p))return;
        if(ready){if(phase<40)activeTicks++;else idleTicks++;if(phase<40 && (previousPhase>=40 || previousPhase<0))starts++;}
        previousPhase=phase;
    }
    public static void onTick(ServerTickEvent.Post e){
        if(vent==null || ++ticks<500)return;
        diagnostic.addProperty("observed_server_ticks",ticks);diagnostic.addProperty("active_vent_ticks",activeTicks);
        diagnostic.addProperty("idle_vent_ticks",idleTicks);diagnostic.addProperty("eruption_starts",starts);
        diagnostic.addProperty("repeats",starts>=2 && activeTicks>0 && idleTicks>0);
        diagnostic.addProperty("scheduled_next_tick",level.getBlockTicks().hasScheduledTick(vent,AgarthaBlocks.GEYSER_VENT.get()));
        write(report,output);level.setChunkForced(vent.getX()>>4,vent.getZ()>>4,false);vent=null;
        if(stop)SeedValidator.finish(server);
    }
    private static void write(JsonObject r,Path out){try{Files.writeString(out,new GsonBuilder().setPrettyPrinting().create().toJson(r));}
        catch(Exception ex){throw new IllegalStateException("Cannot write geyser evidence",ex);}}
    private GeyserValidation(){}
}
