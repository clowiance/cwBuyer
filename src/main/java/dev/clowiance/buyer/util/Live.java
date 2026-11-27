package dev.clowiance.buyer.util;

import java.util.function.Supplier;

// значение, которое можно подменить при перезагрузке конфига без пересоздания сервисов
public final class Live<T> implements Supplier<T> {

    private volatile T value;

    public Live(T value) {
        this.value = value;
    }

    @Override
    public T get() {
        return value;
    }

    public void set(T value) {
        this.value = value;
    }
}
