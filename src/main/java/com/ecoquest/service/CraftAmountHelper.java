package com.ecoquest.service;

/**
 * Pure calculation helper for exact shift-click craft output counts.
 */
public final class CraftAmountHelper {
    private CraftAmountHelper() {
    }

    /**
     * Computes exact crafted item count across normal click and shift-click crafting.
     *
     * @param resultAmountPerCraft output stack size for a single craft
     * @param matrixNonEmptyAmounts stack sizes of non-empty ingredient slots in the crafting matrix
     * @param shiftClick whether the player shift-clicked the result slot
     * @param availableInventorySpace how many items of the result type fit in the player's inventory
     * @return exact number of crafted items received
     */
    public static int computeCraftedAmount(
            int resultAmountPerCraft,
            int[] matrixNonEmptyAmounts,
            boolean shiftClick,
            int availableInventorySpace
    ) {
        if (resultAmountPerCraft <= 0) {
            return 0;
        }
        if (!shiftClick) {
            return resultAmountPerCraft;
        }
        if (matrixNonEmptyAmounts == null || matrixNonEmptyAmounts.length == 0 || availableInventorySpace <= 0) {
            return 0;
        }
        int maxCrafts = Integer.MAX_VALUE;
        for (int amt : matrixNonEmptyAmounts) {
            if (amt > 0 && amt < maxCrafts) {
                maxCrafts = amt;
            }
        }
        if (maxCrafts == Integer.MAX_VALUE || maxCrafts <= 0) {
            return 0;
        }
        long desiredItems = (long) maxCrafts * resultAmountPerCraft;
        long fitCrafts = Math.min(maxCrafts, availableInventorySpace / (long) resultAmountPerCraft);
        if (fitCrafts <= 0) {
            return 0;
        }
        return (int) Math.min(desiredItems, fitCrafts * resultAmountPerCraft);
    }
}
