package com.fiskmods.bookapi;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Client-only bridge so {@link HeroBookItem} never loads {@link BookScreen} on a dedicated server.
 */
@OnlyIn(Dist.CLIENT)
public final class BookClientHelper {
    private BookClientHelper() {}

    public static void openBook(String bookId, ItemStack stack) {
        Book book = BookRegistry.getBook(bookId);
        if (book == null && !BookRegistry.getAllBooks().isEmpty()) {
            book = BookRegistry.getAllBooks().iterator().next();
        }
        if (book != null) {
            int startPage = HeroBookItem.getBookmarkPage(stack);
            Minecraft.getInstance().setScreen(new BookScreen(book, stack, startPage));
        }
    }
}
