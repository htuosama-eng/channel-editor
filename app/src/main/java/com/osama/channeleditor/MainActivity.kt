package com.osama.channeleditor

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.osama.channeleditor.databinding.ActivityMainBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val adapter = ChannelAdapter()

    private var originalLines: List<String> = emptyList()
    private var originalBytes: ByteArray? = null
    private var binTvCount: Int = 0
    private var binRadioCount: Int = 0
    private var format: FileFormat = FileFormat.UNKNOWN
    private var allChannels: List<Channel> = emptyList()
    private var removedNames: List<String> = emptyList()
    private var processed = false
    private var fileDisplayName: String = ""
    private var lastAutoSavedPath: String = ""

    private val openFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) loadFile(uri)
        }

    private val saveTextLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            if (uri != null) saveTo(uri)
        }

    private val saveBinLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) saveTo(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.rvChannels.layoutManager = LinearLayoutManager(this)
        binding.rvChannels.adapter = adapter

        binding.btnOpen.setOnClickListener {
            openFileLauncher.launch(arrayOf("*/*"))
        }
        binding.btnProcess.setOnClickListener { process() }
        binding.btnSave.setOnClickListener {
            if (format == FileFormat.BIN) {
                saveBinLauncher.launch(cleanFileName())
            } else {
                saveTextLauncher.launch(Exporter.defaultFileName(format))
            }
        }
        binding.btnRemoved.setOnClickListener { showRemoved() }
        binding.btnHistory.setOnClickListener { showHistory() }

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                refreshList()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.spinnerSat.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                refreshList()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        setSatSpinner(listOf("كل الأقمار"))
    }

    private fun displayNameOf(uri: Uri): String {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else ""
            } ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    /** اسم الملف النظيف: الاسم الأصلي مع _clean قبل الامتداد */
    private fun cleanFileName(): String {
        val base = fileDisplayName.ifEmpty { "channels.bin" }
        val dot = base.lastIndexOf('.')
        return if (dot > 0) base.substring(0, dot) + "_clean" + base.substring(dot)
        else base + "_clean"
    }

    private fun loadFile(uri: Uri) {
        fileDisplayName = displayNameOf(uri).ifEmpty { "ملف القنوات" }
        binding.tvFileName.text = "جاري قراءة $fileDisplayName ..."
        binding.btnProcess.isEnabled = false
        binding.btnSave.isEnabled = false
        binding.btnRemoved.isEnabled = false
        Thread {
            try {
                val bytes = contentResolver.openInputStream(uri)?.readBytes() ?: ByteArray(0)
                if (BinParser.isBin(bytes)) {
                    val bin = BinParser.parse(bytes)
                    if (bin == null) {
                        runOnUiThread {
                            binding.tvFileName.text = "ملف bin غير صالح"
                            Toast.makeText(
                                this,
                                "هذا الملف ليس ملف قنوات Sunplus صالحاً",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        return@Thread
                    }
                    runOnUiThread {
                        originalBytes = bytes
                        originalLines = emptyList()
                        binTvCount = bin.tvCount
                        binRadioCount = bin.radioCount
                        format = FileFormat.BIN
                        allChannels = bin.channels
                        processed = false
                        removedNames = emptyList()
                        lastAutoSavedPath = ""
                        val tv = bin.channels.count { !it.binIsRadio }
                        val radio = bin.channels.count { it.binIsRadio }
                        val satsText = if (bin.satellites.isEmpty()) "" else
                            "\nالأقمار: " + bin.satellites.take(8).joinToString("، ") +
                                if (bin.satellites.size > 8) "..." else ""
                        binding.tvFileName.text = "$fileDisplayName • ملف bin (رسيفر Sunplus)"
                        binding.tvStats.text =
                            "تم العثور على $tv قناة تلفزيون و $radio قناة راديو.$satsText\n" +
                                "اضغط «معالجة القنوات» لتعريب الأسماء وحذف الإباحية وتحسين الخط."
                        binding.btnProcess.isEnabled = bin.channels.isNotEmpty()
                        setSatSpinner(listOf("كل الأقمار"))
                        refreshList()
                    }
                    return@Thread
                }
                val lines = bytes.toString(Charsets.UTF_8).lines()
                val (fmt, channels) = Parsers.parse(lines)
                runOnUiThread {
                    originalBytes = null
                    originalLines = lines
                    format = fmt
                    allChannels = channels
                    processed = false
                    removedNames = emptyList()
                    lastAutoSavedPath = ""
                    val fmtName = when (fmt) {
                        FileFormat.LAMEDB -> "lamedb (إنيغما2)"
                        FileFormat.M3U -> "m3u"
                        else -> "نص"
                    }
                    binding.tvFileName.text = "$fileDisplayName • $fmtName"
                    binding.tvStats.text =
                        "تم العثور على ${channels.size} قناة في ${channels.map { it.satellite }.distinct().size} قمر.\nاضغط «معالجة القنوات» لتعريب الأسماء وحذف الإباحية وتحسين الخط."
                    binding.btnProcess.isEnabled = channels.isNotEmpty()
                    setSatSpinner(listOf("كل الأقمار") + channels.map { it.satellite }.distinct().sorted())
                    refreshList()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.tvFileName.text = "تعذّر قراءة الملف"
                    Toast.makeText(this, "خطأ في قراءة الملف: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun process() {
        val doArabize = binding.cbArabize.isChecked
        val doAdult = binding.cbAdult.isChecked
        val doClean = binding.cbClean.isChecked
        val doAlef = binding.cbAlef.isChecked
        binding.btnProcess.isEnabled = false
        binding.tvStats.text = "جاري معالجة القنوات..."
        Thread {
            var arabized = 0
            val removed = mutableListOf<String>()
            val renames = mutableListOf<Pair<String, String>>()
            for (ch in allChannels) {
                if (doAdult && AdultFilter.isAdult(ch.originalName)) {
                    ch.removed = true
                    ch.cleanName = ch.originalName
                    removed.add(ch.originalName)
                    continue
                }
                ch.removed = false
                var name = ch.originalName
                var wasArabized = false
                if (doArabize) {
                    val (a, arb, _) = Arabizer.arabize(name)
                    name = a
                    wasArabized = arb
                }
                name = Arabizer.cleanForReceiver(name, doClean, doAlef)
                ch.cleanName = name
                ch.arabized = wasArabized
                if (wasArabized) {
                    arabized++
                    if (renames.size < 50) renames.add(ch.originalName to name)
                }
            }
            val kept = allChannels.count { !it.removed }
            val sats = allChannels.filter { !it.removed }.map { it.satellite }.distinct().size
            // حفظ تلقائي: نسخة من الملف النظيف + سجل العملية
            val autoPath = autoSave()
            lastAutoSavedPath = autoPath
            val fmtName = when (format) {
                FileFormat.BIN -> "bin"
                FileFormat.LAMEDB -> "lamedb"
                FileFormat.M3U -> "m3u"
                else -> "نص"
            }
            HistoryStore.add(
                this,
                HistoryRecord(
                    timeMillis = System.currentTimeMillis(),
                    fileName = fileDisplayName,
                    format = fmtName,
                    total = allChannels.size,
                    kept = kept,
                    arabized = arabized,
                    removed = removed.size,
                    removedNames = removed.toList(),
                    renames = renames.toList(),
                    autoSavedPath = autoPath
                )
            )
            runOnUiThread {
                processed = true
                removedNames = removed
                binding.tvStats.text =
                    "النتيجة:\n" +
                    "• إجمالي القنوات: ${allChannels.size}\n" +
                    "• القنوات بعد التنظيف: $kept (في $sats قمر)\n" +
                    "• تم تعريب: $arabized قناة\n" +
                    "• تم حذف (إباحية): ${removed.size} قناة" +
                    if (autoPath.isNotEmpty()) "\n• حُفظت نسخة تلقائياً في: $autoPath" else ""
                binding.btnProcess.isEnabled = true
                binding.btnSave.isEnabled = kept > 0
                binding.btnRemoved.isEnabled = removed.isNotEmpty()
                refreshList()
                Toast.makeText(
                    this,
                    "تمت المعالجة: $kept قناة، وحُذفت ${removed.size} قناة" +
                        if (autoPath.isNotEmpty()) " — وحُفظت نسخة تلقائياً" else "",
                    Toast.LENGTH_LONG
                ).show()
            }
        }.start()
    }

    /**
     * الحفظ التلقائي للملف النظيف في مجلد التنزيلات/ChannelEditor
     * (يعمل دون إذن على أندرويد 10 فأحدث؛ وبديله مجلد التطبيق).
     * يعيد المسار المعروض للمستخدم أو "" عند الفشل.
     */
    private fun autoSave(): String {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val base = fileDisplayName.ifEmpty { "channels" }
            val dot = base.lastIndexOf('.')
            val ext = if (dot > 0) base.substring(dot) else when (format) {
                FileFormat.BIN -> ".bin"
                FileFormat.LAMEDB -> ".lamedb"
                FileFormat.M3U -> ".m3u"
                else -> ".txt"
            }
            val stem = if (dot > 0) base.substring(0, dot) else base
            val fileName = "${stem}_clean_$stamp$ext"
            val bytes: ByteArray = if (format == FileFormat.BIN && originalBytes != null) {
                Exporter.exportBin(originalBytes!!, allChannels, binTvCount, binRadioCount)
            } else {
                Exporter.export(format, originalLines, allChannels)
                    .joinToString("\n").toByteArray(Charsets.UTF_8)
            }
            val mime = if (format == FileFormat.BIN) "application/octet-stream" else "text/plain"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "Download/ChannelEditor")
                }
                val uri = contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
                ) ?: return ""
                contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                "التنزيلات/ChannelEditor/$fileName"
            } else {
                val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: return ""
                val f = File(dir, fileName)
                f.writeBytes(bytes)
                f.absolutePath
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun refreshList() {
        val query = binding.etSearch.text?.toString()?.trim() ?: ""
        val sat = (binding.spinnerSat.selectedItem as? String) ?: "كل الأقمار"
        val list = allChannels.filter { !it.removed }
            .filter { sat == "كل الأقمار" || it.satellite == sat }
            .filter {
                query.isEmpty() ||
                    it.cleanName.contains(query) ||
                    it.originalName.contains(query, ignoreCase = true)
            }
        adapter.submitList(list)
    }

    private fun setSatSpinner(items: List<String>) {
        val a = ArrayAdapter(this, android.R.layout.simple_spinner_item, items)
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerSat.adapter = a
    }

    private fun showRemoved() {
        if (removedNames.isEmpty()) return
        val text = removedNames.take(200).joinToString("\n") { "• $it" } +
            if (removedNames.size > 200) "\n... و ${removedNames.size - 200} قناة أخرى" else ""
        AlertDialog.Builder(this)
            .setTitle("القنوات المحذوفة (${removedNames.size})")
            .setMessage(text)
            .setPositiveButton("حسناً", null)
            .show()
    }

    /** سجل العمليات: قائمة بكل ما عمله التطبيق، مع التفاصيل عند الضغط */
    private fun showHistory() {
        val records = HistoryStore.load(this)
        if (records.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("سجل العمليات")
                .setMessage("لا توجد عمليات محفوظة بعد.\nسيظهر هنا كل ملف تعالجه: التاريخ، وعدد القنوات، والمعرّبة، والمحذوفة، ومسار النسخة المحفوظة تلقائياً.")
                .setPositiveButton("حسناً", null)
                .show()
            return
        }
        val items = records.map {
            "${it.dateText()} • ${it.fileName}\n${it.total} قناة • عُرّبت ${it.arabized} • حُذفت ${it.removed} • بقيت ${it.kept}"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("سجل العمليات (${records.size})")
            .setItems(items) { _, which -> showHistoryDetail(records[which]) }
            .setNegativeButton("مسح السجل") { _, _ ->
                HistoryStore.clear(this)
                Toast.makeText(this, "تم مسح سجل العمليات", Toast.LENGTH_SHORT).show()
            }
            .setPositiveButton("إغلاق", null)
            .show()
    }

    private fun showHistoryDetail(rec: HistoryRecord) {
        val sb = StringBuilder()
        sb.append("الملف: ${rec.fileName}\n")
        sb.append("الصيغة: ${rec.format}\n")
        sb.append("التاريخ: ${rec.dateText()}\n")
        sb.append("إجمالي القنوات: ${rec.total}\n")
        sb.append("بقيت بعد التنظيف: ${rec.kept}\n")
        sb.append("تم تعريب: ${rec.arabized}\n")
        sb.append("تم حذف: ${rec.removed}\n")
        if (rec.autoSavedPath.isNotEmpty()) sb.append("النسخة المحفوظة: ${rec.autoSavedPath}\n")
        if (rec.renames.isNotEmpty()) {
            sb.append("\nأمثلة على التعريب:\n")
            for ((from, to) in rec.renames.take(20)) sb.append("• $from ← $to\n")
        }
        if (rec.removedNames.isNotEmpty()) {
            sb.append("\nالقنوات المحذوفة:\n")
            for (n in rec.removedNames.take(100)) sb.append("• $n\n")
            if (rec.removedNames.size > 100) sb.append("... و ${rec.removedNames.size - 100} أخرى\n")
        }
        AlertDialog.Builder(this)
            .setTitle("تفاصيل العملية")
            .setMessage(sb.toString())
            .setPositiveButton("حسناً", null)
            .show()
    }

    private fun saveTo(uri: Uri) {
        Thread {
            try {
                if (format == FileFormat.BIN && originalBytes != null) {
                    val bytes = Exporter.exportBin(originalBytes!!, allChannels, binTvCount, binRadioCount)
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                } else {
                    val outLines = Exporter.export(format, originalLines, allChannels)
                    contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { w ->
                        for (line in outLines) {
                            w.write(line)
                            w.write("\n")
                        }
                    }
                }
                runOnUiThread {
                    Toast.makeText(this, "تم حفظ الملف النظيف بنجاح", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "خطأ في الحفظ: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }
}
