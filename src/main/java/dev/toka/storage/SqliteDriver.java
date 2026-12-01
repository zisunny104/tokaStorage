package dev.toka.storage;

import java.io.*;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;

/** Keeps the complete JDBC driver, including JNI classes, in one loader. */
final class SqliteDriver {
    private static final Driver DRIVER = load();
    private static Driver load() {
        try {
            var resource = SqliteDriver.class.getResource("/META-INF/toka/sqlite-jdbc.jar");
            if (resource == null) {
                return (Driver) Class.forName("org.sqlite.JDBC", true,
                    SqliteDriver.class.getClassLoader()).getDeclaredConstructor().newInstance();
            }
            Path jar;
            try (InputStream input = resource.openStream()) {
                jar = sharedJar(Path.of(System.getProperty("java.io.tmpdir")), input.readAllBytes());
            }
            // Platform parent exposes java.sql but cannot see core/plugin SQLite classes.
            var loader = new URLClassLoader(new java.net.URL[]{jar.toUri().toURL()},
                ClassLoader.getPlatformClassLoader());
            return (Driver) Class.forName("org.sqlite.JDBC", true, loader)
                .getDeclaredConstructor().newInstance();
        } catch (Exception error) {
            throw new ExceptionInInitializerError(error);
        }
    }
    /**
     * One jar per driver content, shared by every plugin and every start. Falls back to a private temporary jar when the
     * shared name cannot be trusted or replaced.
     */
    static Path sharedJar(Path directory, byte[] content) throws Exception {
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content), 0, 16);
        Path shared = directory.resolve("toka-sqlite-" + hash + ".jar");
        Path own = Files.createTempFile(directory, "toka-sqlite-", ".tmp");
        if (Files.isRegularFile(shared, LinkOption.NOFOLLOW_LINKS)
                && Files.getOwner(shared, LinkOption.NOFOLLOW_LINKS).equals(Files.getOwner(own))
                && Arrays.equals(Files.readAllBytes(shared), content)) {
            Files.delete(own);
            return shared;
        }
        Files.write(own, content);
        try {
            Files.move(own, shared, StandardCopyOption.ATOMIC_MOVE);
            return shared;
        } catch (IOException blocked) {
            own.toFile().deleteOnExit();
            return own;
        }
    }
    static Connection connect(Path path) throws SQLException {
        return DRIVER.connect("jdbc:sqlite:" + path, new Properties());
    }
}
