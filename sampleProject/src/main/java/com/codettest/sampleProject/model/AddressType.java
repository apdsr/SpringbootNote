package com.codettest.sampleProject.model;

/**
 * Stored as the text HOME or WORK, not as 0 or 1.
 * EnumType.ORDINAL breaks when a new value is inserted at the top of this file.
 *
 * Follow-up question:
 *
 * Q: Renaming HOME to RESIDENCE with STRING. What happens?
 * A: Existing rows still say HOME, and loading them throws. A rename needs a
 *    data migration. For a stored code that must not change, an
 *    AttributeConverter can map the enum to a fixed value.
 */
public enum AddressType {
    HOME,
    WORK
}
