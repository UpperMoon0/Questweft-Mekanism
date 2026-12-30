package dev.nstut.questweft.mekanism;

import org.junit.Test;
import static org.junit.Assert.*;
import dev.nstut.questweft.mekanism.launch.RecipeTransformer;

public class DeliveryWindowTest {
    @Test public void countsCompletedTicksAndDropsFutureAfterRollback() {
        DeliveryWindow window = new DeliveryWindow();
        window.add(1, 2);
        window.add(1, 3);
        assertEquals(0, window.read(1));
        assertEquals(5, window.read(2));
        assertEquals(5, window.read(21));
        window.add(22, 4);
        assertEquals(0, window.read(22));
        assertEquals(4, window.read(23));
        assertEquals(0, window.read(10));
        assertEquals(0, window.read(23));
    }

    @Test public void instrumentsPinnedTransporterOnce() throws Exception {
        RecipeTransformer transformer = new RecipeTransformer();
        String name = "mekanism.common.transmitters.TransporterImpl";
        try (java.io.InputStream stream = getClass().getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            byte[] bytes = com.google.common.io.ByteStreams.toByteArray(stream);
            byte[] transformed = transformer.transform(name, name, bytes);
            assertNotSame(bytes, transformed);
            assertSame(transformed, transformer.transform(name, name, transformed));
        }
    }
}
