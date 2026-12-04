package com.nadia.utm.updater;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nadia.utm.config.utmCommonConfig;
import com.nadia.utm.utm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static net.neoforged.fml.loading.FMLLoader.getDist;


public class AutoUpdater {
    private record Release(String tag, String version, String downloadUrl) {
    }

    public static String CURRENT_VERSION = "0.0.0-INTERNAL";

    private static final String MANIFEST_URL = "https://raw.githubusercontent.com/nadia8666/utm/update-manifest/manifests/";

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();


    private static CompletableFuture<@Nullable Release> getLatestRelease() {
        String branch = VersionInfo.branch();

        if (branch.equals("unknown") || branch.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(MANIFEST_URL + branch + ".json")).header("User-Agent", "utm-update").header("Accept", "application/json").GET().build();

        return HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
            if (response.statusCode() == 404) {
                return null;
            }

            if (response.statusCode() != 200) {
                throw new RuntimeException("[UTM] Manifest query failed: " + response.statusCode());
            }

            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();

            String manifestBranch = json.get("branch").getAsString();
            String version = json.get("version").getAsString();
            String tag = json.get("tag").getAsString();
            String downloadUrl = json.get("downloadUrl").getAsString();

            if (!branch.equals(manifestBranch)) {
                throw new RuntimeException("[UTM] Manifest branch mismatch");
            }

            if (!version.matches("\\d+\\.\\d+\\.\\d+")) {
                throw new RuntimeException("[UTM] Invalid manifest version: " + version);
            }

            if (!tag.equals("v" + version + "-" + branch)) {
                throw new RuntimeException("[UTM] Manifest tag mismatch?? " + version + " " + branch);
            }

            return new Release(tag, version, downloadUrl);
        });
    }


    private static int compareVersions(String a, String b) {
        String[] partsA = a.split("\\.");
        String[] partsB = b.split("\\.");

        for (int i = 0; i < 3; i++) {
            int versionA = Integer.parseInt(partsA[i]);
            int versionB = Integer.parseInt(partsB[i]);

            int comparison = Integer.compare(versionA, versionB);

            if (comparison != 0) return comparison;
        }

        return 0;
    }

    public static void checkForUpdate() {
        checkForUpdate(null);
    }

    public static void checkForUpdate(@Nullable Boolean forceUpdate) {
        getLatestRelease().thenAccept(release -> {
            if (release == null) {
                utm.LOGGER.warn("[UTM] No valid release found for branch {}", VersionInfo.branch());
                return;
            }

            try {
                tryMigrateVersion();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }

            boolean forced = Boolean.TRUE.equals(forceUpdate);

            if (!forced && CURRENT_VERSION.matches("\\d+\\.\\d+\\.\\d+") && compareVersions(release.version(), CURRENT_VERSION) <= 0) {
                return;
            }

            startUpdate(release.downloadUrl(), release.tag(), release.version());
        }).exceptionally(e -> {
            utm.LOGGER.warn("[UTM] Version check failed: {}", e.getMessage());
            return null;
        });
    }

    private static CompletableFuture<Path> downloadUpdate(String downloadUrl, Path targetPath) {
        URI uri = URI.create(downloadUrl);

        HttpRequest request = HttpRequest.newBuilder().uri(uri).header("User-Agent", "utm-updater").GET().build();

        return HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofFile(targetPath)).thenApply(response -> {
            if (response.statusCode() == 200) {
                return response.body();
            }

            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException ignored) {
            }

            throw new RuntimeException("[UTM] HTTP Error: " + response.statusCode());
        });
    }

    public static boolean ToastReady = false;
    public static boolean ToastTarget = false;
    public static String VersionTarget = "unchecked";

    private static void startUpdate(String downloadUrl, String latestTag, String latestVersion) {
        Path modsFolder = FMLPaths.MODSDIR.get();

        Path installPath = modsFolder.resolve("utm.jar.utm_update");
        Path currentPath = modsFolder.resolve("utm.jar");
        CompletableFuture.runAsync(() -> {
            try {
                downloadUpdate(downloadUrl, installPath).get();
            } catch (Exception e) {
                utm.LOGGER.warn("[UTM] Failed to install update! {}", e.getMessage());
                return;
            }

            try {
                Files.move(currentPath, modsFolder.resolve("utm.jar.utm_update.old"), StandardCopyOption.REPLACE_EXISTING);
                Files.move(installPath, currentPath, StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception e) {
                utm.LOGGER.warn("[UTM] Failed to override utm jar! {}", e.getMessage());
                try {
                    Files.move(modsFolder.resolve("utm.jar.utm_update.old"), currentPath, StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception ignored) {
                }

                if (getDist() == Dist.CLIENT) {
                    VersionTarget = "FAILED";
                    ToastTarget = true;

                    NeoForge.EVENT_BUS.post(new ToastDisplaySignal());
                }

                return;
            }

            utm.LOGGER.info("[UTM] Update installed, please restart Minecraft!");
            CURRENT_VERSION = latestVersion;
            VersionTarget = latestTag;

            if (getDist() == Dist.CLIENT) {
                ToastTarget = true;

                NeoForge.EVENT_BUS.post(new ToastDisplaySignal());
            }
        });
    }

    private static void tryMigrateVersion() throws IOException {
        Path modsFolder = FMLPaths.MODSDIR.get();
        AtomicReference<Path> oldFile = new AtomicReference<>();

        try (Stream<Path> entries = Files.list(modsFolder)) {
            entries.forEach(file -> {
                if (file.toString().contains(".utm_update.old")) {
                    oldFile.set(file);
                }
            });
        }

        if (oldFile.get() != null) {
            try {
                Files.deleteIfExists(oldFile.get());

            } catch (Exception ignored) {
            }
        }

    }

    public static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "utm-AutoUpdater");
        thread.setDaemon(true);
        return thread;
    });

    public static void startAutoUpdateLoop() {
        if (!FMLEnvironment.production) return;

        SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                if (!utmCommonConfig.AUTO_UPDATE_ENABLED.get()) return;
                AutoUpdater.checkForUpdate();
            } catch (Exception e) {
                utm.LOGGER.info("[UTM] Auto update failed: {}", e.getMessage());
            }
        }, 0, 30, TimeUnit.MINUTES);
    }
}
