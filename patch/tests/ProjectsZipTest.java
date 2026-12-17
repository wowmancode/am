package com.wowmancode.customfx;

import java.io.*;
import java.nio.file.*;
import java.util.UUID;
import java.util.zip.*;

public class ProjectsZipTest {
    public static void main(String[] args) throws Exception {
        Path base = Files.createDirectory(Paths.get(args[0], "archives"));
        File from = Files.createDirectory(base.resolve("from")).toFile();
        File to = Files.createDirectory(base.resolve("to")).toFile();
        String a = UUID.randomUUID()+".xml", b = UUID.randomUUID()+".xml";
        byte[] scene = "<scene title='🐦'/>".getBytes("UTF-8");
        Files.write(from.toPath().resolve(a), scene);
        Files.write(from.toPath().resolve(b), scene);
        Files.write(from.toPath().resolve("pcache.json"), new byte[0]);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ProjectsZip.save(from, () -> out);
        Files.write(to.toPath().resolve(a), new byte[]{42});
        ProjectsZip.Validator validator = xml -> xml.startsWith("<scene ");
        ProjectsZip.load(to, base.toFile(), new ByteArrayInputStream(out.toByteArray()), validator);
        assert Files.readAllBytes(to.toPath().resolve(a))[0] == 42;
        assert java.util.Arrays.equals(scene, Files.readAllBytes(to.toPath().resolve(b)));
        assert to.list().length == 2;
        for (String bad : new String[]{"../evil.xml", UUID.randomUUID()+".xml"}) {
            out.reset();
            try (ZipOutputStream zip = new ZipOutputStream(out)) {
                zip.putNextEntry(new ZipEntry(UUID.randomUUID()+".xml"));
                zip.write(scene);
                zip.putNextEntry(new ZipEntry(bad));
                zip.write("<broken/>".getBytes("UTF-8"));
            }
            try {
                ProjectsZip.load(to, base.toFile(), new ByteArrayInputStream(out.toByteArray()), validator);
                throw new AssertionError("Accepted invalid archive");
            } catch (IOException expected) {
                assert to.list().length == 2 && base.toFile().list().length == 2;
            }
        }
        System.out.println("PASS backup, import, duplicate protection and invalid archive cleanup");
    }
}
