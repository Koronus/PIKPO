package com.example.Backend.Directum.common.events;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;


public final class Subject<T> {
    private final List<Consumer<T>> observers = new CopyOnWriteArrayList<>();

    public void subscribe(Consumer<T> observer) {
        observers.add(observer);
    }

    public void publish(T event) {
        for (Consumer<T> observer : observers) {
            observer.accept(event);
        }
    }
}
