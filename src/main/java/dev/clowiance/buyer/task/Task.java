package dev.clowiance.buyer.task;

@FunctionalInterface
public interface Task {

    Task NOOP = () -> {
    };

    void cancel();
}
