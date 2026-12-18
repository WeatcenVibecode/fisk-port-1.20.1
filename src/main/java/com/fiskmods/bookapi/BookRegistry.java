package com.fiskmods.bookapi;

import com.fiskmods.heroes.FiskHeroesMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry that loads all 15 built-in book & chapter JSONs via {@code books_index.json}.
 */
public final class BookRegistry {
    private static final String INDEX_PATH = "assets/fiskheroes/data/books_index.json";
    private static final String BOOKS_PREFIX = "assets/fiskheroes/books/en_US/";

    private static volatile Map<String, Book> BOOKS = Collections.emptyMap();
    private static volatile Map<String, BookChapter> CHAPTERS = Collections.emptyMap();
    private static volatile List<String> LOADED_FILES = Collections.emptyList();

    public record LoadReport(int books, int chapters, int totalFiles, List<String> errors) {
        public boolean hasErrors() {
            return !errors.isEmpty();
        }
    }

    private BookRegistry() {}

    public static synchronized LoadReport loadFromClasspath() {
        List<String> errors = new ArrayList<>();
        Map<String, Book> loadedBooks = new LinkedHashMap<>();
        Map<String, BookChapter> loadedChapters = new LinkedHashMap<>();
        List<String> loadedFiles = new ArrayList<>();

        try {
            String indexJson = readClasspathResource(INDEX_PATH);
            if (indexJson == null) {
                errors.add("Missing classpath resource: " + INDEX_PATH);
                return finalizeLoad(loadedBooks, loadedChapters, loadedFiles, errors);
            }
            JsonObject index = JsonParser.parseString(indexJson).getAsJsonObject();

            // 1. Parse all chapter files listed in index
            JsonArray chapterArr = index.getAsJsonArray("chapters");
            if (chapterArr != null) {
                for (JsonElement el : chapterArr) {
                    String path = el.getAsString();
                    try {
                        String content = readClasspathResource(path);
                        if (content == null) {
                            errors.add("Missing chapter file: " + path);
                            continue;
                        }
                        String relId = path.startsWith(BOOKS_PREFIX)
                                ? path.substring(BOOKS_PREFIX.length())
                                : path;
                        BookChapter chapter = BookParser.parseChapter(relId, path, content);
                        loadedChapters.put(relId, chapter);
                        loadedFiles.add(path);
                    } catch (Exception e) {
                        errors.add("Chapter parse error (" + path + "): " + e.getMessage());
                    }
                }
            }

            // 2. Parse all root books listed in index
            JsonArray rootArr = index.getAsJsonArray("rootBooks");
            if (rootArr != null) {
                for (JsonElement el : rootArr) {
                    String path = el.getAsString();
                    try {
                        String content = readClasspathResource(path);
                        if (content == null) {
                            errors.add("Missing root book file: " + path);
                            continue;
                        }
                        BookParser.RootBookData root = BookParser.parseRootBook(content);
                        String fileName = path.substring(path.lastIndexOf('/') + 1);
                        String bookId = fileName.endsWith(".json")
                                ? fileName.substring(0, fileName.length() - 5)
                                : fileName;

                        List<BookChapter> bookChapters = new ArrayList<>();
                        for (String chapPath : root.chapterPaths()) {
                            BookChapter chapter = loadedChapters.get(chapPath);
                            if (chapter != null) {
                                bookChapters.add(chapter);
                            } else {
                                errors.add("Missing referenced chapter '" + chapPath + "' in book " + bookId);
                            }
                        }

                        String titleKey = "metahuman_log".equals(bookId)
                                ? "item.metahuman_log.name"
                                : "item." + bookId + ".name";

                        Book book = new Book(bookId, titleKey, path, root.background(),
                                root.introPages(), root.chapterPaths(), bookChapters);
                        loadedBooks.put(bookId, book);
                        loadedFiles.add(path);
                    } catch (Exception e) {
                        errors.add("Book parse error (" + path + "): " + e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            errors.add("Failed reading books_index.json: " + e.getMessage());
        }

        return finalizeLoad(loadedBooks, loadedChapters, loadedFiles, errors);
    }

    private static LoadReport finalizeLoad(
            Map<String, Book> books,
            Map<String, BookChapter> chapters,
            List<String> files,
            List<String> errors
    ) {
        BOOKS = Collections.unmodifiableMap(books);
        CHAPTERS = Collections.unmodifiableMap(chapters);
        LOADED_FILES = Collections.unmodifiableList(files);
        LoadReport report = new LoadReport(books.size(), chapters.size(), files.size(), List.copyOf(errors));
        FiskHeroesMod.LOGGER.info("[BookAPI] Loaded {} root books, {} chapters ({} JSON files, {} errors)",
                report.books(), report.chapters(), report.totalFiles(), report.errors().size());
        return report;
    }

    @Nullable
    public static Book getBook(String id) {
        return id == null ? null : BOOKS.get(id);
    }

    @Nullable
    public static BookChapter getChapter(String relativeId) {
        return relativeId == null ? null : CHAPTERS.get(relativeId);
    }

    public static Collection<Book> getAllBooks() {
        return BOOKS.values();
    }

    public static Collection<BookChapter> getAllChapters() {
        return CHAPTERS.values();
    }

    public static List<String> getLoadedFiles() {
        return LOADED_FILES;
    }

    @Nullable
    private static String readClasspathResource(String path) throws IOException {
        ClassLoader cl = BookRegistry.class.getClassLoader();
        try (InputStream is = cl.getResourceAsStream(path)) {
            if (is == null) {
                return null;
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
