package ch05.plugin;

/** 언젠가 쓰려고 미리 만든 확장 지점. 구현은 하나뿐이에요. */
public class RewardStrategyFactory { public RewardStrategy create(String type) { return switch (type) { case "default" -> new DefaultRewardStrategy(); default -> throw new IllegalArgumentException(type); }; } }
