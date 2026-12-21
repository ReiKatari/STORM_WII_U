package com.stormwiiu.emulator.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

object StormUserStorage {
    private const val TAG = "StormUserStorage"
    const val ROOT_FOLDER_NAME = "STORM WII U"
    private const val DEBOUNCE_MS = 15_000L

    val STANDARD_SUBDIRS: List<String> = listOf(
        "bios",
        "saves",
        "states",
        "cheats",
        "covers",
        "screenshots",
        "shaders",
        "bezels",
        "roms",
        "logs",
        "settings",
        "drivers",
        "cache",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = AtomicBoolean(false)
    private val lastRunElapsedMs = AtomicLong(0L)

    fun hasStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun isDirectoryWritable(dir: File): Boolean {
        return runCatching {
            if (!dir.exists() && !dir.mkdirs()) return@runCatching false
            if (!dir.isDirectory) return@runCatching false
            val probe = File(dir, ".storm_write_probe")
            probe.writeText("ok")
            val ok = probe.isFile && probe.delete()
            ok || !probe.exists()
        }.getOrDefault(false)
    }

    fun resolveRootDir(context: Context): File {
        if (hasStoragePermission(context)) {
            val publicRoot = File(Environment.getExternalStorageDirectory(), ROOT_FOLDER_NAME)
            if (isDirectoryWritable(publicRoot)) {
                return publicRoot
            }
        }
        return (context.getExternalFilesDir(null) ?: context.filesDir).apply { mkdirs() }
    }

    fun resolveSubdir(context: Context, subdir: String): File {
        val dir = File(resolveRootDir(context), subdir)
        runCatching { dir.mkdirs() }
        return dir
    }

    fun ensureAndMigrateAsync(context: Context, force: Boolean = false) {
        val appContext = context.applicationContext ?: context
        val now = SystemClock.elapsedRealtime()
        val prev = lastRunElapsedMs.get()
        if (!force && prev > 0L && (now - prev) < DEBOUNCE_MS) return
        if (!inFlight.compareAndSet(false, true)) return
        scope.launch {
            try {
                lastRunElapsedMs.set(SystemClock.elapsedRealtime())
                val root = resolveRootDir(appContext)
                for (sub in STANDARD_SUBDIRS) {
                    runCatching { File(root, sub).mkdirs() }
                }
                if (hasStoragePermission(appContext)) {
                    val publicRoot = File(Environment.getExternalStorageDirectory(), ROOT_FOLDER_NAME)
                    if (runCatching { root.canonicalPath == publicRoot.canonicalPath }.getOrDefault(false)) {
                        migrateLegacyDirs(appContext, publicRoot)
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "ensureAndMigrateAsync failed: ${t.message}")
            } finally {
                inFlight.set(false)
            }
        }
    }

    private fun migrateLegacyDirs(context: Context, targetRoot: File) {
        val legacyRoots = listOfNotNull(
            context.getExternalFilesDir(null),
            context.filesDir,
        ).distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

        val mappings = listOf(
            "saves" to "saves",
            "states" to "states",
            "bios" to "bios",
            "shaders" to "shaders",
            "bezels" to "bezels",
            "custom_covers" to "covers/custom",
            "screenshots" to "screenshots",
        )

        for (legacyRoot in legacyRoots) {
            if (runCatching { legacyRoot.canonicalPath == targetRoot.canonicalPath }.getOrDefault(false)) continue
            for ((srcName, dstRel) in mappings) {
                val srcDir = File(legacyRoot, srcName)
                if (!srcDir.isDirectory) continue
                val dstDir = File(targetRoot, dstRel)
                copyTreeIfMissingOrNewer(srcDir, dstDir)
            }
        }
    }

    private fun copyTreeIfMissingOrNewer(srcDir: File, dstDir: File) {
        val children = srcDir.listFiles() ?: return
        runCatching { dstDir.mkdirs() }
        for (child in children) {
            val target = File(dstDir, child.name)
            if (child.isDirectory) {
                copyTreeIfMissingOrNewer(child, target)
            } else if (child.isFile) {
                val shouldCopy = !target.exists() ||
                    child.lastModified() > target.lastModified() ||
                    (child.length() > 0L && target.length() == 0L)
                if (shouldCopy) {
                    runCatching {
                        target.parentFile?.mkdirs()
                        child.inputStream().use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                        target.setLastModified(child.lastModified())
                    }
                }
            }
        }
    }
}
