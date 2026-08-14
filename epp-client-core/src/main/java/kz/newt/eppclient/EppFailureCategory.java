package kz.newt.eppclient;

/** Stable categories used by the core, REST API and operator history. */
public enum EppFailureCategory {
    STATE,
    LOCAL_VALIDATION,
    CAPABILITY,
    EPP,
    TRANSPORT,
    PROTOCOL,
    INTERNAL
}
