package util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MachinePictureTest {
    @Test
    void theTypeDecidesThenTheName() {
        assertEquals("compressor", MachinePicture.illustration("Air compressor", "Line 4"));
        assertEquals("forklift", MachinePicture.illustration("Forklift", "Printer shop forklift"));
        assertEquals("printer", MachinePicture.illustration(null, "Office printer"));
        assertEquals("machine", MachinePicture.illustration(null, "X-200"));
        assertEquals("machine", MachinePicture.illustration(null, null));
    }

    @Test
    void everyIllustrationExists() {
        for (String type : new String[] {"Air compressor", "Belt conveyor", "Air conditioning unit", "Generator",
                "Forklift", "Printer", "Unknown"}) {
            Path file = Path.of("src/main/webapp/assets/img/machines", MachinePicture.illustration(type, null) + ".jpg");
            assertTrue(Files.exists(file), file.toString());
        }
    }
}
