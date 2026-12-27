package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.world.AgarthaBiomeSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Climate;

/** Probes climate partitions without generating chunks; seeded surface-region width evidence. */
public final class ClimateValidation {
    public static JsonObject run(ServerLevel l){
        var generator=l.getChunkSource().getGenerator();var source=(AgarthaBiomeSource)generator.getBiomeSource();
        JsonObject out=new JsonObject();int tested=0,failures=0;
        for(float t=-.54F;t<-.28F;t+=.04F)for(float c=-.61F;c<-.40F;c+=.02F)for(float h:new float[]{-.8F,0,.8F}){
            var biome=source.biomeAtClimate(Climate.target(t,h,c,0,.5F,0));tested++;
            if(!biome.unwrapKey().orElseThrow().identifier().getPath().equals("icy_seas"))failures++;
        }
        out.addProperty("cold_shelf_probes",tested);out.addProperty("cold_shelf_failures",failures);
        int shoreTested=0,shoreFailures=0;
        for(float t=-.54F;t<-.24F;t+=.04F)for(float c=-.395F;c<-.35F;c+=.01F)
            for(float h:new float[]{-.8F,0,.8F}){
                var biome=source.biomeAtClimate(Climate.target(t,h,c,.6F,.5F,0));shoreTested++;
                if(!biome.unwrapKey().orElseThrow().identifier().getPath().equals("snowy_beach"))shoreFailures++;
            }
        out.addProperty("icy_shore_probes",shoreTested);out.addProperty("icy_shore_failures",shoreFailures);
        var sampler=l.getChunkSource().randomState().sampler();var widths=new JsonArray();var coverage=new JsonObject();
        int step=32,extent=4096;
        for(int z=-extent;z<=extent;z+=256){String previous="";int length=0;
            for(int x=-extent;x<=extent;x+=step){
                String biome=source.getNoiseBiome(x>>2,140>>2,z>>2,sampler).unwrapKey().orElseThrow().identifier().getPath();
                coverage.addProperty(biome,coverage.has(biome)?coverage.get(biome).getAsInt()+1:1);
                if(biome.equals(previous))length+=step;else{if(length>0)widths.add(length);previous=biome;length=step;}
            }
            if(length>0)widths.add(length);
        }
        out.add("region_widths_blocks",widths);out.add("coverage_samples",coverage);out.addProperty("sample_step_blocks",step);
        out.addProperty("extent_blocks",extent);out.addProperty("transect_spacing_blocks",256);out.addProperty("sample_y",140);
        return out;
    }
    private ClimateValidation(){}
}
