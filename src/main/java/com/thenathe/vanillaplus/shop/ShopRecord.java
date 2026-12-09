package com.thenathe.vanillaplus.shop;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Ownership is authoritative world data, never inferred from visible sign text. */
public final class ShopRecord {
    public String dimension;
    public long sign;
    public boolean front;
    public UUID owner;
    public String ownerName;
    public boolean locked;
    public boolean allChests;
    public List<Long> clusterChests = new ArrayList<>();
    public String lockTitle = "[Locked]";
    public boolean serverShop;
    public ShopSignMode mode = ShopSignMode.DEFAULT;
    public ShopSignMode mode() { return mode == null ? ShopSignMode.DEFAULT : mode; }
    public String goods;
    public int goodsCount;
    public String price;
    public int priceCount;
    /** Optional vanilla item ID for donations; absent in existing records means any item. */
    public String donationItem;
    public Long chest;
    public List<Long> chests = new ArrayList<>();
    public List<Long> supports = new ArrayList<>();
    public List<String> members = new ArrayList<>();

    public boolean canManage(ServerPlayer player) { return owner.equals(player.getUUID()); }
    public boolean canAccess(ServerPlayer player) {
        return canManage(player) || (locked && members.stream().anyMatch(name -> name.equalsIgnoreCase(player.getGameProfile().name())));
    }
    public ShopRecord copy() {
        ShopRecord copy = new ShopRecord();
        copy.dimension = dimension; copy.sign = sign; copy.front = front;
        copy.owner = owner; copy.ownerName = ownerName; copy.locked = locked; copy.lockTitle = lockTitle;
        copy.allChests = allChests; copy.clusterChests = new ArrayList<>(clusterChests);
        copy.serverShop = serverShop; copy.mode = mode; copy.goods = goods; copy.goodsCount = goodsCount;
        copy.price = price; copy.priceCount = priceCount; copy.donationItem = donationItem; copy.chest = chest;
        copy.chests = new ArrayList<>(chests); copy.supports = new ArrayList<>(supports); copy.members = new ArrayList<>(members);
        return copy;
    }
    public BlockPos signPos() { return BlockPos.of(sign); }
}
