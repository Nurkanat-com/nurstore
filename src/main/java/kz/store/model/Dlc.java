package kz.store.model;

public class Dlc extends Product {
    @Override public String type() { return "DLC"; }
    @Override public String typeLabel() { return "Дополнение"; }
}
