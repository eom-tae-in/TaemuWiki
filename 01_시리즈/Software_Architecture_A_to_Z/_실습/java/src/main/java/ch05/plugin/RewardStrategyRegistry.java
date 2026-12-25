package ch05.plugin;

/** 언젠가 쓰려고 미리 만든 확장 지점. 구현은 하나뿐이에요. */
public class RewardStrategyRegistry { private final java.util.Map<String, RewardStrategy> all = java.util.Map.of("default", new RewardStrategyFactory().create("default")); public RewardStrategy get(String type) { return all.get(type); } }
