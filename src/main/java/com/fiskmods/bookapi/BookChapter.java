package com.fiskmods.bookapi;

import java.util.List;

/**
 * A chapter inside a Book (loaded from a chapter JSON file).
 */
public record BookChapter(
        String id,
        String name,
        String assetPath,
        List<BookPage> pages
) {
    public BookChapter {
        id = id == null ? "" : id;
        name = name == null ? "" : name;
        assetPath = assetPath == null ? "" : assetPath;
        pages = pages == null ? List.of() : List.copyOf(pages);
    }
}
