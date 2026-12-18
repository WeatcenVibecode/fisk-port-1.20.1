package com.fiskmods.bookapi;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interactive multi-page 2-spread GUI reader screen for BookAPI books.
 */
@OnlyIn(Dist.CLIENT)
public class BookScreen extends Screen {
    private static final int BOOK_WIDTH = 304;
    private static final int BOOK_HEIGHT = 196;
    private static final int PAGE_WIDTH = 130;
    private static final Pattern LINK_PATTERN = Pattern.compile("<link=([^>]+)>(.*?)</link>");
    private static final Pattern KEY_PATTERN = Pattern.compile("<key\\.([a-zA-Z0-9_]+)>");

    private final Book book;
    private final Book.ResolvedBook resolved;
    private final ItemStack sourceStack;
    private final List<ClickableLink> clickableLinks = new ArrayList<>();

    private int spreadStartPage; // Always even (0, 2, 4...)
    private Button prevButton;
    private Button nextButton;
    private Button tocButton;
    private Button bookmarkButton;

    public BookScreen(Book book, ItemStack sourceStack, int initialPage) {
        super(Component.translatable(book.getTitleKey()));
        this.book = book;
        this.resolved = book.resolve();
        this.sourceStack = sourceStack;
        int clamped = Math.max(0, Math.min(initialPage, Math.max(0, resolved.pages().size() - 1)));
        this.spreadStartPage = (clamped / 2) * 2;
    }

