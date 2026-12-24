package com.somu.reelcounter

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract as Docs
import org.json.JSONObject
import java.util.concurrent.Executors

// Mirrors all app data into the folder the user picked
object Folder {
    private val worker = Executors.newSingleThreadExecutor()
    private fun prefs(c: Context) = c.getSharedPreferences("folder", Context.MODE_PRIVATE)
    fun chosen(c: Context) = prefs(c).getString("tree", null)?.let { Uri.parse(it) }
    fun choose(c: Context, tree: Uri) = prefs(c).edit().putString("tree", tree.toString()).apply()

    private fun children(c: Context, tree: Uri, parent: String): Map<String, String> {
        val found = mutableMapOf<String, String>()
        val columns = arrayOf(Docs.Document.COLUMN_DISPLAY_NAME, Docs.Document.COLUMN_DOCUMENT_ID)
        c.contentResolver.query(Docs.buildChildDocumentsUriUsingTree(tree, parent), columns, null, null, null)
            ?.use { while (it.moveToNext()) found[it.getString(0)] = it.getString(1) }
        return found
    }

    private fun child(c: Context, tree: Uri, parent: String, name: String, mime: String): String {
        children(c, tree, parent)[name]?.let { return it }
        val dir = Docs.buildDocumentUriUsingTree(tree, parent)
        return Docs.getDocumentId(Docs.createDocument(c.contentResolver, dir, mime, name)!!)
    }

    private fun put(c: Context, tree: Uri, dir: String, name: String, text: String) {
        val sub = child(c, tree, Docs.getTreeDocumentId(tree), dir, Docs.Document.MIME_TYPE_DIR)
        val id = child(c, tree, sub, name, "application/octet-stream")
        c.contentResolver.openOutputStream(Docs.buildDocumentUriUsingTree(tree, id), "wt")!!
            .use { it.write(text.toByteArray()) }
    }

    fun existingBackup(c: Context, tree: Uri): Uri? {
        val data = children(c, tree, Docs.getTreeDocumentId(tree))["data"] ?: return null
        val file = children(c, tree, data)["backup.json"] ?: return null
        return Docs.buildDocumentUriUsingTree(tree, file)
    }

    fun sync(context: Context) {
        val c = context.applicationContext
        val tree = chosen(c) ?: return
        worker.execute {
            try {
                val reels = c.getSharedPreferences("reels", Context.MODE_PRIVATE)
                val saved = c.getSharedPreferences("saved", Context.MODE_PRIVATE)
                val all = JSONObject().put("reels", JSONObject(reels.all)).put("saved", JSONObject(saved.all))
                put(c, tree, "data", "backup.json", all.toString())
                put(c, tree, "settings", "templates.json", reels.getString("templates", "{}")!!)
                val days = reels.all.keys.filter { it.startsWith("count_") }.map { it.removePrefix("count_") }.sorted()
                put(c, tree, "history", "daily.csv", "date,reels,watch_minutes\n" + days.joinToString("\n") {
                    "$it,${reels.getInt("count_" + it, 0)},${reels.getInt("sec_" + it, 0) / 60}"
                })
                val lists = JSONObject(saved.getString("all", "{}")!!)
                val meta = JSONObject(saved.getString("meta", "{}")!!)
                lists.keys().forEach { n ->
                    val a = lists.getJSONArray(n)
                    val lines = List(a.length()) { i ->
                        val url = a.getString(i)
                        val m = meta.optJSONObject(url)
                        listOf(m?.optString("title") ?: "", url, m?.optString("note") ?: "")
                            .filter { it.isNotEmpty() }.joinToString("  |  ")
                    }
                    put(c, tree, "collections", n.replace(Regex("[^\\p{L}\\p{M}\\p{N} _-]"), "_") + ".txt", lines.joinToString("\n"))
                }
            } catch (e: Exception) {
                android.util.Log.w("ReelCounter", "Folder save failed", e)
            }
        }
    }
}
