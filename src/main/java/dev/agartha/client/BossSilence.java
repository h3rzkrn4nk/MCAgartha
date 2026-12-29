package dev.agartha.client;

/** The quiet after a boss fight, before the area's playlist starts again. Asked once every client tick. */
final class BossSilence {
    /** Two minutes. */
    static final int TICKS = 2400;
    private boolean fighting;
    private int left;

    /**
     * @param listening in Agartha, with Boss Music turned on
     * @param fight a boss theme should play now
     * @return whether no music may play now
     */
    boolean tick(boolean listening, boolean fight) {
        if (!listening || fight) {
            fighting = listening;
            left = 0;
            return false;
        }
        if (fighting) {
            fighting = false;
            left = TICKS;
        }
        return left > 0 && left-- > 0;
    }
}
