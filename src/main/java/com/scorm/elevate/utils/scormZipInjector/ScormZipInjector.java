package com.scorm.elevate.utils.scormZipInjector;
import org.springframework.stereotype.Component;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

@Component
public class ScormZipInjector {

    public byte[] injectOrOverwrite(byte[] originalZip, Map<String, byte[]> newEntries) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos);
             ZipInputStream zis = new ZipInputStream(new java.io.ByteArrayInputStream(originalZip))) {

            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (newEntries.containsKey(name)) {
                    zis.closeEntry();
                    continue;
                }
                zos.putNextEntry(new ZipEntry(name));
                zis.transferTo(zos);
                zos.closeEntry();
                zis.closeEntry();
            }

            for (Map.Entry<String, byte[]> e : newEntries.entrySet()) {
                zos.putNextEntry(new ZipEntry(e.getKey()));
                zos.write(e.getValue());
                zos.closeEntry();
            }

            zos.finish();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to inject viewer assets into SCORM zip", e);
        }
    }

    public byte[] wrapSingleFileAsZip(String assetFileName, byte[] assetBytes, String viewerHtml) {
        String safeAssetName = "index.html".equalsIgnoreCase(assetFileName)
                ? "asset_" + assetFileName
                : assetFileName;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos)) {

            zos.putNextEntry(new ZipEntry("index.html"));
            zos.write(viewerHtml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry(safeAssetName));
            zos.write(assetBytes);
            zos.closeEntry();

            zos.finish();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to build viewer-wrapped zip", e);
        }
    }
}