    @Override
    protected void init() {
        int left = (this.width - BOOK_WIDTH) / 2;
        int top = (this.height - BOOK_HEIGHT) / 2;

        prevButton = addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> turnPage(-2))
                .bounds(left + 12, top + BOOK_HEIGHT + 4, 54, 18).build());
        tocButton = addRenderableWidget(Button.builder(Component.literal("TOC"), b -> jumpToPage(0))
                .bounds(left + 72, top + BOOK_HEIGHT + 4, 44, 18).build());
        bookmarkButton = addRenderableWidget(Button.builder(Component.literal("Bookmark"), b -> toggleBookmark())
                .bounds(left + 122, top + BOOK_HEIGHT + 4, 68, 18).build());
        nextButton = addRenderableWidget(Button.builder(Component.literal("Next >"), b -> turnPage(2))
                .bounds(left + BOOK_WIDTH - 66, top + BOOK_HEIGHT + 4, 54, 18).build());

        updateButtonStates();
    }

    private void turnPage(int delta) {
        int maxStart = Math.max(0, ((resolved.pages().size() - 1) / 2) * 2);
        spreadStartPage = Math.max(0, Math.min(maxStart, spreadStartPage + delta));
        updateButtonStates();
    }

    private void jumpToPage(int pageIndex) {
        if (pageIndex < 0 || pageIndex >= resolved.pages().size()) return;
        spreadStartPage = (pageIndex / 2) * 2;
        updateButtonStates();
    }

    private void toggleBookmark() {
        HeroBookItem.setBookmarkPage(sourceStack, spreadStartPage);
    }

    private void updateButtonStates() {
        if (prevButton != null) {
            prevButton.active = spreadStartPage > 0;
        }
        if (nextButton != null) {
            nextButton.active = spreadStartPage + 2 < resolved.pages().size();
        }
        if (tocButton != null) {
            tocButton.active = spreadStartPage != 0;
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(guiGraphics);
        clickableLinks.clear();

        int left = (this.width - BOOK_WIDTH) / 2;
        int top = (this.height - BOOK_HEIGHT) / 2;

        // Leather cover + warm parchment 2-page spread
        boolean isJournal = "cactus_journal".equals(book.getId());
        int coverColor = isJournal ? 0xFF3E5F34 : 0xFF4A2E1B;
        int paperColor = isJournal ? 0xFFF5EBD0 : 0xFFF7F2E4;
        int spineColor = 0xFFCEBEA0;

        guiGraphics.fill(left - 4, top - 4, left + BOOK_WIDTH + 4, top + BOOK_HEIGHT + 4, coverColor);
        guiGraphics.fill(left, top, left + BOOK_WIDTH, top + BOOK_HEIGHT, paperColor);
        guiGraphics.fill(left + BOOK_WIDTH / 2 - 2, top, left + BOOK_WIDTH / 2 + 2, top + BOOK_HEIGHT, spineColor);

        // Render left and right pages
        renderSinglePage(guiGraphics, spreadStartPage, left + 12, top + 12, mouseX, mouseY);
        renderSinglePage(guiGraphics, spreadStartPage + 1, left + BOOK_WIDTH / 2 + 10, top + 12, mouseX, mouseY);

        // Bookmark ribbon indicator if bookmarked on current spread
        int bookmark = HeroBookItem.getBookmarkPage(sourceStack);
        if (bookmark == spreadStartPage || bookmark == spreadStartPage + 1) {
            guiGraphics.fill(left + BOOK_WIDTH - 18, top - 4, left + BOOK_WIDTH - 10, top + 16, 0xFFD43838);
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private void renderSinglePage(GuiGraphics guiGraphics, int pageIdx, int x, int y, int mouseX, int mouseY) {
        if (pageIdx < 0 || pageIdx >= resolved.pages().size()) {
            return;
        }
        Book.ResolvedPage page = resolved.pages().get(pageIdx);
        int curY = y;

        // Header
        if (page.header() != null && !page.header().isBlank()) {
            String headerText = translateIfKey(page.header());
            List<FormattedCharSequence> lines = font.split(Component.literal(headerText).withStyle(s -> s.withBold(true)), PAGE_WIDTH);
            for (FormattedCharSequence line : lines) {
                guiGraphics.drawString(font, line, x, curY, 0x3B2313, false);
                curY += 10;
            }
            guiGraphics.fill(x, curY, x + PAGE_WIDTH, curY + 1, 0xFFB8A88A);
            curY += 5;
        }

        // Dynamic links (TOC / chapter summary)
        for (Book.PageLink link : page.links()) {
            if (curY > y + BOOK_HEIGHT - 36) break;
            String label = "• " + translateIfKey(link.label());
            String num = String.valueOf(link.pageIndex() + 1);
            boolean hovered = mouseX >= x && mouseX <= x + PAGE_WIDTH && mouseY >= curY && mouseY <= curY + 10;
            int color = hovered ? 0xFF1A4FD6 : 0xFF2B3D70;
            guiGraphics.drawString(font, font.plainSubstrByWidth(label, PAGE_WIDTH - 20), x, curY, color, false);
            guiGraphics.drawString(font, num, x + PAGE_WIDTH - font.width(num), curY, 0xFF6B5B45, false);
            clickableLinks.add(new ClickableLink(x, curY, PAGE_WIDTH, 10, link.pageIndex()));
            curY += 11;
        }

        // Body text with inline <link=...> extraction
        if (!page.text().isBlank()) {
            List<InlineLink> inlineLinks = new ArrayList<>();
            String formatted = sanitizeAndExtractLinks(page.text(), inlineLinks);
            List<FormattedCharSequence> wrapped = font.split(Component.literal(formatted), PAGE_WIDTH);
            for (FormattedCharSequence line : wrapped) {
                if (curY > y + BOOK_HEIGHT - 34) break;
                guiGraphics.drawString(font, line, x, curY, 0x2B2118, false);
                curY += 10;
            }
            if (!inlineLinks.isEmpty()) {
                curY += 4;
                for (InlineLink il : inlineLinks) {
                    if (curY > y + BOOK_HEIGHT - 24) break;
                    int target = resolved.findPageById(il.targetId);
                    if (target >= 0) {
                        boolean hovered = mouseX >= x && mouseX <= x + PAGE_WIDTH && mouseY >= curY && mouseY <= curY + 10;
                        guiGraphics.drawString(font, "-> " + il.label, x, curY, hovered ? 0xFF1A4FD6 : 0xFF2B4B9B, false);
                        clickableLinks.add(new ClickableLink(x, curY, PAGE_WIDTH, 10, target));
                        curY += 10;
                    }
                }
            }
        }

        // Extras (items, recipes, images)
        for (BookExtra extra : page.extras()) {
            renderExtra(guiGraphics, extra, x, Math.min(curY + 4, y + BOOK_HEIGHT - 54));
        }

        // Page number footer
        String footer = String.valueOf(pageIdx + 1);
        guiGraphics.drawString(font, footer, x + (PAGE_WIDTH - font.width(footer)) / 2, y + BOOK_HEIGHT - 24, 0x7A6A53, false);
    }

    private void renderExtra(GuiGraphics guiGraphics, BookExtra extra, int x, int y) {
        if ("item".equalsIgnoreCase(extra.type()) || "recipe".equalsIgnoreCase(extra.type())) {
            Item item = resolveItem(extra.value());
            ItemStack stack = new ItemStack(item);
            int drawX = "right".equalsIgnoreCase(extra.align()) ? x + PAGE_WIDTH - 22 : x + (PAGE_WIDTH - 16) / 2;
            guiGraphics.fill(drawX - 2, y - 2, drawX + 18, y + 18, 0x40000000);
            guiGraphics.renderItem(stack, drawX, y);
        } else if ("image".equalsIgnoreCase(extra.type())) {
            guiGraphics.fill(x + 8, y, x + PAGE_WIDTH - 8, y + 26, 0x30503A20);
            guiGraphics.drawCenteredString(font, "Fisk's Superheroes", x + PAGE_WIDTH / 2, y + 9, 0xFFE5B84B);
        }
    }

    private static Item resolveItem(@Nullable String id) {
        if (id == null || id.isBlank()) return Items.BOOK;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl != null && ForgeRegistries.ITEMS.containsKey(rl)) {
            Item found = ForgeRegistries.ITEMS.getValue(rl);
            if (found != null && found != Items.AIR) {
                return found;
            }
        }
        return Items.BOOK;
    }

    private static String translateIfKey(String value) {
        return I18n.exists(value) ? I18n.get(value) : value;
    }

    private static String sanitizeAndExtractLinks(String raw, List<InlineLink> outLinks) {
        String text = raw.replace('\uFFFD', '\'');
        Matcher linkMatcher = LINK_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (linkMatcher.find()) {
            String target = linkMatcher.group(1);
            String label = linkMatcher.group(2);
            outLinks.add(new InlineLink(target, label));
            linkMatcher.appendReplacement(sb, Matcher.quoteReplacement("[" + label + "]"));
        }
        linkMatcher.appendTail(sb);

        Matcher keyMatcher = KEY_PATTERN.matcher(sb.toString());
        StringBuilder keySb = new StringBuilder();
        while (keyMatcher.find()) {
            keyMatcher.appendReplacement(keySb, Matcher.quoteReplacement("[" + keyMatcher.group(1) + "]"));
        }
        keyMatcher.appendTail(keySb);

        // Strip legacy & formatting prefixes cleanly
        return keySb.toString().replaceAll("&[0-9a-fk-or]", "");
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (ClickableLink link : clickableLinks) {
                if (mouseX >= link.x && mouseX <= link.x + link.w && mouseY >= link.y && mouseY <= link.y + link.h) {
                    jumpToPage(link.targetPage);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 263) { // Left arrow
            turnPage(-2);
            return true;
        }
        if (keyCode == 262) { // Right arrow
            turnPage(2);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record InlineLink(String targetId, String label) {}

    private record ClickableLink(int x, int y, int w, int h, int targetPage) {}
}
