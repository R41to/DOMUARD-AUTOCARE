package com.iacademy.pms.entity;

import java.util.EnumSet;
import java.util.Set;

/** The three PMS packages. Each tier includes every item of the tiers below it. */
public enum PackageTier {
    BASIC, STANDARD, FULL;

    /** This tier plus every lower tier, e.g. STANDARD -> {BASIC, STANDARD}. */
    public Set<PackageTier> included() { return EnumSet.range(BASIC, this); }
}
