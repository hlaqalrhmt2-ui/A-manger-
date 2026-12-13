package com.example.data

import android.content.Context
import android.os.Binder
import android.os.Parcel
import android.os.Process
import androidx.annotation.Keep
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Privileged UserService hosted inside Shizuku's UID 2000 (ADB shell) or UID 0 (Root) process.
 * Uses direct Binder transactions so no AIDL codegen step is required.
 */
@Keep
class PrivilegedShellUserService : Binder {

    @Keep
    constructor() : super()

    @Keep
    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context) : super()

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        when (code) {
            TRANSACT_PING -> {
                data.enforceInterface(DESCRIPTOR)
                reply?.writeNoException()
                reply?.writeInt(Process.myUid())
                return true
            }
            TRANSACT_EXEC -> {
                data.enforceInterface(DESCRIPTOR)
                val command = data.readString().orEmpty()
                val timeoutMs = data.readLong().coerceIn(500L, 12_000L)
                val (exitCode, output) = runShellCommand(command, timeoutMs)
                reply?.writeNoException()
                reply?.writeInt(exitCode)
                reply?.writeString(output)
                return true
            }
            TRANSACT_DESTROY -> {
                data.enforceInterface(DESCRIPTOR)
                reply?.writeNoException()
                Runtime.getRuntime().exit(0)
                return true
            }
        }
        return super.onTransact(code, data, reply, flags)
    }

    private fun runShellCommand(command: String, timeoutMs: Long): Pair<Int, String> {
        return runCatching {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching -1 to "TIMEOUT"
            }
            val text = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            process.exitValue() to text
        }.getOrElse { err ->
            -2 to (err.message ?: "EXEC_ERROR")
        }
    }

    companion object {
        const val DESCRIPTOR = "com.example.data.IPrivilegedShellUserService"
        const val TRANSACT_PING = FIRST_CALL_TRANSACTION + 1
        const val TRANSACT_EXEC = FIRST_CALL_TRANSACTION + 2
        const val TRANSACT_DESTROY = FIRST_CALL_TRANSACTION + 3
    }
}
