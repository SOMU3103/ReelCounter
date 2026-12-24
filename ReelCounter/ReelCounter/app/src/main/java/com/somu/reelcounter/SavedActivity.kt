package com.somu.reelcounter

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// Reel links the user shares to this app, grouped into collections
class SavedActivity : Activity() {
    private var open: String? = null
    private var exporting: String? = null
    private var query = ""
    private fun meta() = JSONObject(prefs.getString("meta", "{}") ?: "{}")
    private fun title(url: String, fallback: String) = meta().optJSONObject(url)?.optString("title")?.ifEmpty { null } ?: fallback
    private fun note(url: String) = meta().optJSONObject(url)?.optString("note") ?: ""
    private val prefs by lazy { getSharedPreferences("saved", MODE_PRIVATE) }
    private fun all() = JSONObject(prefs.getString("all", "{}") ?: "{}")
    private fun write(o: JSONObject) {
        prefs.edit().putString("all", o.toString()).apply()
        Folder.sync(this)
    }
    private fun names() = all().keys().asSequence().toList().sorted()
    private fun links(n: String) = all().optJSONArray(n).let { a ->
        if (a == null) emptyList() else List(a.length()) { a.getString(it) }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        render()
        if (state == null && intent.action == Intent.ACTION_SEND) {
            val url = Regex("https://\\S+").find(intent.getStringExtra(Intent.EXTRA_TEXT) ?: "")?.value
            if (url == null) toast("No link found") else choose(url)
        }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun add(name: String, url: String) {
        write(all().put(name, JSONArray((links(name) + url).distinct())))
        toast("Saved to $name")
        render()
    }

    private fun choose(url: String) {
        val items = names() + "+ New collection"
        AlertDialog.Builder(this).setTitle("Save reel to")
            .setItems(items.toTypedArray()) { _, i ->
                if (i < items.lastIndex) add(items[i], url) else {
                    val input = EditText(this)
                    AlertDialog.Builder(this).setTitle("Collection name").setView(input)
                        .setPositiveButton("Save") { _, _ ->
                            add(input.text.toString().trim().ifEmpty { "My reels" }, url)
                        }.show()
                }
            }.show()
    }

    private fun render() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 40, 40, 80) }
        fun label(t: String, size: Float) = box.addView(TextView(this).apply {
            text = t; textSize = size; setTextColor(-1); setPadding(8, 16, 8, 16)
        })
        fun button(t: String, run: () -> Unit) = box.addView(Button(this).apply {
            text = t; isAllCaps = false; setTextColor(-1); stateListAnimator = null
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF1E1A38.toInt()); cornerRadius = 36f
            }
            setOnClickListener { run() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 20 })
        fun reel(n: String, url: String, fallback: String) {
            button("▶ " + title(url, fallback) + if (note(url).isEmpty()) "" else "\n" + note(url)) {
                AlertDialog.Builder(this).setTitle(title(url, fallback))
                    .setItems(arrayOf("Open reel", "Name and note", "Remove")) { _, i ->
                        when (i) {
                            0 -> try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                catch (e: android.content.ActivityNotFoundException) { toast("Cannot open link") }
                            1 -> edit(url)
                            else -> { write(all().put(n, JSONArray(links(n) - url))); render() }
                        }
                    }.show()
            }
        }
        val name = open
        if (name == null) {
            label("My collections", 26f)
            label("Total collections: ${names().size}\nTotal reels saved: ${names().sumOf { links(it).size }}", 18f)
            val search = EditText(this).apply { hint = "Search names and notes"; setText(query); setTextColor(-1); setHintTextColor(0x99FFFFFF.toInt()) }
            box.addView(search)
            button("Search") { query = search.text.toString().trim(); render() }
            if (query.isNotEmpty()) {
                button("Clear search") { query = ""; render() }
                var found = 0
                names().forEach { n ->
                    links(n).forEachIndexed { i, url ->
                        if (listOf(n, url, title(url, ""), note(url)).any { it.contains(query, true) }) {
                            found++; reel(n, url, "$n reel ${i + 1}")
                        }
                    }
                }
                if (found == 0) label("Nothing found", 16f)
            } else {
                if (names().isEmpty()) label("In Instagram, tap Share on a reel, then choose Reel Counter.", 15f)
                names().forEach { n -> button("$n  •  ${links(n).size} reels") { open = n; render() } }
                button("+ Add copied reel link") { paste() }
                button("Backup and export") { tools() }
            }
        } else {
            label(name, 26f)
            label("Reels saved: ${links(name).size}", 18f)
            button("← All collections") { open = null; render() }
            button("Export this collection (ZIP)") { export(name) }
            links(name).forEachIndexed { i, url -> reel(name, url, "Reel ${i + 1}") }
            button("Delete collection") {
                AlertDialog.Builder(this).setTitle("Delete $name?")
                    .setPositiveButton("Delete") { _, _ -> write(all().apply { remove(name) }); open = null; render() }
                    .setNegativeButton("Cancel", null).show()
            }
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF120F24.toInt()); fitsSystemWindows = true; addView(box)
        })
    }

    private fun paste() {
        val clip = getSystemService(android.content.ClipboardManager::class.java).primaryClip
        val copied = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this).toString() else ""
        val url = Regex("https://(www\\.)?instagram\\.com/\\S+").find(copied)?.value
        if (url == null) toast("Copy a reel link in Instagram first") else choose(url)
    }

    private fun tools() {
        val auto = if (Folder.chosen(this) == null) "Choose auto-save folder" else "Change auto-save folder"
        AlertDialog.Builder(this).setTitle("Backup and export")
            .setItems(arrayOf(auto, "Back up now", "Restore", "Export links (ZIP)")) { _, i ->
                when (i) {
                    0 -> startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 4)
                    1 -> pick(Intent.ACTION_CREATE_DOCUMENT, "application/json", 2)
                    2 -> pick(Intent.ACTION_OPEN_DOCUMENT, "*/*", 3)
                    else -> export(null)
                }
            }.show()
    }

    private fun edit(url: String) {
        val t = EditText(this).apply { hint = "Name"; setText(title(url, "")) }
        val n = EditText(this).apply { hint = "Note"; setText(note(url)) }
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(t); addView(n) }
        AlertDialog.Builder(this).setTitle("Name and note").setView(form)
            .setPositiveButton("Save") { _, _ ->
                val m = meta().put(url, JSONObject().put("title", t.text.toString().trim()).put("note", n.text.toString().trim()))
                prefs.edit().putString("meta", m.toString()).apply(); Folder.sync(this); render()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun pick(action: String, type: String, code: Int) {
        val i = Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType(type)
        if (code == 2) i.putExtra(Intent.EXTRA_TITLE, "reelcounter-backup.json")
        startActivityForResult(i, code)
    }

    private fun backup(uri: Uri) {
        val out = JSONObject()
        listOf("reels", "saved").forEach { out.put(it, JSONObject(getSharedPreferences(it, MODE_PRIVATE).all)) }
        contentResolver.openOutputStream(uri, "wt")!!.use { it.write(out.toString().toByteArray()) }
        toast("Backup saved")
    }

    private fun merge(name: String, urls: List<String>) =
        write(all().put(name, JSONArray((links(name) + urls).distinct())))

    private fun restore(uri: Uri) {
        val bytes = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        if (bytes.size > 1 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            val zip = java.util.zip.ZipInputStream(bytes.inputStream())
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.name.endsWith("/links.txt")) continue
                val name = entry.name.substringBefore("/").replaceFirst(Regex("^\\d+-"), "")
                merge(name, String(zip.readBytes()).lines().filter { it.startsWith("https://") })
            }
        } else {
            val data = JSONObject(String(bytes))
            val settings = data.getJSONObject("reels")
            val saved = data.getJSONObject("saved")
            val edit = getSharedPreferences("reels", MODE_PRIVATE).edit()
            settings.keys().forEach { k ->
                // timers and strict mode are not restored
                if (k != "break" && k != "focus" && !k.startsWith("strict_")) {
                    val v = settings.get(k)
                    if (v is String) edit.putString(k, v) else if (v is Number) edit.putInt(k, v.toInt())
                }
            }
            edit.apply()
            val collections = JSONObject(saved.optString("all", "{}"))
            collections.keys().forEach { n ->
                val a = collections.getJSONArray(n)
                merge(n, List(a.length()) { a.getString(it) })
            }
            val m = meta()
            val old = JSONObject(saved.optString("meta", "{}"))
            old.keys().forEach { m.put(it, old.get(it)) }
            prefs.edit().putString("meta", m.toString()).apply()
        }
        ReelWidget.refresh(this)
        toast("Restored")
        render()
    }

    private fun export(name: String?) {
        exporting = name
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/zip").putExtra(Intent.EXTRA_TITLE, "reel-links.zip"), 1)
    }

    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (result != RESULT_OK) return
        if (request == 4) {
            try {
                contentResolver.takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                // load what is already there first, so it is never overwritten by an empty app
                Folder.existingBackup(this, uri)?.let { restore(it) }
                Folder.choose(this, uri)
                Folder.sync(this)
                render()
            } catch (e: Exception) { toast("Could not use that folder") }
            return
        }
        if (request != 1) {
            try { if (request == 2) backup(uri) else restore(uri) }
            catch (e: Exception) { toast("That file could not be read or saved") }
            return
        }
        val list = exporting?.let { listOf(it) } ?: names()
        try {
            ZipOutputStream(contentResolver.openOutputStream(uri)!!).use { zip ->
                list.forEachIndexed { i, n ->
                    // one folder per collection; the number keeps folder names unique
                    zip.putNextEntry(ZipEntry("${i + 1}-${n.replace(Regex("[/\\\\]"), "_")}/links.txt"))
                    zip.write(links(n).joinToString("\n").toByteArray())
                    zip.closeEntry()
                }
            }
            toast("ZIP saved")
        } catch (e: java.io.IOException) { toast("Could not save ZIP") }
    }
}
