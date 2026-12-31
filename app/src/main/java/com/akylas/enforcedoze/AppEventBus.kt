package com.akylas.enforcedoze

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Lightweight in-process event bus replacing deprecated LocalBroadcastManager.
 */
object AppEventBus {
    sealed interface Event {
        data object ReloadSettings : Event
        data object ReloadNotificationBlocklist : Event
        data object ReloadAppBlocklist : Event
        data object ReenterDoze : Event
        data class ServiceStateChanged(val active: Boolean) : Event
        data class IgnoreBatteryResult(val ignored: Boolean) : Event
    }

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 32)
    val events = _events.asSharedFlow()

    fun emit(event: Event) {
        _events.tryEmit(event)
    }
}
