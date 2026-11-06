package dev.cotc.cotcwar;

/** Read-only view of a few settings for the compat classes (WarConfig's fields stay package-private). */
public final class WarConfigAccess {
    private WarConfigAccess() {
    }

    public static boolean cannonShotsRespectClaims() {
        try {
            return WarConfig.CANNON_SHOTS_RESPECT_CLAIMS.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }
}
