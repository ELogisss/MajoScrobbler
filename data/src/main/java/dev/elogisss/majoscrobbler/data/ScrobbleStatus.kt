package dev.elogisss.majoscrobbler.data

/** Estado de un scrobble en la cola local. */
enum class ScrobbleStatus {
    PENDING,
    SENT,
    FAILED,
}
