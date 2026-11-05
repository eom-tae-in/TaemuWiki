package fr;

import api.*;

@Lang("fr")
public class BonjourFr implements Greeter {
    public BonjourFr() { System.out.println("     (BonjourFr 객체 생성)"); }
    public String greet(String n) { return "Bonjour, " + n; }
}
