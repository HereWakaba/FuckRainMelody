package wakaba.hiiro.fuckrainmelody.reclasses;

import net.minecraftforge.eventbus.BusBuilderImpl;
import net.minecraftforge.eventbus.EventBus;
import net.minecraftforge.eventbus.api.*;

import java.util.function.Consumer;

public class StopEventBus extends EventBus {
    public StopEventBus(BusBuilderImpl busBuilder) {
        super(busBuilder);
    }

    @Override
    public void register(final Object target) {
        return;
    }

    @Override
    public <T extends Event> void addListener(final Consumer<T> consumer) {
        return;
    }

    @Override
    public <T extends Event> void addListener(final EventPriority priority, final Consumer<T> consumer) {
        return;
    }

    @Override
    public <T extends Event> void addListener(final EventPriority priority, final boolean receiveCancelled, final Consumer<T> consumer) {
        return;
    }

    @Override
    public <T extends Event> void addListener(final EventPriority priority, final boolean receiveCancelled, final Class<T> eventType, final Consumer<T> consumer) {
        return;
    }

    @Override
    public <T extends GenericEvent<? extends F>, F> void addGenericListener(final Class<F> genericClassFilter, final Consumer<T> consumer) {
        return;
    }

    @Override
    public <T extends GenericEvent<? extends F>, F> void addGenericListener(final Class<F> genericClassFilter, final EventPriority priority, final Consumer<T> consumer) {
        return;
    }

    @Override
    public <T extends GenericEvent<? extends F>, F> void addGenericListener(final Class<F> genericClassFilter, final EventPriority priority, final boolean receiveCancelled, final Consumer<T> consumer) {
        return;}

    @Override
    public <T extends GenericEvent<? extends F>, F> void addGenericListener(final Class<F> genericClassFilter, final EventPriority priority, final boolean receiveCancelled, final Class<T> eventType, final Consumer<T> consumer) {
        return;
    }

    @Override
    public void unregister(Object object) {
        return;
    }

    @Override
    public boolean post(Event event) {
        return false;
    }

    @Override
    public boolean post(Event event, IEventBusInvokeDispatcher wrapper) {
        return false;
    }

    @Override
    public void handleException(IEventBus bus, Event event, IEventListener[] listeners, int index, Throwable throwable) {
        return;
    }

    @Override
    public void shutdown() {
        return;
    }

    @Override
    public void start() {
        return;
    }


}
