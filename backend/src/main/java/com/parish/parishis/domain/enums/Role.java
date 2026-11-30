package com.parish.parishis.domain.enums;

/** Same names as the users.role enum in MySQL. */
public enum Role {
    CONGREGANT, VICAR, CURATE, SECRETARY, PRAISE_TEAM, MEDIA_TEAM, IT_ADMIN;

    /** Spring Security authority string, e.g. ROLE_VICAR. */
    public String authority() {
        return "ROLE_" + name();
    }
}
