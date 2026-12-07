package dev.agartha.vril;

/**
 * A Wayshrine for testing, found only in the creative menu: it works like any Wayshrine but never
 * runs out of Kindlings and never rolls a limit. It has no recipe and drops nothing.
 */
public final class DebugWayshrineBlock extends WayshrineBlock {
    public DebugWayshrineBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean unlimited() {
        return true;
    }
}
