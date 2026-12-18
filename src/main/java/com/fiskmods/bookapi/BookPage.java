package com.fiskmods.bookapi;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Single page inside a Book or BookChapter.
 */
public record BookPage(
        @Nullable String id,
        @Nullable String header,
        String text,
        List<BookExtra> extras
) {
    public BookPage {
        text = text == null ? "" : text;
        extras = extras == null ? List.of() : List.copyOf(extras);
    }

    public boolean isGenerated() {
        return id != null && (id.equals("toc") || id.startsWith("generated/"));
    }

    public boolean isTableOfContents() {
        return "toc".equals(id);
    }
}
