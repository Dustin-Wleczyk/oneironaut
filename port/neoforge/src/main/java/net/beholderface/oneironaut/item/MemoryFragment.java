package net.beholderface.oneironaut.item;

import at.petrak.hexcasting.common.lib.HexSounds;
import net.beholderface.oneironaut.Oneironaut;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public final class MemoryFragment extends Item {
    private static final String GRANT = "grant";
    private static final Identifier ROOT = lore("root");
    private static final List<Identifier> ARTICLES = List.of(
        lore("treatise1"), lore("treatise2"), lore("treatise3"), lore("treatise4"),
        lore("science1"), lore("science2"), lore("science3")
    );

    public MemoryFragment(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer reader) {
            var advancements = reader.level().getServer().getAdvancements();
            var progress = reader.getAdvancements();
            var root = advancements.get(ROOT);
            if (root == null) {
                return InteractionResult.FAIL;
            }
            var unread = new ArrayList<AdvancementHolder>();
            for (var articleId : ARTICLES) {
                var article = advancements.get(articleId);
                if (article == null) {
                    return InteractionResult.FAIL;
                }
                if (!progress.getOrStartProgress(article).isDone()) {
                    unread.add(article);
                }
            }
            progress.award(root, GRANT);
            if (unread.isEmpty()) {
                reader.sendOverlayMessage(Component.translatable("item.oneironaut.memory_fragment.all"));
                reader.giveExperiencePoints(20);
            } else {
                progress.award(unread.get(reader.getRandom().nextInt(unread.size())), GRANT);
            }
            var stack = player.getItemInHand(hand);
            level.playSound(null, player.blockPosition(), HexSounds.READ_LORE_FRAGMENT.value(),
                SoundSource.PLAYERS, 1f, 1f);
            CriteriaTriggers.CONSUME_ITEM.trigger(reader, stack);
            reader.awardStat(Stats.ITEM_USED.get(this));
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    private static Identifier lore(String name) {
        return Identifier.fromNamespaceAndPath(Oneironaut.MOD_ID, "lore/" + name);
    }
}
