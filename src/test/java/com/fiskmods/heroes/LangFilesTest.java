package com.fiskmods.heroes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Guards against double-escaped unicode (e.g. {@code Se\\u00f1or}) showing up literally in the UI. */
class LangFilesTest {
    private static final String[] FILES = {"en_us.json", "en_us_side_modules.json", "en_us_entities_world.json"};

    @Test
    void noLiteralUnicodeEscapesInTranslations() throws IOException {
        for (String file : FILES) {
            try (InputStream in = LangFilesTest.class.getResourceAsStream("/assets/fiskheroes/lang/" + file)) {
                if (in == null) {
                    continue;
                }
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                assertNotNull(root);
                for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                    String v = e.getValue().getAsString();
                    assertFalse(v.matches("(?s).*\\\\u[0-9a-fA-F]{4}.*"),
                            file + ": '" + e.getKey() + "' contains a literal unicode escape: " + v);
                }
            }
        }
    }
}
