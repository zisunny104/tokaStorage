package dev.toka.storage;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.nio.file.*;
import static org.junit.Assert.*;

public class SqliteDriverTest {
    @Rule public TemporaryFolder folder=new TemporaryFolder();
    @Test public void oneJarIsReusedAndRepaired()throws Exception {
        Path dir=folder.getRoot().toPath();byte[] content={1,2,3,4};
        Path first=SqliteDriver.sharedJar(dir,content);
        assertEquals(first,SqliteDriver.sharedJar(dir,content));
        try(var files=Files.list(dir)){assertEquals(1,files.count());}
        Files.write(first,new byte[]{9});
        Path repaired=SqliteDriver.sharedJar(dir,content);
        assertEquals(first,repaired);
        assertArrayEquals(content,Files.readAllBytes(repaired));
        assertNotEquals(first,SqliteDriver.sharedJar(dir,new byte[]{5}));
    }
}
