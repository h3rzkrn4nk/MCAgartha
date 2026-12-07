package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MirrorFrameAssetsTest {
    private static final Path ASSETS=Path.of(System.getProperty("agartha.resources","src/main/resources"))
            .resolve("assets/agartha");

    @Test void allFrameShapesResolveToBaseAndFullbrightTextures() throws Exception {
        var variants=JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/mirror_frame.json")))
                .getAsJsonObject().getAsJsonObject("variants");
        assertEquals(8,variants.size());
        for(int shape=0;shape<8;shape++) {
            var variant=variants.getAsJsonObject("shape="+shape);
            assertNotNull(variant);
            String model=variant.get("model").getAsString().split(":",2)[1];
            var data=JsonParser.parseString(Files.readString(ASSETS.resolve("models/"+model+".json")))
                    .getAsJsonObject();
            assertEquals("minecraft:translucent",data.get("render_type").getAsString());
            var textures=data.getAsJsonObject("textures");
            for(String key:new String[]{"base","glow"}) {
                String texture=textures.get(key).getAsString().split(":",2)[1];
                assertTrue(Files.isRegularFile(ASSETS.resolve("textures/"+texture+".png")));
            }
            var elements=data.getAsJsonArray("elements");
            assertEquals(2,elements.size());
            // 1.21.1: light_emission is converted to neoforge_data.block_light (tools/port_to_1_21_1.py).
            assertEquals(15,elements.get(1).getAsJsonObject().getAsJsonObject("neoforge_data").get("block_light").getAsInt());
            for(var element:elements) for(String end:new String[]{"from","to"})
                for(var coordinate:element.getAsJsonObject().getAsJsonArray(end))
                    assertTrue(coordinate.getAsDouble()>=0 && coordinate.getAsDouble()<=16);
        }
    }

    @Test void frameEdgesAndCornersAreSeparatePlaceableBlocks() throws Exception {
        String[][] parts={
                {"mirror_frame_left","mirror_frame_edge_left"},
                {"mirror_frame_right","mirror_frame_edge_right"},
                {"mirror_frame_top","mirror_frame_edge_top"},
                {"mirror_frame_bottom","mirror_frame_edge_bottom"},
                {"mirror_frame_corner_bottom_left","mirror_frame_corner_bottom_left"},
                {"mirror_frame_corner_bottom_right","mirror_frame_corner_bottom_right"},
                {"mirror_frame_corner_top_left","mirror_frame_corner_top_left"},
                {"mirror_frame_corner_top_right","mirror_frame_corner_top_right"}
        };
        for(String[] part:parts) {
            String block=part[0],model=part[1];
            var state=JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/"+block+".json")))
                    .getAsJsonObject().getAsJsonObject("variants").getAsJsonObject("");
            assertEquals("agartha:block/"+model,state.get("model").getAsString());
            var item=JsonParser.parseString(Files.readString(ASSETS.resolve("items/"+block+".json")))
                    .getAsJsonObject().getAsJsonObject("model");
            assertEquals("agartha:item/"+block,item.get("model").getAsString());
            var itemModel=JsonParser.parseString(Files.readString(ASSETS.resolve("models/item/"+block+".json")))
                    .getAsJsonObject();
            assertEquals("agartha:block/"+model,itemModel.get("parent").getAsString());
        }
    }
}
