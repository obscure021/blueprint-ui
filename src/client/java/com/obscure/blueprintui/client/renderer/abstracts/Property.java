package com.obscure.blueprintui.client.renderer.abstracts;

public abstract class Property<T, P extends Property<T, P>>
{
    private T value;

    public T get() { return value; }

    @SuppressWarnings("unchecked")
    public P set(T value)
    {
        this.value = value;
        return (P) this;
    }
}
