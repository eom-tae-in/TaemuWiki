package ch28;

import java.io.Serializable;

public record BikeView(int version, String state) implements Serializable { }
