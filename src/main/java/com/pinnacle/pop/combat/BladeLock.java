package com.pinnacle.pop.combat;

/** Contact types and timing shared by the server, the Epic Fight pose and the HUD. */
public final class BladeLock {
    public static final int CANCEL = -1, GUARD = 0, PARRY = 1, REBOUND = 2, LOCK = 3,
            BREAK = 4, SCISSOR = 5, PLUNGE = 6;
    public static final int DURATION = 28, BEAT = 18, WINDOW = 3;
    private BladeLock() {}
}
