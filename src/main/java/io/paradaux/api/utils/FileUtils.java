package io.paradaux.api.utils;

import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@Slf4j
public class FileUtils {

    private static final OkHttpClient client = new OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(Duration.ofSeconds(30))
            .readTimeout(Duration.ofMinutes(2))
            .build();

    /**
     * Downloads a ZIP file from the given URL (HTTP basic auth) and extracts it to
     * the specified directory. The archive is downloaded once, to a temporary file
     * that is removed afterwards.
     *
     * @param url The URL to download from
     * @param extractDir The directory path where files should be extracted
     * @throws IOException if download or extraction fails
     */
    public static void downloadAndExtractZip(String url, Path extractDir, String username, String password) throws IOException {
        String basicAuth = "Basic " + Base64.getEncoder()
                .encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
        log.info("Downloading ZIP from URL: {}", url);

        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", basicAuth)
                .build();

        Path zipFile = Files.createTempFile("download-", ".zip");
        try {
            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new IOException("Download failed: " + response.code() + " " + response.message());
                }
                try (InputStream in = response.body().byteStream()) {
                    Files.copy(in, zipFile, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            extractZip(zipFile, extractDir);
        } finally {
            Files.deleteIfExists(zipFile);
        }
    }

    /**
     * Extracts a ZIP archive into the given directory. If every entry sits under a
     * single root folder, that folder is stripped so its contents land directly in
     * {@code extractDir}. Entries that would resolve outside {@code extractDir}
     * are rejected.
     */
    public static void extractZip(Path zipPath, Path extractDir) throws IOException {
        Path targetRoot = extractDir.toAbsolutePath().normalize();
        Files.createDirectories(targetRoot);

        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            List<? extends ZipEntry> entries = zip.stream().toList();
            String commonRoot = commonRoot(entries);

            for (ZipEntry entry : entries) {
                String name = entry.getName();
                if (commonRoot != null) {
                    name = name.substring(commonRoot.length());
                }
                if (name.isEmpty()) {
                    continue;
                }

                Path target = targetRoot.resolve(name).normalize();
                if (!target.startsWith(targetRoot)) {
                    throw new IOException("ZIP entry escapes the extraction directory: " + entry.getName());
                }

                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    try (InputStream in = zip.getInputStream(entry)) {
                        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }
    }

    /** Returns the single top-level folder ("name/") shared by every entry, or null. */
    private static String commonRoot(List<? extends ZipEntry> entries) {
        if (entries.isEmpty()) {
            return null;
        }
        String first = entries.getFirst().getName();
        int slash = first.indexOf('/');
        if (slash <= 0) {
            return null;
        }
        String root = first.substring(0, slash + 1);
        return entries.stream().allMatch(e -> e.getName().startsWith(root)) ? root : null;
    }
}
