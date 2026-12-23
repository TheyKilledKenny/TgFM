package it.tgfm.data

import it.tgfm.R
import it.tgfm.Words

import android.content.Context
import android.util.AtomicFile
import it.tgfm.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class Storage(private val context: Context) {
 val folder = WorkFolder(context)
 val root: File get() = folder.root
 val temporary get() = folder.temporary
 private val reservations = mutableMapOf<String, String>()
 private val index = AtomicFile(File(context.filesDir, "external-download-index.json"))
 private fun read(file: AtomicFile) = if (file.baseFile.exists()) JSONArray(String(file.readFully(), Charsets.UTF_8)) else JSONArray()
 private fun write(file: AtomicFile, array: JSONArray) {
  val out = file.startWrite()
  try { out.write(array.toString().toByteArray()); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out); throw e }
 }
 @Synchronized fun list(directory: File = root): List<Downloaded> {
  val entries = read(index)
  val metadata = (0 until entries.length()).map { entries.getJSONObject(it) }.associateBy { it.getString("path") }
  return directory.listFiles().orEmpty().filter { it.isFile && !it.name.startsWith(".") && folder.isPublicFile(it) }.sortedBy { it.name }.map { f ->
   val j = metadata[f.absolutePath]
   Downloaded(f.absolutePath, j?.optString("name") ?: f.name, j?.optString("mime") ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()).orEmpty(), f.length(), j?.optString("key").orEmpty(),
    j?.takeIf { !it.isNull("coverFor") }?.getString("coverFor"), j?.optString("miniature").orEmpty())
  }
 }
 private fun persist(files: List<Downloaded>, directory: File) {
  val old = read(index)
  val otherFolders = (0 until old.length()).map { old.getJSONObject(it) }.filter { File(it.getString("path")).parentFile?.canonicalFile != directory.canonicalFile }
  val current = files.filter { it.sourceKey.isNotBlank() || it.coverFor != null }.map { JSONObject().put("path", it.path).put("name", it.originalName).put("mime", it.mime).put("key", it.sourceKey).put("coverFor", it.coverFor).put("miniature", it.miniature) }
  write(index, JSONArray(otherFolders + current))
 }
 @Synchronized fun clearTemporary() {
  folder.requireReady()
  temporary.listFiles()?.forEach(::deleteTree) ?: error(Words.get(R.string.folder_unavailable))
  persist(emptyList(), temporary)
 }
 @Synchronized fun prepareDownloads() {
  folder.requireReady()
  reservations.clear()
 }
 @Synchronized fun beginArchiveDownload(a: Attachment, localName: String): DownloadTarget {
  val target = File(temporary, localName)
  check(target.canonicalFile.parentFile == temporary.canonicalFile && !target.exists() && target.path !in reservations.values) { Words.get(R.string.name_already_in_use_choose_another_name) }
  reservations[a.key] = target.absolutePath
  return DownloadTarget(a, target.absolutePath)
 }
 @Synchronized fun beginDownload(a: Attachment): DownloadTarget {
  val name = FileNames.unique(a.name) { File(temporary, it).let { f -> f.exists() || f.path in reservations.values } }
  return beginArchiveDownload(a, name)
 }
 @Synchronized fun keep(file: Downloaded, requestedName: String? = null): Downloaded {
  val source = File(file.path)
  check(folder.isPublicFile(source)) { Words.get(R.string.file_unavailable, file.originalName) }
  if (source.parentFile == root) return file
  val name = requestedName ?: FileNames.unique(source.name) { File(root, it).exists() }
  val target = File(root, name)
  check(!target.exists()) { Words.get(R.string.name_already_in_use_choose_another_name) }
  java.nio.file.Files.move(source.toPath(), target.toPath())
  val saved = file.copy(path = target.path)
  persist(list().filterNot { it.path == saved.path } + saved, root)
  persist(list(temporary), temporary)
  return saved
 }
 @Synchronized fun keepCover(file: Downloaded, owner: String, extracted: Boolean, miniature: String): Downloaded {
  val source = File(file.path)
  check(folder.isPublicFile(source)) { Words.get(R.string.file_unavailable, file.name) }
  val extension = FileNames.safe(file.originalName).substringAfterLast('.', "").ifBlank {
   android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(file.mime) ?: "bin"
  }
  val stem = owner + ".cover"
  val association = if (extracted) "" else owner
  val saved = list()
  saved.firstOrNull { it.sourceKey.isNotBlank() && it.sourceKey == file.sourceKey && it.size == file.size &&
   it.coverFor == association && (!extracted || it.name == "$stem.$extension" || it.name.startsWith("$stem (")) }?.let { return it }
  val name = FileNames.unique("$stem.$extension") { File(root, it).exists() }
  val target = File(root, name)
  if (source.parentFile == root && file.coverFor != null) {
   val partial = File.createTempFile(".cover-", ".part", folder.cache)
   try { source.copyTo(partial, overwrite = true); java.nio.file.Files.move(partial.toPath(), target.toPath()) }
   finally { partial.delete() }
  } else java.nio.file.Files.move(source.toPath(), target.toPath())
  val result = file.copy(path = target.path, coverFor = association, miniature = miniature)
  persist(list().filterNot { it.path == result.path } + result, root)
  persist(list(temporary), temporary)
  return result
 }
 @Synchronized fun finishDownload(source: File, target: DownloadTarget): Downloaded {
  check(source.canonicalPath.startsWith(File(folder.cache, "tdlib").canonicalPath + File.separator)) { Words.get(R.string.unexpected_tdlib_path) }
  check(source.isFile) { Words.get(R.string.downloaded_file_unavailable) }
  check(reservations[target.attachment.key] == target.path) { Words.get(R.string.invalid_download_destination) }
  val destination = File(target.path)
  check(!destination.exists()) { Words.get(R.string.the_destination_already_exists) }
  // Native TDLib content is renamed on the same filesystem: no extra copy or backup.
  java.nio.file.Files.move(source.toPath(), destination.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE)
  val a = target.attachment
  val file = Downloaded(destination.absolutePath, a.name, a.mime, destination.length(), a.key)
  persist(list(temporary).filterNot { it.path == file.path } + file, temporary)
  return file
 }
 @Synchronized fun delete(files: List<Downloaded>) {
  files.forEach { file ->
   val f = File(file.path)
   check(folder.isPublicFile(f)) { Words.get(R.string.file_outside_the_working_folder) }
   check(!f.exists() || f.delete()) { Words.get(R.string.could_not_delete, file.originalName) }
  }
  persist(list(), root)
  persist(list(temporary), temporary)
 }
 @Synchronized fun existing(a: Attachment): Downloaded? = (list() + list(temporary)).firstOrNull { a.matchesSource(it.sourceKey) && (a.size <= 0 || it.size == a.size) }
 fun clearCache() { deleteTree(folder.cache); folder.requireReady() }
 private fun deleteTree(file: File) {
  if (!file.exists()) return
  java.nio.file.Files.walk(file.toPath()).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach { java.nio.file.Files.delete(it) } }
 }
}

data class DownloadTarget(val attachment: Attachment, val path: String)
