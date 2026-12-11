package io.smallrye.common.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;

public class JarFileResourceLoaderTests {

    public static final String FILE_TXT = "This is a plain text file\nIf you can read this, it's working!\n";

    @Test
    public void testOpenJar() throws IOException {
        try (JarFileResourceLoader rl = makeJar(
                // keep these two first
                dir("META-INF"),
                deflate("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\n"),
                // test entries
                dir("dir1"),
                store("dir1/file-stored.txt", FILE_TXT),
                deflate("dir1/file-deflated.txt", FILE_TXT),
                // hidden directory
                store("dir2/hidden-file.txt", FILE_TXT),
                dir("dir2/dir3"),
                dir("dir2/dir3/dir4"),
                store("dir2/dir3/blah.txt", FILE_TXT),
                // keep this as last entry
                dir("end"))) {
            assertNull(rl.findResource("missing"));
            Resource dir1_file_stored_txt = rl.findResource("dir1/file-stored.txt");
            assertNotNull(dir1_file_stored_txt);
            assertEquals("jar:memory:test.jar!/dir1/file-stored.txt", dir1_file_stored_txt.url().toString());
            assertEquals(FILE_TXT, dir1_file_stored_txt.asString(StandardCharsets.UTF_8));
            Resource dir1_file_deflated_txt = rl.findResource("dir1/file-deflated.txt");
            assertNotNull(dir1_file_deflated_txt);
            assertEquals(FILE_TXT, dir1_file_deflated_txt.asString(StandardCharsets.UTF_8));
            Resource dir1 = rl.findResource("dir1");
            assertNotNull(dir1);
            assertEquals(0, dir1.size());
            assertEquals("jar:memory:test.jar!/dir1", dir1.url().toString());
            try (DirectoryStream<Resource> ds = dir1.openDirectoryStream()) {
                Set<String> names = new HashSet<>(Set.of(
                        "dir1/file-deflated.txt",
                        "dir1/file-stored.txt"));
                Iterator<Resource> iterator = ds.iterator();
                assertTrue(iterator.hasNext());
                assertTrue(names.remove(iterator.next().pathName()));
                assertTrue(iterator.hasNext());
                assertTrue(names.remove(iterator.next().pathName()));
                assertFalse(iterator.hasNext());
                assertTrue(names.isEmpty());
            }
            Resource dir2_hidden_file_txt = rl.findResource("dir2/hidden-file.txt");
            assertNotNull(dir2_hidden_file_txt);
            assertEquals(FILE_TXT, dir2_hidden_file_txt.asString(StandardCharsets.UTF_8));
            Resource dir2 = rl.findResource("dir2");
            assertNotNull(dir2);
            assertEquals(0, dir2.size());
            assertEquals("jar:memory:test.jar!/dir2", dir2.url().toString());
            try (DirectoryStream<Resource> ds = dir2.openDirectoryStream()) {
                Set<String> names = new HashSet<>(Set.of(
                        "dir2/hidden-file.txt",
                        "dir2/dir3"));
                for (final Resource rsrc : ds) {
                    assertTrue(names.remove(rsrc.pathName()));
                    if (rsrc.pathName().equals("dir2/dir3")) {
                        try (DirectoryStream<Resource> ds3 = rsrc.openDirectoryStream()) {
                            Set<String> names3 = new HashSet<>(Set.of(
                                    "dir2/dir3/dir4",
                                    "dir2/dir3/blah.txt"));
                            Iterator<Resource> iter3 = ds3.iterator();
                            assertTrue(iter3.hasNext());
                            assertTrue(names3.remove(iter3.next().pathName()));
                            assertTrue(iter3.hasNext());
                            assertTrue(names3.remove(iter3.next().pathName()));
                            assertFalse(iter3.hasNext());
                            assertTrue(names3.isEmpty());
                        }
                    }
                }
                assertTrue(names.isEmpty());
            }
            Resource rootDir = rl.findResource("/");
            assertNotNull(rootDir);
            assertEquals(0, rootDir.size());
            assertEquals("jar:memory:test.jar!/", rootDir.url().toString());
            try (DirectoryStream<Resource> ds = rootDir.openDirectoryStream()) {
                Iterator<Resource> iterator = ds.iterator();
                assertTrue(iterator.hasNext());
                assertEquals("META-INF", iterator.next().pathName());
                assertTrue(iterator.hasNext());
                assertEquals("dir1", iterator.next().pathName());
                assertTrue(iterator.hasNext());
                assertEquals("dir2", iterator.next().pathName());
                assertTrue(iterator.hasNext());
                assertEquals("end", iterator.next().pathName());
                assertFalse(iterator.hasNext());
            }
        }
    }

