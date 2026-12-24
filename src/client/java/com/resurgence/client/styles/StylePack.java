package com.resurgence.client.styles;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The chosen styles as a resource pack in memory. It lies on top of all others and is not in the list of packs. */
public final class StylePack implements PackResources {
    static final String ID = "resurgence-styles";
    private static final String SPRITES = "textures/gui/sprites/";
    private static final PackLocationInfo LOCATION =
            new PackLocationInfo(ID, Component.literal("Resurgence Styles"), PackSource.BUILT_IN, Optional.empty());

    static volatile StylePack current = new StylePack(Map.of());

    private final Map<Identifier, byte[]> files = new HashMap<>();
    private final Set<Identifier> sprites = new HashSet<>();

    StylePack(Map<String, byte[]> files) {
        files.forEach((path, content) -> {
            Identifier id = Identifier.tryBuild("minecraft", path);
            if (id == null) {
                return; // a pack with letters the game does not allow: it would not load there either
            }
            this.files.put(id, content);
            if (path.startsWith(SPRITES) && path.endsWith(".png")) {
                sprites.add(id.withPath(path.substring(SPRITES.length(), path.length() - 4)));
            }
        });
    }

    /** Whether a style was chosen for this texture. Dark Mode leaves those alone. */
    public static boolean hasTexture(Identifier texture) {
        return current.files.containsKey(texture);
    }

    public static boolean hasSprite(Identifier sprite) {
        return current.sprites.contains(sprite);
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... path) {
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        byte[] file = type == PackType.CLIENT_RESOURCES ? files.get(id) : null;
        return file == null ? null : () -> new ByteArrayInputStream(file);
    }

    @Override
    public void listResources(PackType type, String namespace, String folder, ResourceOutput out) {
        if (type == PackType.CLIENT_RESOURCES && namespace.equals("minecraft")) {
            String start = folder.isEmpty() || folder.endsWith("/") ? folder : folder + "/";
            files.forEach((id, file) -> {
                if (id.getPath().startsWith(start)) {
                    out.accept(id, () -> new ByteArrayInputStream(file));
                }
            });
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? Set.of("minecraft") : Set.of();
    }

    @Override
    public <T> T getMetadataSection(MetadataSectionType<T> type) {
        return null;
    }

    @Override
    public PackLocationInfo location() {
        return LOCATION;
    }

    @Override
    public void close() {}
}
