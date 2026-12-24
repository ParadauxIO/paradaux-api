package io.paradaux.api.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileUtilsTest {

    @TempDir
    Path tempDir;

    @Test
    void stripsTheSingleDatedRootFolderMaxMindShipsItsCsvsIn() throws IOException {
        Path zip = zip(Map.of(
                "GeoLite2-ASN-CSV_20261222/GeoLite2-ASN-Blocks-IPv4.csv", "v4",
                "GeoLite2-ASN-CSV_20261222/GeoLite2-ASN-Blocks-IPv6.csv", "v6"));
        Path out = tempDir.resolve("out");

        FileUtils.extractZip(zip, out);

        assertThat(out.resolve("GeoLite2-ASN-Blocks-IPv4.csv")).hasContent("v4");
        assertThat(out.resolve("GeoLite2-ASN-Blocks-IPv6.csv")).hasContent("v6");
    }

    @Test
    void keepsTheLayoutWhenEntriesDoNotShareARoot() throws IOException {
        Path zip = zip(Map.of("a/one.csv", "1", "b/two.csv", "2"));
        Path out = tempDir.resolve("out");

        FileUtils.extractZip(zip, out);

        assertThat(out.resolve("a/one.csv")).hasContent("1");
        assertThat(out.resolve("b/two.csv")).hasContent("2");
    }

    @Test
    void refusesEntriesThatWouldBeWrittenOutsideTheTargetDirectory() throws IOException {
        Path zip = zip(Map.of("safe.txt", "ok", "../escaped.txt", "nope"));
        Path out = tempDir.resolve("out");

        assertThatThrownBy(() -> FileUtils.extractZip(zip, out)).isInstanceOf(IOException.class);

        assertThat(tempDir.resolve("escaped.txt")).doesNotExist();
    }

    private Path zip(Map<String, String> entries) throws IOException {
        Path zip = Files.createTempFile(tempDir, "fixture-", ".zip");
        try (OutputStream out = Files.newOutputStream(zip); ZipOutputStream zos = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                zos.putNextEntry(new ZipEntry(entry.getKey()));
                zos.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        }
        return zip;
    }
}
