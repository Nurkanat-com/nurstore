package kz.store.model;

public class Game extends Product {
    @Override public String type() { return "GAME"; }
    @Override public String typeLabel() { return "Игра"; }
}
