package dev.agartha.config;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Overlay only edited files, leaving all other data pack priorities untouched. */
final class TuningPack extends AbstractPackResources implements Pack.ResourcesSupplier {
    private final Map<String, byte[]> files;

    TuningPack(Map<String, byte[]> files) {
        super(new PackLocationInfo("agartha_tuning", Component.literal("Agartha Tunables"),
                PackSource.BUILT_IN, Optional.empty()));
        this.files = files;
    }

    void find(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        event.addRepositorySource(output -> output.accept(new Pack(location(), this,
                new Pack.Metadata(location().title(), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of()),
                new PackSelectionConfig(true, Pack.Position.TOP, true))));
    }

    @Override public PackResources openPrimary(PackLocationInfo info) { return this; }
    @Override public PackResources openFull(PackLocationInfo info, Pack.Metadata metadata) { return this; }
    @Override public IoSupplier<InputStream> getRootResource(String... parts) { return null; }
    @Override public Set<String> getNamespaces(PackType type) {
        return type == PackType.SERVER_DATA ? Set.of("agartha") : Set.of();
    }
    @Override public IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        byte[] bytes = files.get(id.getPath());
        return bytes != null && getNamespaces(type).contains(id.getNamespace()) ? () -> new ByteArrayInputStream(bytes) : null;
    }
    @Override public void listResources(PackType type, String namespace, String prefix, ResourceOutput output) {
        if (!getNamespaces(type).contains(namespace)) return;
        files.forEach((path, bytes) -> {
            if (prefix.isEmpty() || path.startsWith(prefix + "/"))
                output.accept(Identifier.fromNamespaceAndPath(namespace, path), () -> new ByteArrayInputStream(bytes));
        });
    }
    @Override public void close() {}
}
