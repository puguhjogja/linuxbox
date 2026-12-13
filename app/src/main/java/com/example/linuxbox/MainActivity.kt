package com.example.linuxbox

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.method.ScrollingMovementMethod
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.OutputStreamWriter
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var runner: ProotRunner
    private lateinit var console: TextView
    private lateinit var input: EditText
    private var stdin: OutputStreamWriter? = null
    private var proc: Process? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runner = ProotRunner(this)

        console = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextColor(0xFFDDDDDD.toInt())
            setBackgroundColor(0xFF111111.toInt())
            setPadding(16, 16, 16, 16)
            movementMethod = ScrollingMovementMethod()
        }
        input = EditText(this).apply {
            hint = "ketik perintah lalu Enter"
            typeface = Typeface.MONOSPACE
            maxLines = 1
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, _, _ -> send(); true }
        }
        val btnInstall = Button(this).apply { text = "Pasang"; setOnClickListener { install() } }
        val btnShell = Button(this).apply { text = "Shell"; setOnClickListener { start(runner.shell()) } }
        val btnDesktop = Button(this).apply { text = "Desktop"; setOnClickListener { desktop() } }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            listOf(btnInstall, btnShell, btnDesktop).forEach {
                addView(it, LinearLayout.LayoutParams(0, -2, 1f))
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bar)
            addView(console, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(input)
        })

        if (!runner.prootAvailable()) {
            println2("PERINGATAN: libproot.so tidak ditemukan di jniLibs. Baca README.md.")
        } else if (!LinuxInstaller.isInstalled(runner.rootfs)) {
            println2("Tekan 'Pasang' untuk mengunduh Linux (Alpine).")
        } else {
            println2("Linux siap. Tekan 'Shell'.")
        }
    }

    private fun println2(s: String) = runOnUiThread {
        console.append(s + "\n")
        val lay = console.layout ?: return@runOnUiThread
        val y = lay.getLineTop(console.lineCount) - console.height
        if (y > 0) console.scrollTo(0, y)
    }

    private fun install() {
        thread {
            try { LinuxInstaller.install(runner, ::println2) }
            catch (e: Exception) { println2("Gagal: ${e.message}") }
        }
    }

    private fun start(pb: ProcessBuilder) {
        if (!LinuxInstaller.isInstalled(runner.rootfs)) { println2("Pasang dulu."); return }
        proc?.destroy()
        thread {
            try {
                val p = pb.start()
                proc = p
                stdin = OutputStreamWriter(p.outputStream)
                p.inputStream.bufferedReader().forEachLine { println2(it) }
                println2("[proses selesai: ${p.waitFor()}]")
            } catch (e: Exception) { println2("Gagal: ${e.message}") }
        }
    }

    private fun send() {
        val s = input.text.toString()
        input.setText("")
        println2("$ $s")
        thread { try { stdin?.apply { write(s + "\n"); flush() } } catch (_: Exception) {} }
    }

    private fun desktop() {
        println2("Menjalankan setup desktop (sekali saja) lalu VNC. Lihat output di bawah.")
        start(runner.build("/bin/sh", "-c",
            "[ -x /usr/bin/startxfce4 ] || sh /root/setup-desktop.sh; sh /root/start-vnc.sh"))
        // Fase 1: buka lewat aplikasi VNC viewer eksternal (mis. bVNC / RealVNC) ke 127.0.0.1:5901.
        input.postDelayed({
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("vnc://127.0.0.1:5901"))) }
            catch (_: Exception) { Toast.makeText(this, "Pasang aplikasi VNC viewer (mis. bVNC)", Toast.LENGTH_LONG).show() }
        }, 1000)
    }

    override fun onDestroy() { proc?.destroy(); super.onDestroy() }
}
