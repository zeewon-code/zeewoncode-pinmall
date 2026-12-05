package com.zeewoncode.pinmall.lock;

public final class LockKeys {

    private static final String PREFIX = "pinmall:lock:";

    private LockKeys() {
    }

    public static String orderCreate(Long userId) {
        return PREFIX + "order:create:" + userId;
    }

    public static String task(String name) {
        return PREFIX + "task:" + name;
    }
}
