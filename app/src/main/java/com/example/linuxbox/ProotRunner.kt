package com.example.linuxbox

import android.content.Context
import java.io.File

/** Menjalankan proses di dalam rootfs lewat proot (tanpa root). */
class ProotRunner(private val ctx: Context) {

    val rootfs = File(ctx.filesDir, "rootfs")
    private val tmp = File(ctx.filesDir, "tmp").apply { mkdirs() }
    private val nativeDir = ctx.applicationInfo.nativeLibraryDir

    // proot & loader disajikan sebagai "library" agar boleh dieksekusi (lihat README).
    private val proot get() = File(nativeDir, "libproot.so")
    private val loader get() = File(nativeDir, "libproot-loader.so")

    fun prootAvailable() = proot.exists()

    fun build(vararg inner: String): ProcessBuilder {
        val cmd = mutableListOf(
            proot.absolutePath,
            "--link2symlink", "-0",
            "-r", rootfs.absolutePath,
            "-b", "/dev", "-b", "/proc", "-b", "/sys",
            "-w", "/root",
            "/usr/bin/env", "-i",
            "HOME=/root",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "TERM=xterm-256color",
            "LANG=C.UTF-8",
        )
        cmd += inner
        val pb = ProcessBuilder(cmd).redirectErrorStream(true)
        pb.environment().apply {
            put("PROOT_TMP_DIR", tmp.absolutePath)
            put("LD_LIBRARY_PATH", nativeDir) // agar libtalloc.so ditemukan
            if (loader.exists()) put("PROOT_LOADER", loader.absolutePath)
        }
        return pb
    }

    fun shell(): ProcessBuilder = build("/bin/sh", "-l")

    fun script(path: String): ProcessBuilder = build("/bin/sh", path)
}
