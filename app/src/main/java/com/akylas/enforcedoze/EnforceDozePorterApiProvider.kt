package com.akylas.enforcedoze

import android.annotation.SuppressLint
import android.os.Bundle
import eu.darken.porter.sdk.Porter
import eu.darken.porter.sdk.PorterApiProvider
import eu.darken.porter.sdk.PorterConnectionState

/**
 * Accepts native Porter wire binders from any Porter manager (official or custom-packaged)
 * without rejecting based on a hardcoded manager package name.
 */
class EnforceDozePorterApiProvider : PorterApiProvider() {

    @SuppressLint("RestrictedApi")
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val result = super.call(method, arg, extras)
        if (method == METHOD_SEND_BINDER &&
            Porter.state.value is PorterConnectionState.Disconnected
        ) {
            val ctx = context
            val binder = extras?.getBinder(EXTRA_BINDER)
            if (ctx != null && binder != null) {
                Porter.onBinderReceived(binder, ctx.packageName)
            }
        }
        return result
    }

    companion object {
        private const val METHOD_SEND_BINDER = "sendBinder"
        private const val EXTRA_BINDER = "eu.darken.porter.server.extra.BINDER"
    }
}