    /**
     * Verify that virtual directories synthesized when listing entries without explicit directory entries
     * behave as directories across multiple nesting levels.
     *
     * @throws IOException if an I/O error occurs
     */
    @Test
    public void testVirtualDirectoriesFromFilesOnly() throws IOException {
        try (JarFileResourceLoader rl = makeJar(
                deflate("com/example/auto/Tool.class", FILE_TXT),
                store("com/example/other/Data.txt", FILE_TXT))) {
            Resource rootDir = rl.findResource("/");
            assertNotNull(rootDir);
            assertTrue(rootDir.isDirectory());

            Resource com;
            try (DirectoryStream<Resource> ds = rootDir.openDirectoryStream()) {
                Iterator<Resource> it = ds.iterator();
                assertTrue(it.hasNext());
                com = it.next();
                assertFalse(it.hasNext());
            }
            assertEquals("com", com.pathName());
            assertTrue(com.isDirectory());
            assertEquals(0, com.size());
            assertNull(com.modifiedTime());

            Resource example;
            try (DirectoryStream<Resource> ds = com.openDirectoryStream()) {
                Iterator<Resource> it = ds.iterator();
                assertTrue(it.hasNext());
                example = it.next();
                assertFalse(it.hasNext());
            }
            assertEquals("com/example", example.pathName());
            assertTrue(example.isDirectory());
            assertEquals(0, example.size());
            assertNull(example.modifiedTime());

            Set<String> subdirs = new HashSet<>(Set.of("com/example/auto", "com/example/other"));
            try (DirectoryStream<Resource> ds = example.openDirectoryStream()) {
                for (Resource subdir : ds) {
                    assertTrue(subdirs.remove(subdir.pathName()));
                    assertTrue(subdir.isDirectory());
                    assertEquals(0, subdir.size());
                    assertNull(subdir.modifiedTime());
                    try (DirectoryStream<Resource> childDs = subdir.openDirectoryStream()) {
                        Iterator<Resource> childIt = childDs.iterator();
                        assertTrue(childIt.hasNext());
                        Resource file = childIt.next();
                        assertFalse(childIt.hasNext());
                        assertFalse(file.isDirectory());
                        assertEquals(FILE_TXT, file.asString(StandardCharsets.UTF_8));
                    }
                }
            }
            assertTrue(subdirs.isEmpty());
        }
    }

    /**
     * Verify that a virtual directory whose first child is an explicit empty subdirectory entry
     * does not skip that subdirectory when opened as a directory stream.
     *
     * @throws IOException if an I/O error occurs
     */
    @Test
    public void testVirtualDirectoryWithEmptyExplicitSubdir() throws IOException {
        try (JarFileResourceLoader rl = makeJar(dir("dir2/empty"))) {
            Resource rootDir = rl.findResource("/");
            assertNotNull(rootDir);

            Resource dir2;
            try (DirectoryStream<Resource> ds = rootDir.openDirectoryStream()) {
                Iterator<Resource> it = ds.iterator();
                assertTrue(it.hasNext());
                dir2 = it.next();
                assertFalse(it.hasNext());
            }
            assertEquals("dir2", dir2.pathName());
            assertTrue(dir2.isDirectory());
            assertEquals(0, dir2.size());
            assertNull(dir2.modifiedTime());

            try (DirectoryStream<Resource> ds = dir2.openDirectoryStream()) {
                Iterator<Resource> it = ds.iterator();
                assertTrue(it.hasNext());
                Resource empty = it.next();
                assertFalse(it.hasNext());
                assertEquals("dir2/empty", empty.pathName());
                assertTrue(empty.isDirectory());
                assertEquals(0, empty.size());
                try (DirectoryStream<Resource> emptyDs = empty.openDirectoryStream()) {
                    assertFalse(emptyDs.iterator().hasNext());
                }
            }
        }
    }

    private static JarFileResourceLoader makeJar(Entry... entries) throws IOException {
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(os)) {
            for (Entry entry : entries)
                try {
                    entry.writeTo(zos);
                } catch (Throwable t) {
                    t.setStackTrace(entry.stack);
                    throw t;
                }
            zos.finish();
        }
        // create a temp file, force it to be deleted on exit
        return new JarFileResourceLoader(new MemoryResource("test.jar", os.toByteArray()));
    }

    private static Entry dir(String name) {
        return new DirEntry(name);
    }

    private static Entry deflate(String name, String content) {
        return new DeflateEntry(name, content);
    }

    private static Entry store(String name, String content) {
        return new StoredEntry(name, content);
    }

    private static abstract class Entry {
        final String name;
        final StackTraceElement[] stack = new Throwable().getStackTrace();

        private Entry(final String name) {
            this.name = name;
        }

        abstract void writeTo(ZipOutputStream os) throws IOException;
    }

    private static final class DeflateEntry extends Entry {
        private final String content;

        private DeflateEntry(final String name, final String content) {
            super(name);
            this.content = content;
        }

        void writeTo(final ZipOutputStream os) throws IOException {
            ZipEntry e = new ZipEntry(name);
            byte[] data = content.getBytes(StandardCharsets.UTF_8);
            e.setMethod(ZipEntry.DEFLATED);
            e.setSize(data.length);
            os.putNextEntry(e);
            os.write(data);
            os.closeEntry();
        }
    }

    private static final class StoredEntry extends Entry {
        private final String content;

        private StoredEntry(final String name, final String content) {
            super(name);
            this.content = content;
        }

        void writeTo(final ZipOutputStream os) throws IOException {
            ZipEntry e = new ZipEntry(name);
            byte[] data = content.getBytes(StandardCharsets.UTF_8);
            e.setMethod(ZipEntry.STORED);
            e.setSize(data.length);
            e.setCompressedSize(data.length);
            CRC32 crc32 = new CRC32();
            crc32.update(data);
            e.setCrc(crc32.getValue());
            os.putNextEntry(e);
            os.write(data);
            os.closeEntry();
        }
    }

    private static final class DirEntry extends Entry {

        private DirEntry(final String name) {
            super(name.endsWith("/") ? name : name + "/");
        }

        void writeTo(final ZipOutputStream os) throws IOException {
            ZipEntry e = new ZipEntry(name);
            e.setMethod(ZipEntry.STORED);
            e.setSize(0);
            e.setCompressedSize(0);
            e.setCrc(0);
            os.putNextEntry(e);
            os.closeEntry();
        }
    }
}
