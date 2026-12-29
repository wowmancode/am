package com.wowmancode.customfx;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Filesystem operations shared by the Android document picker and JVM tests. */
final class ProjectsZip {
    interface Destination { OutputStream open() throws IOException; }
    interface Validator { boolean valid(String xml) throws Exception; }

    private static final long LIMIT = 512L << 20;
    private static final String ID = "[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}\\.xml";

    private static long copy(InputStream in, OutputStream out, long limit) throws IOException {
        byte[] buffer = new byte[32768];
        long size = 0;
        for (int n; (n = in.read(buffer)) != -1;) {
            if ((size += n) > limit) throw new IOException("Project archive too large");
            out.write(buffer, 0, n);
        }
        return size;
    }

    static String save(File dir, Destination destination) throws IOException {
        File[] files = dir.listFiles(f -> f.isFile() && f.getName().matches(ID));
        if (files == null || files.length == 0) throw new IOException("No saved projects found");
        long remaining = LIMIT;
        for (File f : files)
            if (f.length() > (32L << 20) || (remaining -= f.length()) < 0)
                throw new IOException("Project size limit exceeded");
        try (OutputStream stream = destination.open();
             ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(stream))) {
            for (File file : files) {
                zip.putNextEntry(new ZipEntry(file.getName()));
                try (InputStream in = new FileInputStream(file)) { copy(in, zip, 32L << 20); }
                zip.closeEntry();
            }
        }
        return "Backed up " + files.length + " projects";
    }

    static String load(File dir, File cache, InputStream archive, Validator validator) throws Exception {
        File tmp = File.createTempFile("projects", ".zip", cache);
        Map<File, File> staged = new LinkedHashMap<>();
        int added = 0;
        try {
            try (OutputStream out = new FileOutputStream(tmp)) { copy(archive, out, LIMIT + (8L << 20)); }
            try (ZipFile zip = new ZipFile(tmp)) {
                long remaining = LIMIT;
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (!name.matches(ID)) throw new IOException("Expected project XML files");
                    File target = new File(dir, name);
                    if (staged.containsKey(target)) throw new IOException("Duplicate project ID");
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    CRC32 crc = new CRC32();
                    try (InputStream in = new CheckedInputStream(zip.getInputStream(entry), crc)) {
                        remaining -= copy(in, bytes, Math.min(remaining, 32L << 20));
                    }
                    String xml = bytes.toString("UTF-8");
                    if (crc.getValue() != entry.getCrc() || xml.contains("<!DOCTYPE") ||
                        !validator.valid(xml)) throw new IOException("Invalid project");
                    File stage = File.createTempFile("restore", ".part", dir);
                    staged.put(target, stage);
                    try (OutputStream out = new FileOutputStream(stage)) { bytes.writeTo(out); }
                }
            }
            if (staged.isEmpty()) throw new IOException("Empty archive");
            for (Map.Entry<File, File> item : staged.entrySet()) {
                File dest = item.getKey();
                if (dest.exists() || new File(dest+"bak").exists() || new File(dest+"tmp").exists() || new File(dest+".bak").exists()) continue;
                if (!item.getValue().renameTo(dest)) throw new IOException("Saved " + added + " before write failure");
                added++;
            }
            return "Imported " + added + " projects, skipped " + (staged.size() - added);
        } finally {
            for (File file : staged.values()) file.delete();
            tmp.delete();
        }
    }
}
