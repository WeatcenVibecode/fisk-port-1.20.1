package com.fiskmods.bookapi;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parsed comic/guide book definition with intro pages, chapters, and dynamic page resolution.
 */
public final class Book {
    private final String id;
    private final String titleKey;
    private final String assetPath;
    @Nullable
    private final ResourceLocation background;
    private final List<BookPage> introPages;
    private final List<String> chapterPaths;
    private final List<BookChapter> chapters;

    public Book(
            String id,
            String titleKey,
            String assetPath,
            @Nullable ResourceLocation background,
            List<BookPage> introPages,
            List<String> chapterPaths,
            List<BookChapter> chapters
    ) {
        this.id = id;
        this.titleKey = titleKey;
        this.assetPath = assetPath;
        this.background = background;
        this.introPages = List.copyOf(introPages);
        this.chapterPaths = List.copyOf(chapterPaths);
        this.chapters = List.copyOf(chapters);
    }

    public String getId() {
        return id;
    }

    public String getTitleKey() {
        return titleKey;
    }

    public String getAssetPath() {
        return assetPath;
    }

    @Nullable
    public ResourceLocation getBackground() {
        return background;
    }

    public List<BookPage> getIntroPages() {
        return introPages;
    }

    public List<String> getChapterPaths() {
        return chapterPaths;
    }

    public List<BookChapter> getChapters() {
        return chapters;
    }

