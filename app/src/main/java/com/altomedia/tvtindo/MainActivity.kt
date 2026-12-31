package com.altomedia.tvtindo

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.annotation.RawRes
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.altomedia.tvtindo.databinding.ActivityMainBinding
import com.altomedia.tvtindo.data.datastore.SettingsPreferences
import com.altomedia.tvtindo.data.ota.OtaInstaller
import com.altomedia.tvtindo.data.ota.OtaRelease
import com.altomedia.tvtindo.data.ota.OtaUpdateManager
import com.altomedia.tvtindo.data.ota.isNewerVersion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var settingsPreferences: SettingsPreferences

    private var pkgSlot1 = "com.netflix.ninja"
    private var pkgSlot2 = "com.google.android.youtube.tv"
    private var pkgSlot3 = "com.unitv.player"
    private var receiverRegistered = false
    private var downloadReceiverRegistered = false

    private val otaUpdateManager by lazy { OtaUpdateManager(BuildConfig.OTA_REPOSITORY) }
    private var updateDialog: AlertDialog? = null
    private var pendingDownloadId = -1L
    private var lastOtaCheckAt = 0L

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
            if (id != pendingDownloadId) return
            pendingDownloadId = -1L
            instalarAtualizacao()
        }
    }

    // 1. PENDENGAR SISTEM: Mendeteksi saat Anda memasang/menghapus aplikasi
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // Segera memperbarui daftar aplikasi
            carregarGradeDeApps()
        }
    }

    private val pickBannerImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri ->
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                lifecycleScope.launch {
                    settingsPreferences.saveBannerUris(uri.toString())
                    safeSetImageUri(binding.imgBanner, uri)
                    Toast.makeText(this@MainActivity, "Banner diperbarui!", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsPreferences = SettingsPreferences(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Sebagai launcher, tombol BACK tidak boleh menutup aplikasi.
                if (isFocusInAppGrid()) {
                    binding.mainScrollView.smoothScrollTo(0, 0)
                    binding.cardApp1.requestFocus()
                }
            }
        })

        setupFocusAnimations()
        carregarConfiguracoesSalvas()
        configurarCliques()
        carregarGradeDeApps()

        // Mendaftarkan pendengar untuk memantau pemasangan dan penghapusan
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true

        iniciarOta()
    }

    override fun onDestroy() {
        super.onDestroy()
        updateDialog?.dismiss()
        updateDialog = null
        if (downloadReceiverRegistered) {
            try {
                unregisterReceiver(downloadReceiver)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            downloadReceiverRegistered = false
        }
        // Membersihkan pendengar untuk menghemat memori saat menutup aplikasi
        if (receiverRegistered) {
            try {
                unregisterReceiver(packageReceiver)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            receiverRegistered = false
        }
    }

    private fun setupFocusAnimations() {
        binding.cardBanner.setupTVFocusAnimation()
        binding.cardApp1.setupTVFocusAnimation()
        binding.cardApp2.setupTVFocusAnimation()
        binding.cardApp3.setupTVFocusAnimation()
        binding.cardSettings.setupTVFocusAnimation()
        binding.cardStore.setupTVFocusAnimation()
        binding.cardInfo.setupTVFocusAnimation()

        binding.btnWifi.setupTVFocusAnimation()
        binding.btnCast.setupTVFocusAnimation()
        binding.btnBluetooth.setupTVFocusAnimation()

        binding.cardApp1.requestFocus()
    }

    private fun carregarConfiguracoesSalvas() {
        lifecycleScope.launch {
            settingsPreferences.shortcut1Flow.collect {
                if (!it.isNullOrEmpty()) pkgSlot1 = it
                atualizarVisualCard(pkgSlot1, binding.iconApp1)
            }
        }
        lifecycleScope.launch {
            settingsPreferences.shortcut2Flow.collect {
                if (!it.isNullOrEmpty()) pkgSlot2 = it
                atualizarVisualCard(pkgSlot2, binding.iconApp2)
            }
        }
        lifecycleScope.launch {
            settingsPreferences.shortcut3Flow.collect {
                if (!it.isNullOrEmpty()) pkgSlot3 = it
                atualizarVisualCard(pkgSlot3, binding.iconApp3)
            }
        }
        lifecycleScope.launch {
            settingsPreferences.bannerUrisFlow.collect { uriStr ->
                if (!uriStr.isNullOrEmpty()) {
                    try {
                        safeSetImageUri(binding.imgBanner, uriStr.toUri())
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    // ===================== OTA: popup pembaruan otomatis ====================
    private fun iniciarOta() {
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        ContextCompat.registerReceiver(this, downloadReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        downloadReceiverRegistered = true

        verificarInstalacaoPendente()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    verificarAtualizacao()
                    delay(OTA_CHECK_INTERVAL_MS)
                }
            }
        }
    }

    /**
     * Unduhan bisa selesai saat launcher sudah ditutup; tanpa ini pembaruan tidak
     * pernah terpasang karena receiver hanya hidup selama proses berjalan.
     */
    private fun verificarInstalacaoPendente() {
        val apkVersion = OtaInstaller.downloadedApkVersion(this) ?: return
        if (!isNewerVersion(apkVersion, BuildConfig.VERSION_NAME)) {
            OtaInstaller.clearDownload(this)
            return
        }
        instalarAtualizacao()
    }

    private suspend fun verificarAtualizacao() {
        // Aktivitas bisa START berkali-kali; batasi panggilan API agar tidak kena rate limit.
        val now = System.currentTimeMillis()
        if (now - lastOtaCheckAt < OTA_MIN_RECHECK_MS) return
        lastOtaCheckAt = now

        val release = otaUpdateManager.fetchLatest() ?: return
        if (!isNewerVersion(release.version, BuildConfig.VERSION_NAME)) return
        if (settingsPreferences.skippedUpdateVersion() == release.version) return
        mostrarDialogoAtualizacao(release)
    }

    private fun mostrarDialogoAtualizacao(release: OtaRelease) {
        if (isFinishing || isDestroyed) return
        if (updateDialog?.isShowing == true) return
        val notas = release.notes.ifBlank { getString(R.string.ota_notes_fallback) }
        updateDialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.ota_title, release.version))
            .setMessage(notas.take(OTA_NOTES_LIMIT))
            .setPositiveButton(R.string.ota_update_now) { _, _ -> baixarAtualizacao(release) }
            .setNegativeButton(R.string.ota_later) { _, _ ->
                lifecycleScope.launch { settingsPreferences.saveSkippedUpdate(release.version) }
            }
            .show()
    }

    private fun baixarAtualizacao(release: OtaRelease) {
        try {
            pendingDownloadId = OtaInstaller.enqueueDownload(this, release.apkUrl)
            Toast.makeText(this, R.string.ota_downloading, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, R.string.ota_download_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun instalarAtualizacao() {
        val apk = OtaInstaller.downloadedApk(this)
        if (apk == null || apk.length() == 0L) {
            Toast.makeText(this, R.string.ota_file_missing, Toast.LENGTH_SHORT).show()
            return
        }
        if (!OtaInstaller.canInstallPackages(this)) {
            Toast.makeText(this, R.string.ota_allow_install, Toast.LENGTH_LONG).show()
            try {
                startActivity(OtaInstaller.unknownSourcesSettingsIntent(this))
            } catch (e: Exception) {
                abrirConfiguracaoSegura(Settings.ACTION_SECURITY_SETTINGS)
            }
            return
        }
        try {
            OtaInstaller.install(this, apk)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.ota_install_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun abrirConfiguracaoSegura(action: String, fallbackAction: String = Settings.ACTION_SETTINGS) {
        try {
            startActivity(Intent(action))
        } catch (e: Exception) {
            try {
                // Jika gagal, arahkan ke pengaturan umum TV
                startActivity(Intent(fallbackAction))
            } catch (ex: Exception) {
                Toast.makeText(this, "Menu pengaturan tidak ditemukan.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun configurarCliques() {
        // Sekarang tombol-tombol memakai fungsi aman anti-crash
        binding.btnWifi.setOnClickListener { abrirConfiguracaoSegura(Settings.ACTION_WIFI_SETTINGS) }
        binding.btnBluetooth.setOnClickListener { abrirConfiguracaoSegura(Settings.ACTION_BLUETOOTH_SETTINGS) }
        binding.btnCast.setOnClickListener { abrirConfiguracaoSegura(Settings.ACTION_DISPLAY_SETTINGS) } // Pengaturan Tampilan biasanya mencakup transmisi di TV Box

        binding.cardBanner.setOnClickListener { abrirSeletorDeImagem() }

        binding.cardApp1.setOnClickListener { abrirApp(pkgSlot1) }
        binding.cardApp1.setOnLongClickListener { mostrarSeletor(1); true }

        binding.cardApp2.setOnClickListener { abrirApp(pkgSlot2) }
        binding.cardApp2.setOnLongClickListener { mostrarSeletor(2); true }

        binding.cardApp3.setOnClickListener { abrirApp(pkgSlot3) }
        binding.cardApp3.setOnLongClickListener { mostrarSeletor(3); true }

        binding.cardSettings.setOnClickListener { abrirConfiguracaoSegura(Settings.ACTION_SETTINGS) }
        binding.cardStore.setOnClickListener { abrirApp("com.android.vending") }
        binding.cardInfo.setOnClickListener { mostrarSobre() }
    }

    private fun mostrarSobre() {
        val view = layoutInflater.inflate(R.layout.dialog_about, null)
        view.findViewById<TextView>(R.id.aboutSubtitle).text =
            getString(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

        view.findViewById<View>(R.id.itemAbout).setOnClickListener {
            mostrarTexto(getString(R.string.about_app_title), lerTexto(R.raw.tentang))
        }
        view.findViewById<View>(R.id.itemPrivacy).setOnClickListener {
            mostrarTexto(getString(R.string.about_privacy_title), lerTexto(R.raw.kebijakan_privasi))
        }
        view.findViewById<View>(R.id.itemDisclaimer).setOnClickListener {
            mostrarTexto(getString(R.string.about_disclaimer_title), lerTexto(R.raw.disclaimer))
        }
        view.findViewById<View>(R.id.itemContact).setOnClickListener { contatarSuporte() }
        view.findViewById<View>(R.id.itemRating).setOnClickListener { avaliarNoPlayStore() }
        view.findViewById<View>(R.id.itemBuild).setOnClickListener { mostrarVersaoBuild() }

        AlertDialog.Builder(this)
            .setView(view)
            .setNegativeButton(R.string.about_close, null)
            .show()
    }

    private fun lerTexto(@RawRes rawId: Int): String =
        resources.openRawResource(rawId).bufferedReader().use { it.readText().trim() }

    private fun mostrarTexto(titulo: String, corpo: String) {
        val view = layoutInflater.inflate(R.layout.dialog_about_text, null)
        view.findViewById<TextView>(R.id.textBody).text = corpo
        AlertDialog.Builder(this)
            .setTitle(titulo)
            .setView(view)
            .setPositiveButton(R.string.about_close, null)
            .show()
    }

    private fun mostrarVersaoBuild() {
        val corpo = listOf(
            getString(R.string.about_build_package, packageName),
            getString(R.string.about_build_version, BuildConfig.VERSION_NAME),
            getString(R.string.about_build_code, BuildConfig.VERSION_CODE),
            getString(R.string.about_build_min, BuildConfig.MIN_SDK),
            getString(R.string.about_build_target, BuildConfig.TARGET_SDK),
            getString(R.string.about_build_device, Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
        ).joinToString("\n")
        mostrarTexto(getString(R.string.about_build_info_title), corpo)
    }

    /** Alamat email tidak pernah ditampilkan di layar, hanya dipakai untuk membuka aplikasi email. */
    private fun contatarSuporte() {
        val intent = Intent(Intent.ACTION_SENDTO, "mailto:$SUPPORT_EMAIL".toUri()).apply {
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.contact_subject))
            putExtra(Intent.EXTRA_TEXT, getString(R.string.contact_body, BuildConfig.VERSION_NAME))
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // getSystemService(Class) baru ada di API 23, sedangkan minSdk 21.
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("email", SUPPORT_EMAIL))
            Toast.makeText(this, R.string.contact_copied, Toast.LENGTH_LONG).show()
        }
    }

    private fun avaliarNoPlayStore() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()))
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        "https://play.google.com/store/apps/details?id=$packageName".toUri()
                    )
                )
            } catch (ex: ActivityNotFoundException) {
                Toast.makeText(this, R.string.rating_unavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun mostrarSeletor(slot: Int) {
        mostrarSeletorDeApps("Pilih Aplikasi untuk Kartu $slot") { novoPacote ->
            lifecycleScope.launch { settingsPreferences.saveShortcut(slot, novoPacote) }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {

            if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                val focusedView = currentFocus
                if (focusedView == binding.cardApp1 ||
                    focusedView == binding.cardApp2 ||
                    focusedView == binding.cardApp3 ||
                    focusedView == binding.cardSettings ||
                    focusedView == binding.cardStore ||
                    focusedView == binding.cardInfo) {

                    scrollToAppGrid()

                    return true
                }
            }

            else if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                val focusedView = currentFocus
                if (focusedView != null && focusedView.parent == binding.appsGridView) {
                    val pos = binding.appsGridView.getPositionForView(focusedView)
                    if (pos in 0..4) {
                        binding.mainScrollView.smoothScrollTo(0, 0)
                        binding.cardApp1.requestFocus()
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    // Offset scroll memakai posisi view, bukan angka piksel tetap, agar tetap
    // tepat di semua kepadatan layar TV.
    private fun scrollToAppGrid() {
        binding.mainScrollView.smoothScrollTo(0, binding.appsScreen.top)
        binding.appsGridView.postDelayed({
            if (currentFocus?.parent !== binding.appsGridView) {
                binding.appsGridView.getChildAt(0)?.requestFocus()
            }
        }, 50)
    }

    private fun isFocusInAppGrid(): Boolean {
        var view: View? = currentFocus
        while (view != null) {
            if (view.parent === binding.appsGridView) return true
            view = view.parent as? View
        }
        return false
    }

    private fun abrirSeletorDeImagem() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            pickBannerImageLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Tidak ada aplikasi galeri di perangkat ini.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun safeSetImageUri(imageView: ImageView, uri: Uri) {
        try {
            imageView.setImageURI(uri)
        } catch (e: Throwable) {
            e.printStackTrace()
            imageView.setImageResource(R.drawable.bg_wallpaper)
        }
    }

    private fun carregarGradeDeApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, 0).sortedBy { it.loadLabel(pm).toString() }

        val appList = resolveInfos.map { resolveInfo ->
            AppItem(
                label = resolveInfo.loadLabel(pm).toString(),
                packageName = resolveInfo.activityInfo.packageName,
                icon = resolveInfo.loadIcon(pm)
            )
        }
        binding.appsGridView.adapter = AppAdapter(appList)
    }

    data class AppItem(val label: String, val packageName: String, val icon: Drawable)

    inner class AppAdapter(private val apps: List<AppItem>) : BaseAdapter() {
        private val inflater = LayoutInflater.from(this@MainActivity)
        override fun getCount(): Int = apps.size
        override fun getItem(position: Int): Any = apps[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: inflater.inflate(R.layout.item_app, parent, false)
            val app = apps[position]

            val imgIcon = view.findViewById<ImageView>(R.id.imgAppIcon)
            val txtName = view.findViewById<TextView>(R.id.txtAppName)

            imgIcon.setImageDrawable(app.icon)
            imgIcon.contentDescription = app.label
            txtName.text = app.label

            view.setupTVFocusAnimation()

            view.setOnClickListener {
                abrirApp(app.packageName)
            }

            // 3. MENU OPSI: Tahan tombol OK untuk menghapus
            view.setOnLongClickListener {
                val opcoes = arrayOf("Buka aplikasi", "Hapus")
                AlertDialog.Builder(this@MainActivity)
                    .setTitle(app.label)
                    .setItems(opcoes) { _, which ->
                        if (which == 0) {
                            abrirApp(app.packageName)
                        } else if (which == 1) {
                            try {
                                val uri = Uri.fromParts("package", app.packageName, null)
                                startActivity(Intent(Intent.ACTION_DELETE, uri))
                            } catch (e: Exception) {
                                Toast.makeText(
                                    this@MainActivity,
                                    "Pengelola aplikasi tidak tersedia.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    .show()
                true
            }

            return view
        }
    }

    private fun mostrarSeletorDeApps(titulo: String, onAppSelected: (String) -> Unit) {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, 0).sortedBy { it.loadLabel(pm).toString() }

        val nomesApps = resolveInfos.map { it.loadLabel(pm).toString() }.toTypedArray()
        val pacotesApps = resolveInfos.map { it.activityInfo.packageName }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle(titulo)
            .setItems(nomesApps) { _, which -> onAppSelected(pacotesApps[which]) }
            .show()
    }

    private fun abrirApp(packageName: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            Toast.makeText(this, "Aplikasi tidak terpasang di TV ini.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Tidak dapat membuka aplikasi.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun atualizarVisualCard(packageName: String, imageView: ImageView) {
        try {
            val icon = packageManager.getApplicationIcon(packageName)
            imageView.setImageDrawable(icon)
        } catch (e: Exception) {
            imageView.setImageResource(R.drawable.ic_launcher_foreground)
        }
    }

    private companion object {
        const val OTA_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
        const val OTA_MIN_RECHECK_MS = 60 * 60 * 1000L
        const val OTA_NOTES_LIMIT = 600
        const val SUPPORT_EMAIL = "altomediaindonesia@gmail.com"
    }
}

fun View.setupTVFocusAnimation() {
    this.isFocusable = true

    this.setOnFocusChangeListener { view, hasFocus ->
        if (hasFocus) {
            view.animate().scaleX(1.08f).scaleY(1.08f).translationZ(20f).setDuration(150).withLayer().start()
            view.setBackgroundResource(R.drawable.bg_card_focused)
        } else {
            view.animate().scaleX(1.0f).scaleY(1.0f).translationZ(0f).setDuration(150).withLayer().start()
            view.setBackgroundResource(R.drawable.bg_card_normal)
        }
    }
}