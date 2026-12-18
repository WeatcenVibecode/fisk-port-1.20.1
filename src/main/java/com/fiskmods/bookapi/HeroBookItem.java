package com.fiskmods.bookapi;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Comic / Guide Book item that opens {@link BookScreen} on the client.
 */
public class HeroBookItem extends Item {
    public static final String TAG_BOOK_ID = "BookId";
    public static final String TAG_BOOKMARK = "BookmarkPage";

    private final String defaultBookId;

    public HeroBookItem(String defaultBookId, Properties properties) {
        super(properties);
        this.defaultBookId = defaultBookId;
    }

    public String getBookId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_BOOK_ID)) {
            String id = tag.getString(TAG_BOOK_ID);
            if (!id.isBlank()) {
                return id;
            }
        }
        return defaultBookId;
    }

    public static int getBookmarkPage(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_BOOKMARK) ? Math.max(0, tag.getInt(TAG_BOOKMARK)) : 0;
    }

    public static void setBookmarkPage(ItemStack stack, int page) {
        stack.getOrCreateTag().putInt(TAG_BOOKMARK, Math.max(0, page));
    }

    public static ItemStack createForBook(Item item, String bookId) {
        ItemStack stack = new ItemStack(item);
        stack.getOrCreateTag().putString(TAG_BOOK_ID, bookId);
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (BookRegistry.getAllBooks().isEmpty()) {
            BookRegistry.loadFromClasspath();
        }
        String bookId = getBookId(stack);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BookClientHelper.openBook(bookId, stack));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (BookRegistry.getAllBooks().isEmpty()) {
            BookRegistry.loadFromClasspath();
        }
        String bookId = getBookId(stack);
        Book book = BookRegistry.getBook(bookId);
        if (book != null) {
            tooltip.add(Component.translatable(book.getTitleKey()));
            tooltip.add(Component.literal("Chapters: " + book.getChapters().size())
                    .withStyle(style -> style.withColor(0xAAAAAA)));
            int bookmark = getBookmarkPage(stack);
            if (bookmark > 0) {
                tooltip.add(Component.translatable("gui.metahuman_log.bookmark.page", bookmark + 1)
                        .withStyle(style -> style.withColor(0xFFD700)));
            }
        } else {
            tooltip.add(Component.translatable("item.debug_book.invalid"));
        }
    }
}
