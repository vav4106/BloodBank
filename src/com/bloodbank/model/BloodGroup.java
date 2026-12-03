package com.bloodbank.model;

import java.util.EnumSet;
import java.util.Set;

public enum BloodGroup {
    A_POS("A+"),
    A_NEG("A-"),
    B_POS("B+"),
    B_NEG("B-"),
    AB_POS("AB+"),
    AB_NEG("AB-"),
    O_POS("O+"),
    O_NEG("O-");

    private final String label;

    BloodGroup(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    // Converts user input like "A+" or "o-" into the corresponding Enum
    public static BloodGroup fromString(String text) {
        for (BloodGroup bg : BloodGroup.values()) {
            if (bg.label.equalsIgnoreCase(text.trim())) {
                return bg;
            }
        }
        throw new IllegalArgumentException("Invalid blood group: " + text);
    }

    // Returns all blood groups that can safely donate to THIS blood group
    public Set<BloodGroup> getCompatibleDonorGroups() {
        switch (this) {
            case O_NEG:
                return EnumSet.of(O_NEG);
            case O_POS:
                return EnumSet.of(O_NEG, O_POS);
            case A_NEG:
                return EnumSet.of(O_NEG, A_NEG);
            case A_POS:
                return EnumSet.of(O_NEG, O_POS, A_NEG, A_POS);
            case B_NEG:
                return EnumSet.of(O_NEG, B_NEG);
            case B_POS:
                return EnumSet.of(O_NEG, O_POS, B_NEG, B_POS);
            case AB_NEG:
                return EnumSet.of(O_NEG, A_NEG, B_NEG, AB_NEG);
            case AB_POS:
                return EnumSet.allOf(BloodGroup.class); // Universal recipient
            default:
                return EnumSet.noneOf(BloodGroup.class);
        }
    }

    @Override
    public String toString() {
        return label;
    }
}