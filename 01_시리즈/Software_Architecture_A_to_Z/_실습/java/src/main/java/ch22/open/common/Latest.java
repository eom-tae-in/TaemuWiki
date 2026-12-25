package ch22.open.common;

/** 공통이 대여를 다시 알아요. 두 모듈이 서로 아는 모양이에요. */
public record Latest(ch22.open.rental.Rentals rentals) { }
