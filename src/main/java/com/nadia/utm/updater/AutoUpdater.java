package com.nadia.utm.updater;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nadia.utm.config.utmCommonConfig;
import com.nadia.utm.utm;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

public class AutoUpdater {
    public static String CURRENT_VERSION = "0.0.0-INTERNAL";
    public static boolean ToastReady = false;
    public static boolean ToastTarget = false;
    public static String VersionTarget = "unchecked";

    private static final String MANIFEST_URL = "https://raw.githubusercontent.com/nadia8666/utm/update-manifest/manifests/";
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(10)).build();
    private static boolean swapped = false;

    public static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "utmAutoUpdater");
        thread.setDaemon(true);
        return thread;
    });

    public static void startAutoUpdateLoop() {
        if (!FMLEnvironment.production) return;

        SCHEDULER.execute(() -> {
            try (Stream<Path> entries = Files.list(FMLPaths.MODSDIR.get())) {
                entries.filter(file -> file.getFileName().toString().contains(".utm_update")).forEach(file -> file.toFile().delete());
            } catch (IOException e) {
                utm.LOGGER.warn("[UTM] Failed to clean up old updates", e);
            }
        });

        SCHEDULER.scheduleWithFixedDelay(() -> {
            if (utmCommonConfig.AUTO_UPDATE_ENABLED.get()) checkForUpdate();
        }, 0, 30, TimeUnit.MINUTES);
    }

    public static void checkForUpdate() {
        checkForUpdate(false);
    }

    public static void checkForUpdate(boolean forced) {
        SCHEDULER.execute(() -> {
            boolean updating = false;

            try {
                String branch = VersionInfo.branch();
                HttpRequest manifestRequest = HttpRequest.newBuilder(URI.create(MANIFEST_URL + branch + ".json")).timeout(Duration.ofSeconds(30)).header("User-Agent", "utm-updater").build();
                HttpResponse<String> manifest = HTTP_CLIENT.send(manifestRequest, HttpResponse.BodyHandlers.ofString());

                if (manifest.statusCode() == 404) {
                    utm.LOGGER.warn("[UTM] No release found for branch {}", branch);
                    return;
                }
                if (manifest.statusCode() != 200)
                    throw new IOException("manifest query failed: " + manifest.statusCode());

                JsonObject json = JsonParser.parseString(manifest.body()).getAsJsonObject();
                String version = json.get("version").getAsString();
                String tag = json.get("tag").getAsString();

                if (!branch.equals(json.get("branch").getAsString()) || !version.matches("\\d+\\.\\d+\\.\\d+") || !tag.equals("v" + version + "-" + branch))
                    throw new IOException("invalid manifest: " + json);

                if (!forced && CURRENT_VERSION.matches("\\d+\\.\\d+\\.\\d+") && new DefaultArtifactVersion(version).compareTo(new DefaultArtifactVersion(CURRENT_VERSION)) <= 0)
                    return;

                updating = true;

                Path jar = ModList.get().getModFileById(utm.MODID).getFile().getFilePath();
                if (!Files.isRegularFile(jar)) throw new IOException("loaded mod is not a jar file: " + jar);

                Path download = jar.resolveSibling(jar.getFileName() + ".utm_update");
                Path backup = jar.resolveSibling(jar.getFileName() + ".utm_update.old");

                String downloadUrl = json.get((utm.isServer() ? "server" : "client") + "DownloadUrl").getAsString();
                HttpRequest downloadRequest = HttpRequest.newBuilder(URI.create(downloadUrl)).timeout(Duration.ofSeconds(30)).header("User-Agent", "utm-updater").build();
                HttpResponse<Path> response = HTTP_CLIENT.send(downloadRequest, HttpResponse.BodyHandlers.ofFile(download, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING));
                if (response.statusCode() != 200) throw new IOException("download failed: " + response.statusCode());

                try (ZipFile zip = new ZipFile(download.toFile())) {
                    if (zip.getEntry("META-INF/neoforge.mods.toml") == null)
                        throw new IOException("download is not a mod jar");
                }

                if (swapped) {
                    Files.move(download, jar, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.move(jar, backup, StandardCopyOption.REPLACE_EXISTING);
                    try {
                        Files.move(download, jar);
                    } catch (IOException e) {
                        Files.move(backup, jar);
                        throw e;
                    }
                    swapped = true;
                }

                CURRENT_VERSION = version;
                VersionTarget = tag;
                utm.LOGGER.info("[UTM] Update installed to {}, please restart Minecraft!", jar);
            } catch (Exception e) {
                utm.LOGGER.warn("[UTM] Update failed", e);
                if (!updating) return;
                VersionTarget = "FAILED";
            }

            if (utm.isClient()) {
                ToastTarget = true;
                NeoForge.EVENT_BUS.post(new ToastDisplaySignal());
            }
        });
    }
}
