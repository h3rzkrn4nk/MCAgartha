package dev.agartha.validation;

import com.google.gson.JsonObject;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Validation-only placement evidence; inert in ordinary play and speed benchmarks. */
public final class FeatureEvidence {
    private static final boolean ENABLED=!System.getProperty("agartha.validate","").isBlank();
    private static final ConcurrentHashMap<String,LongAdder[]> COUNTS=new ConcurrentHashMap<>();
    public static void record(String name,boolean success){
        if(!ENABLED)return;
        var pair=COUNTS.computeIfAbsent(name,k->new LongAdder[]{new LongAdder(),new LongAdder()});
        pair[0].increment();if(success)pair[1].increment();
    }
    public static JsonObject snapshot(){
        JsonObject out=new JsonObject();COUNTS.forEach((name,p)->{JsonObject row=new JsonObject();row.addProperty("attempts",p[0].sum());row.addProperty("placed",p[1].sum());out.add(name,row);});return out;
    }
    private FeatureEvidence(){}
}