    /**
     * Resolves all intro + chapter pages into a flat, navigable list, expanding generated pages
     * such as {@code toc}, {@code generated/summary}, {@code generated/registry_characters_all},
     * and {@code generated/registry_powers_all}.
     */
    public ResolvedBook resolve() {
        List<ResolvedPage> resolved = new ArrayList<>();
        Map<String, Integer> idIndex = new LinkedHashMap<>();
        Map<String, Integer> chapterStartPages = new LinkedHashMap<>();

        // Reserve intro pages first, patching TOC once chapter page numbers are known
        int introCount = introPages.size();
        for (int i = 0; i < introCount; i++) {
            BookPage raw = introPages.get(i);
            if (raw.id() != null && !raw.id().isBlank()) {
                idIndex.putIfAbsent(raw.id(), i);
            }
            resolved.add(new ResolvedPage(i, "Intro", raw.id(), raw.header(), raw.text(), raw.extras(), List.of()));
        }

        for (BookChapter chapter : chapters) {
            int chapterStart = resolved.size();
            chapterStartPages.put(chapter.name(), chapterStart);

            List<BookPage> chapterPages = chapter.pages();
            for (BookPage raw : chapterPages) {
                if ("generated/summary".equals(raw.id())) {
                    List<PageLink> summaryLinks = new ArrayList<>();
                    int previewPage = resolved.size() + 1;
                    for (BookPage target : chapterPages) {
                        if ("generated/summary".equals(target.id())) continue;
                        if (target.header() != null && !target.header().isBlank()) {
                            String targetId = target.id() != null ? target.id() : ("page:" + previewPage);
                            summaryLinks.add(new PageLink(target.header(), targetId, previewPage));
                        }
                        previewPage++;
                    }
                    int idx = resolved.size();
                    resolved.add(new ResolvedPage(idx, chapter.name(), raw.id(), chapter.name(),
                            raw.text(), raw.extras(), summaryLinks));
                } else if ("generated/registry_characters_all".equals(raw.id())) {
                    List<Hero> heroes = new ArrayList<>(HeroRegistry.getAll());
                    if (heroes.isEmpty()) {
                        int idx = resolved.size();
                        resolved.add(new ResolvedPage(idx, chapter.name(), raw.id(), chapter.name(),
                                "No registered heroes loaded.", raw.extras(), List.of()));
                    } else {
                        int perPage = 8;
                        for (int start = 0; start < heroes.size(); start += perPage) {
                            int end = Math.min(heroes.size(), start + perPage);
                            StringBuilder sb = new StringBuilder();
                            for (int h = start; h < end; h++) {
                                Hero hero = heroes.get(h);
                                sb.append("• ").append(hero.getId().getPath())
                                        .append(" (Tier ").append(hero.getTier()).append(")\n");
                            }
                            int idx = resolved.size();
                            String pageId = start == 0 ? raw.id() : (raw.id() + "#" + (start / perPage));
                            idIndex.putIfAbsent(pageId, idx);
                            resolved.add(new ResolvedPage(idx, chapter.name(), pageId,
                                    chapter.name() + " (" + (start + 1) + "-" + end + ")",
                                    sb.toString().trim(), List.of(), List.of()));
                        }
                    }
                } else if ("generated/registry_powers_all".equals(raw.id())) {
                    List<Power> powers = new ArrayList<>(PowerRegistry.getAll());
                    if (powers.isEmpty()) {
                        int idx = resolved.size();
                        resolved.add(new ResolvedPage(idx, chapter.name(), raw.id(), chapter.name(),
                                "No registered powers loaded.", raw.extras(), List.of()));
                    } else {
                        int perPage = 10;
                        for (int start = 0; start < powers.size(); start += perPage) {
                            int end = Math.min(powers.size(), start + perPage);
                            StringBuilder sb = new StringBuilder();
                            for (int p = start; p < end; p++) {
                                Power power = powers.get(p);
                                sb.append("• ").append(power.getId().getPath()).append('\n');
                            }
                            int idx = resolved.size();
                            String pageId = start == 0 ? raw.id() : (raw.id() + "#" + (start / perPage));
                            idIndex.putIfAbsent(pageId, idx);
                            resolved.add(new ResolvedPage(idx, chapter.name(), pageId,
                                    chapter.name() + " (" + (start + 1) + "-" + end + ")",
                                    sb.toString().trim(), List.of(), List.of()));
                        }
                    }
                } else if (raw.id() != null && raw.id().startsWith("generated/itemlist")) {
                    int idx = resolved.size();
                    idIndex.putIfAbsent(raw.id(), idx);
                    resolved.add(new ResolvedPage(idx, chapter.name(), raw.id(), chapter.name(),
                            "Registered FiskHeroes & Side-Module Equipment", raw.extras(), List.of()));
                } else {
                    int idx = resolved.size();
                    if (raw.id() != null && !raw.id().isBlank()) {
                        idIndex.putIfAbsent(raw.id(), idx);
                    }
                    resolved.add(new ResolvedPage(idx, chapter.name(), raw.id(), raw.header(),
                            raw.text(), raw.extras(), List.of()));
                }
            }
        }

        // Now populate TOC pages with real chapter links
        List<PageLink> tocLinks = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : chapterStartPages.entrySet()) {
            tocLinks.add(new PageLink(entry.getKey(), "chapter:" + entry.getKey(), entry.getValue()));
        }
        for (int i = 0; i < introCount; i++) {
            ResolvedPage p = resolved.get(i);
            if ("toc".equals(p.id())) {
                String header = (p.header() != null && !p.header().isBlank()) ? p.header() : "Table of Contents";
                resolved.set(i, new ResolvedPage(p.pageNumber(), p.chapterName(), p.id(), header,
                        p.text(), p.extras(), tocLinks));
            }
        }

        return new ResolvedBook(this, Collections.unmodifiableList(resolved), Collections.unmodifiableMap(idIndex));
    }

    public record PageLink(String label, String targetId, int pageIndex) {}

    public record ResolvedPage(
            int pageNumber,
            String chapterName,
            @Nullable String id,
            @Nullable String header,
            String text,
            List<BookExtra> extras,
            List<PageLink> links
    ) {}

    public record ResolvedBook(
            Book source,
            List<ResolvedPage> pages,
            Map<String, Integer> idToPage
    ) {
        public int findPageById(@Nullable String targetId) {
            if (targetId == null) return -1;
            Integer idx = idToPage.get(targetId);
            return idx != null ? idx : -1;
        }
    }
}
