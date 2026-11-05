package model;

/** 매퍼와 JdbcTemplate이 돌려주는 읽기 전용 행 */
public record MemberRow(long id, String name, long teamId) { }
