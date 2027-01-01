package com.akylas.enforcedoze

import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import eu.darken.porter.sdk.PorterBackend
import eu.darken.porter.sdk.PorterConnection
import eu.darken.porter.sdk.extras.exec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/**
 * Routes shell commands directly through `porter_server` via `AppTransactions.NEW_PROCESS`
 * (`TRANSACTION_APP_BASE + 9 = 10009`) instead of spawning a dedicated ~100 MB `:porter_shell` JVM
 * per app. Falls back transparently to [PorterConnection.exec] on older Porter servers or Shizuku.
 */
internal object DirectPorterShell {
    data class Result(val exitCode: Int, val output: String, val errors: String)

    private const val SERVICE_DESCRIPTOR = "eu.darken.porter.server.IPorterService"
    private const val TRANSACTION_NEW_PROCESS = 10009

    private class DirectRemoteProcess(private val binder: IBinder) {
        private fun transactPfd(code: Int): ParcelFileDescriptor {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(PROCESS_DESCRIPTOR)
                binder.transact(code, data, reply, 0)
                reply.readException()
                check(reply.readInt() != 0) { "Remote process returned null ParcelFileDescriptor" }
                ParcelFileDescriptor.CREATOR.createFromParcel(reply)
            } finally {
                reply.recycle()
                data.recycle()
            }
        }

        val outputStream: ParcelFileDescriptor get() = transactPfd(TX_GET_OUTPUT_STREAM)
        val inputStream: ParcelFileDescriptor get() = transactPfd(TX_GET_INPUT_STREAM)
        val errorStream: ParcelFileDescriptor get() = transactPfd(TX_GET_ERROR_STREAM)

        fun waitFor(): Int {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(PROCESS_DESCRIPTOR)
                binder.transact(TX_WAIT_FOR, data, reply, 0)
                reply.readException()
                reply.readInt()
            } finally {
                reply.recycle()
                data.recycle()
            }
        }

        fun destroy() {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(PROCESS_DESCRIPTOR)
                binder.transact(TX_DESTROY, data, reply, 0)
                reply.readException()
            } finally {
                reply.recycle()
                data.recycle()
            }
        }

        companion object {
            private const val PROCESS_DESCRIPTOR = "eu.darken.porter.server.IPorterRemoteProcess"
            private const val TX_GET_OUTPUT_STREAM = IBinder.FIRST_CALL_TRANSACTION + 1
            private const val TX_GET_INPUT_STREAM = IBinder.FIRST_CALL_TRANSACTION + 2
            private const val TX_GET_ERROR_STREAM = IBinder.FIRST_CALL_TRANSACTION + 3
            private const val TX_WAIT_FOR = IBinder.FIRST_CALL_TRANSACTION + 4
            private const val TX_DESTROY = IBinder.FIRST_CALL_TRANSACTION + 6
        }
    }

    private fun startDirect(
        connection: PorterConnection,
        command: Array<String>,
        dir: String?,
    ): DirectRemoteProcess? {
        if (connection.backend != PorterBackend.PORTER) return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(SERVICE_DESCRIPTOR)
            data.writeStringArray(command)
            data.writeStringArray(null)
            data.writeString(dir)
            val handled = connection.binder.transact(TRANSACTION_NEW_PROCESS, data, reply, 0)
            if (!handled) return null
            reply.readException()
            val binder = reply.readStrongBinder() ?: return null
            DirectRemoteProcess(binder)
        } catch (_: Throwable) {
            null
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    suspend fun exec(
        connection: PorterConnection,
        vararg command: String,
        dir: String? = null,
    ): Result = withContext(Dispatchers.IO) {
        val remote = startDirect(connection, arrayOf(*command), dir)
            ?: return@withContext connection.exec(*command, dir = dir).let {
                Result(it.exitCode, it.output, it.errors)
            }
        try {
            ParcelFileDescriptor.AutoCloseOutputStream(remote.outputStream).close()
            val stderrPfd = remote.errorStream
            val stdoutPfd = remote.inputStream
            val stderrDef = async(Dispatchers.IO) {
                ParcelFileDescriptor.AutoCloseInputStream(stderrPfd).bufferedReader().use { it.readText() }
            }
            val stdout = ParcelFileDescriptor.AutoCloseInputStream(stdoutPfd).bufferedReader().use { it.readText() }
            val stderr = stderrDef.await()
            Result(remote.waitFor(), stdout, stderr)
        } catch (e: CancellationException) {
            runCatching { remote.destroy() }
            throw e
        } finally {
            runCatching { remote.destroy() }
        }
    }
}
