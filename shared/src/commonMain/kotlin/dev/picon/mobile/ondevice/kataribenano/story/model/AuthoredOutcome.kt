package dev.picon.mobile.ondevice.kataribenano.story.model

/** Presentation identity for an authored engine outcome; it never resolves game rules. */
enum class AuthoredOutcome {
    GATE_MISSING_KEY,
    GATE_WRONG_USE,
    GATE_OPEN,
    ARCHIVE_READ,
    ARCHIVE_READ_DECIDED,
    CHOICE_LOCKED,
    READ_PAGE_FIRST,
    KEEP_PAGE,
    TRADE_PAGE,
    CHOICE_HELP,
    WEIGH_CHOICE_FIRST,
    TRAVEL_EVIDENCE,
    TRAVEL_WRIT,
    HINT_EVIDENCE,
    HINT_WRIT,
    HINT_MISSING,
    CHECKPOINT_DENIED,
    CLEAR_EVIDENCE,
    CLEAR_WRIT,
}
