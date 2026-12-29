package com.esmile.lld.concurrency.sync;


/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public class AbcPrinter {
    private int order = 1;
    private int rounds;

    public AbcPrinter(int rounds) {
        this.rounds = rounds;
    }

    public synchronized void printA(Runnable print) {
        while (rounds > 0) {
            while (order != 1 && rounds > 0) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            if (rounds == 0) {
                return;
            }
            print.run();
            order = 2;
            notifyAll();
        }
    }

    public synchronized void printB(Runnable print) {
        while (rounds > 0) {
            while (order != 2 && rounds > 0) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            if (rounds == 0) {
                return;
            }
            print.run();
            order = 3;
            notifyAll();
        }
    }

    public synchronized void printC(Runnable print) {
        while (rounds > 0) {
            while (order != 3 && rounds > 0) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            if (rounds == 0) {
                return;
            }
            print.run();
            rounds--;
            order = 1;
            notifyAll();
        }
    }
}
