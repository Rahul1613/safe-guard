package com.safeguard.app.domain.trigger

/**
 * Origin source of an emergency trigger input.
 */
enum class TriggerSource {
    VOLUME_KEY,
    SHAKE,
    WIDGET,
    TILE,
    IN_APP,
    BLUETOOTH_BUTTON,
    ACCIDENT_CRASH,
    FALL_DETECTION,
    HEADSET_BUTTON
}
