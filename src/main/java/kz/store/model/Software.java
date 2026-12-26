package kz.store.model;

public class Software extends Product {
    @Override public String type() { return "SOFTWARE"; }
    @Override public String typeLabel() { return "Программа"; }
}
