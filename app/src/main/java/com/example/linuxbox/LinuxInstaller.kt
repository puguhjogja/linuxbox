package com.example.linuxbox

import android.system.Os
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.net.URL

/** Mengunduh dan mengekstrak rootfs distro ke filesDir/rootfs. */
object LinuxInstaller {

    // Alpine minirootfs (kecil, ~3 MB). Periksa versi terbaru di dl-cdn.alpinelinux.org jika 404.
    const val ROOTFS_URL =
        "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/aarch64/alpine-minirootfs-3.20.3-aarch64.tar.gz"

    fun isInstalled(rootfs: File) = File(rootfs, "bin/sh").exists()

    fun install(runner: ProotRunner, log: (String) -> Unit) {
        val rootfs = runner.rootfs
        rootfs.mkdirs()
        log("Mengunduh rootfs...")
        val conn = URL(ROOTFS_URL).openConnection().apply { connectTimeout = 15000; readTimeout = 30000 }
        TarArchiveInputStream(GzipCompressorInputStream(BufferedInputStream(conn.getInputStream()))).use { tar ->
            var n = 0
            var e: TarArchiveEntry? = tar.nextTarEntry
            while (e != null) {
                extract(tar, e, rootfs)
                if (++n % 200 == 0) log("Mengekstrak... $n berkas")
                e = tar.nextTarEntry
            }
        }
        writeConfig(rootfs)
        log("Rootfs terpasang.")
    }

    private fun extract(tar: TarArchiveInputStream, e: TarArchiveEntry, root: File) {
        val out = File(root, e.name).canonicalFile
        if (!out.path.startsWith(root.canonicalPath)) return // cegah path traversal
        when {
            e.isDirectory -> { out.mkdirs(); Os.chmod(out.path, 0b111_101_101) }
            e.isSymbolicLink -> {
                out.parentFile?.mkdirs()
                out.delete()
                Os.symlink(e.linkName, out.path)
            }
            e.isLink -> { // hard link -> salin
                val src = File(root, e.linkName)
                if (src.exists()) { out.parentFile?.mkdirs(); src.copyTo(out, overwrite = true) }
            }
            e.isFile -> {
                out.parentFile?.mkdirs()
                out.outputStream().use { tar.copyTo(it) }
                Os.chmod(out.path, (e.mode and 0b111_111_111) or 0b110_000_000)
            }
            else -> {} // lewati device/fifo
        }
    }

    private fun writeConfig(root: File) {
        File(root, "etc/resolv.conf").apply { parentFile?.mkdirs(); writeText("nameserver 8.8.8.8\nnameserver 1.1.1.1\n") }
        File(root, "root").mkdirs()
        File(root, "tmp").mkdirs()
        File(root, "root/setup-desktop.sh").writeText(SETUP_DESKTOP)
        File(root, "root/start-vnc.sh").writeText(START_VNC)
    }

    private const val SETUP_DESKTOP = """#!/bin/sh
# Pasang desktop XFCE + server VNC (butuh internet, ~300 MB)
apk update
apk add xfce4 xfce4-terminal tigervnc dbus font-dejavu
echo "Selesai. Jalankan: sh /root/start-vnc.sh"
"""

    private const val START_VNC = """#!/bin/sh
mkdir -p /root/.vnc
[ -f /root/.vnc/passwd ] || { echo "Atur password VNC:"; vncpasswd; }
vncserver -kill :1 2>/dev/null
cat > /root/.vnc/xstartup <<'EOF'
#!/bin/sh
export XDG_RUNTIME_DIR=/tmp
dbus-launch --exit-with-session startxfce4 &
EOF
chmod +x /root/.vnc/xstartup
vncserver :1 -geometry 1280x720 -depth 24 -localhost yes
echo "VNC aktif di 127.0.0.1:5901"
"""
}
