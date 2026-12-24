package com.searchgone;

/** Time-limit rules. A limit of 0 means no limit. */
final class Limits {
    static boolean isOver(int limitMinutes, long usedMs) {
        return limitMinutes > 0 && usedMs >= limitMinutes * 60_000L;
    }

    /** Once Instagram has been used today, an existing limit can only go down. */
    static boolean canChange(int current, int next, long usedMs) {
        return current == 0 || usedMs == 0 || (next > 0 && next <= current);
    }
}
