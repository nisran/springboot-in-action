package com.esmile.lld.problems.medium.digitalwallet;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public class WalletV2 {
    private final Map<String, Account> accounts = new ConcurrentHashMap<>();

    public WalletV2() {
    }

    public String createAccount(int initialCents) {
       while (true) {
           String accountId = UUID.randomUUID().toString();
           if (!accounts.containsKey(accountId)) {
               accounts.put(accountId, new Account(accountId, initialCents));
               return accountId;
           }
       }
    }

    public void transfer(String from, String to, int cents) throws InterruptedException {
        Account fromAccount = accounts.get(from);
        Account toAccount = accounts.get(to);

        if (fromAccount == null || toAccount == null
                || from.equals(to)
                || cents <= 0
        ) {
            throw new IllegalStateException("Invalid transfer");
        }
        Account smallerAccount = from.compareTo(to)<0?fromAccount:toAccount;
        Account largerAccount = from.compareTo(to)>0?fromAccount:toAccount;


        if (!smallerAccount.lock.tryLock(100, TimeUnit.MILLISECONDS)) {
            throw new IllegalStateException("Invalid transfer");
        }
        try {
            if (!largerAccount.lock.tryLock(100, TimeUnit.MILLISECONDS)) {
                throw new IllegalStateException("Invalid transfer");
            }
            try {
                if (fromAccount.cents < cents) {
                    throw new IllegalStateException("Insufficient balance");
                }
                fromAccount.cents -= cents;
                fromAccount.transactions.add(new Account.Transaction(Type.OUT, to, cents));

                toAccount.cents += cents;
                toAccount.transactions.add(new Account.Transaction(Type.IN, from, cents));
            } finally {
                largerAccount.lock.unlock();
            }
        } finally {
            smallerAccount.lock.unlock();
        }
    }

    public int balance(String accountId) {
        if (!accounts.containsKey(accountId)) {
            throw new IllegalStateException("Invalid account");
        }
        return accounts.get(accountId).cents;
    }

    public List<String> statement(String accountId) {
        return accounts.get(accountId).transactions.stream()
                .map(t -> t.type() + " " + t.otherAccountId() + " " + t.cents())
                .toList();
    }
    static class Account {
        private final String accountId;
        private int cents;
        private final List<Transaction> transactions = new ArrayList<>();
        private final ReentrantLock lock = new ReentrantLock();

        public Account(String accountId, int cents) {
            this.accountId = accountId;
            this.cents = cents;
        }
        record Transaction (Type type, String otherAccountId, int cents) { }
    }

    enum Type{ IN, OUT }
}
