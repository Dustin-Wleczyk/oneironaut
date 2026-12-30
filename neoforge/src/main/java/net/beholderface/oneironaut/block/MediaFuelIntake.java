package net.beholderface.oneironaut.block;

import at.petrak.hexcasting.api.utils.MediaHelper;
import at.petrak.hexcasting.common.lib.HexItems;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

final class MediaFuelIntake extends SnapshotJournal<Long> implements ResourceHandler<ItemResource> {
    private final long capacity;
    private final LongSupplier balance;
    private final LongConsumer setBalance;
    private final Runnable committed;

    MediaFuelIntake(long capacity, LongSupplier balance, LongConsumer setBalance, Runnable committed) {
        this.capacity = capacity;
        this.balance = balance;
        this.setBalance = setBalance;
        this.committed = committed;
    }

    @Override public int size() { return 1; }
    @Override public ItemResource getResource(int index) { return ItemResource.EMPTY; }
    @Override public long getAmountAsLong(int index) { return 0; }
    @Override public long getCapacityAsLong(int index, ItemResource resource) {
        if (!hasRoom(index)) return 0;
        // The hopper checks the capacity of the empty virtual slot before offering an item.
        if (resource.isEmpty() || resource.toStack(1).is(HexItems.CREATIVE_UNLOCKER.get())) return 1;
        long perItem = fuelValue(resource);
        return perItem > 0 ? Math.ceilDiv(capacity - balance.getAsLong(), perItem) : 0;
    }
    @Override public boolean isValid(int index, ItemResource resource) {
        return !resource.isEmpty() && getCapacityAsLong(index, resource) > 0;
    }

    private boolean hasRoom(int index) {
        return index == 0 && balance.getAsLong() >= 0 && balance.getAsLong() < capacity;
    }

    private long fuelValue(ItemResource resource) {
        var stack = resource.toStack(1);
        long value = MediaHelper.extractMedia(stack, -1, true, false);
        return stack.isEmpty() ? value : 0;
    }

    @Override public int insert(ItemResource resource, int amount, TransactionContext transaction) {
        return insert(0, resource, amount, transaction);
    }

    @Override public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (!hasRoom(index) || amount <= 0 || resource.isEmpty()) return 0;
        int accepted;
        long next;
        if (resource.toStack(1).is(HexItems.CREATIVE_UNLOCKER.get())) {
            accepted = 1;
            next = -1;
        } else {
            long perItem = fuelValue(resource);
            if (perItem <= 0) return 0;
            long room = capacity - balance.getAsLong();
            accepted = (int) Math.min(amount, Math.ceilDiv(room, perItem));
            next = accepted > room / perItem ? capacity : balance.getAsLong() + accepted * perItem;
        }
        updateSnapshots(transaction);
        setBalance.accept(next);
        return accepted;
    }
    @Override public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return 0;
    }
    @Override protected Long createSnapshot() { return balance.getAsLong(); }
    @Override protected void revertToSnapshot(Long snapshot) { setBalance.accept(snapshot); }
    @Override protected void onRootCommit(Long before) { if (before != balance.getAsLong()) committed.run(); }
}
