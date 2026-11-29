package com.osama.channeleditor

import android.net.Uri
import android.os.Bundle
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

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val adapter = ChannelAdapter()

    private var originalLines: List<String> = emptyList()
    private var format: FileFormat = FileFormat.UNKNOWN
    private var allChannels: List<Channel> = emptyList()
    private var removedNames: List<String> = emptyList()
    private var processed = false
    private var fileDisplayName: String = ""

    private val openFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) loadFile(uri)
        }

    private val saveFileLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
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
            saveFileLauncher.launch(Exporter.defaultFileName(format))
        }
        binding.btnRemoved.setOnClickListener { showRemoved() }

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

    private fun loadFile(uri: Uri) {
        fileDisplayName = displayNameOf(uri).ifEmpty { "ملف القنوات" }
        binding.tvFileName.text = "جاري قراءة $fileDisplayName ..."
        binding.btnProcess.isEnabled = false
        binding.btnSave.isEnabled = false
        binding.btnRemoved.isEnabled = false
        Thread {
            try {
                val lines = contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.readLines() ?: emptyList()
                val (fmt, channels) = Parsers.parse(lines)
                runOnUiThread {
                    originalLines = lines
                    format = fmt
                    allChannels = channels
                    processed = false
                    removedNames = emptyList()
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
                if (wasArabized) arabized++
            }
            val kept = allChannels.count { !it.removed }
            val sats = allChannels.filter { !it.removed }.map { it.satellite }.distinct().size
            runOnUiThread {
                processed = true
                removedNames = removed
                binding.tvStats.text =
                    "النتيجة:\n" +
                    "• إجمالي القنوات: ${allChannels.size}\n" +
                    "• القنوات بعد التنظيف: $kept (في $sats قمر)\n" +
                    "• تم تعريب: $arabized قناة\n" +
                    "• تم حذف (إباحية): ${removed.size} قناة"
                binding.btnProcess.isEnabled = true
                binding.btnSave.isEnabled = kept > 0
                binding.btnRemoved.isEnabled = removed.isNotEmpty()
                refreshList()
                Toast.makeText(
                    this,
                    "تمت المعالجة: $kept قناة، وحُذفت ${removed.size} قناة",
                    Toast.LENGTH_LONG
                ).show()
            }
        }.start()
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

    private fun saveTo(uri: Uri) {
        Thread {
            try {
                val outLines = Exporter.export(format, originalLines, allChannels)
                contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { w ->
                    for (line in outLines) {
                        w.write(line)
                        w.write("\n")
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
