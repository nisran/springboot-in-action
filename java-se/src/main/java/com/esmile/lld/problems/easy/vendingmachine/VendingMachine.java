package com.esmile.lld.problems.easy.vendingmachine;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public class VendingMachine {
    private final Map<String, Product> products = new HashMap<>();
    // status variables
    private int currentCoins = 0;
    private String selectedSlot = null;
    private State state = State.READY;

    public void restock(String slot, int qty, int price) {
        products.put(slot, new Product(slot, qty, price));
    }

    public void insertCoin(int cents) {
        currentCoins += cents;
    }

    public void select(String slot) {
        if (!state.equals(State.READY)) {
            throw new IllegalStateException();
        }
        Product product = products.get(slot);
        if (product == null || product.getQty() <= 0) {
            throw new IllegalStateException();
        }
        selectedSlot = slot;
        state = State.SELECTED;
    }

    public int dispense() {
        if (!state.equals(State.SELECTED) || currentCoins < products.get(selectedSlot).getPrice()) {
            selectedSlot = null;
            state = State.READY;
            throw new IllegalStateException();
        }
        // 出货
        products.get(selectedSlot).setQty(products.get(selectedSlot).getQty() - 1);
        // 找零
        int returnCoins = currentCoins - products.get(selectedSlot).getPrice();
        currentCoins = 0;
        // 交易停在已出货态，选中保留，等 cancel 关门
        state = State.DISPENSED;

        return returnCoins;
    }

    public int cancel() {
        int returnCoins = currentCoins;
        // 恢复原状
        currentCoins = 0;
        selectedSlot = null;
        state = State.READY;
        return returnCoins;
    }

    public int stock(String slot) {
        return products.get(slot).getQty();
    }

    @Data
    @AllArgsConstructor
    class Product{
        private final String slot;
        private int qty;
        private final int price;
    }

    enum State{
        READY,
        INSERT_COIN,
        SELECTED,
        DISPENSED,
        CANCELLED
    }
}
