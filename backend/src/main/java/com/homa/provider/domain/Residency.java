package com.homa.provider.domain;

/** What the identity verification service found a person to be: only citizens and permanent residents can be verified (PRV-1). */
public enum Residency {
    CITIZEN,
    PERMANENT_RESIDENT,
    FOREIGNER
}
