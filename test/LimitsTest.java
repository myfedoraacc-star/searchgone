package com.searchgone;

public class LimitsTest {
    public static void main(String[] args) {
        assert !Limits.isOver(0, Long.MAX_VALUE) : "0 means no limit";
        assert !Limits.isOver(30, 30 * 60_000L - 1);
        assert Limits.isOver(30, 30 * 60_000L);

        assert Limits.canChange(0, 30, 0) : "first limit";
        assert Limits.canChange(30, 60, 0) : "raise before using Instagram today";
        assert Limits.canChange(30, 10, 1) : "lowering is always allowed";
        assert !Limits.canChange(30, 31, 1) : "no raising after use";
        assert !Limits.canChange(30, 0, 1) : "no removing after use";
        System.out.println("LimitsTest passed");
    }
}
