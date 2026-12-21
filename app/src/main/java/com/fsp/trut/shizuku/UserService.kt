package com.fsp.trut.shizuku

import android.os.Process as AndroidProcess
import androidx.annotation.Keep
import com.fsp.trut.IUserService
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.exitProcess

@Keep
class UserService : IUserService.Stub() {

    private class ProcessSession(
        val process: Process,
        val outputQueue: ConcurrentLinkedQueue<String> = ConcurrentLinkedQueue(),
        val finished: AtomicBoolean = AtomicBoolean(false),
        val exitCode: AtomicInteger = AtomicInteger(-1)
    )

    private val sessions = ConcurrentHashMap<String, ProcessSession>()

    override fun destroy() {
        sessions.values.forEach { session ->
            runCatching { session.process.destroyForcibly() }
        }
        sessions.clear()
        exitProcess(0)
    }

    override fun getUid(): Int {
        return AndroidProcess.myUid()
    }

    override fun execCommand(command: String): String {
        return try {
            val process = ProcessBuilder("/system/bin/sh", "-c", command)
                .redirectErrorStream(true)
                .start()

            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val output = java.lang.StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.append(line).append("\n")
            }
            val exitCode = process.waitFor()
            output.append("EXIT_CODE:").append(exitCode)
            output.toString()
        } catch (e: Exception) {
            "ERROR: " + e.message
        }
    }

    override fun writeBinaryFile(data: ByteArray, destPath: String): Boolean {
        return try {
            val file = File(destPath)
            if (file.exists()) {
                file.delete()
            }
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { outputStream ->
                outputStream.write(data)
                outputStream.flush()
            }
            file.setExecutable(true, false)
            val chmodProcess = ProcessBuilder("/system/bin/sh", "-c", "chmod 755 $destPath").start()
            chmodProcess.waitFor()

            val testProcess = ProcessBuilder("/system/bin/sh", "-c", "test -x $destPath").start()
            val testExitCode = testProcess.waitFor()

            file.exists() && (file.length() > 0) && (testExitCode == 0 || file.canExecute())
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    override fun startProcess(sessionId: String, command: String): Boolean {
        sessions.remove(sessionId)?.let { existing ->
            if (!existing.finished.get()) {
                runCatching { existing.process.destroyForcibly() }
            }
        }
        return try {
            val process = ProcessBuilder("/system/bin/sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val session = ProcessSession(process)
            sessions[sessionId] = session

            val readerThread = Thread {
                try {
                    BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            session.outputQueue.add(line)
                        }
                    }
                } catch (e: Exception) {
                    if (!session.finished.get()) {
                        session.outputQueue.add("[ERROR] Stream read failed: ${e.message}")
                    }
                } finally {
                    val code = runCatching { process.waitFor() }.getOrElse { -1 }
                    session.exitCode.set(code)
                    session.finished.set(true)
                }
            }
            readerThread.isDaemon = true
            readerThread.name = "trut-proc-$sessionId"
            readerThread.start()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    override fun readProcessOutput(sessionId: String): String {
        val session = sessions[sessionId] ?: return ""
        val sb = StringBuilder()
        var first = true
        while (true) {
            val line = session.outputQueue.poll() ?: break
            if (!first) sb.append('\n')
            sb.append(line)
            first = false
        }
        return sb.toString()
    }

    override fun isProcessRunning(sessionId: String): Boolean {
        val session = sessions[sessionId] ?: return false
        return !session.finished.get()
    }

    override fun getProcessExitCode(sessionId: String): Int {
        val session = sessions[sessionId] ?: return -1
        return session.exitCode.get()
    }

    override fun killProcess(sessionId: String) {
        val session = sessions.remove(sessionId) ?: return
        runCatching {
            if (!session.finished.get()) {
                session.process.destroyForcibly()
            }
        }
    }
}
