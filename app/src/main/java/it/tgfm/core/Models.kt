package it.tgfm.core

import it.tgfm.R
import it.tgfm.Words

import java.util.UUID

enum class Category(private val labelId: Int) { DOCUMENT(R.string.document), IMAGE(R.string.image), VIDEO(R.string.video), AUDIO(R.string.audio), STICKER(R.string.sticker), ANIMATION(R.string.animation), OTHER(R.string.other);
 val label: String get() = Words.get(labelId)
}
enum class Match(private val labelId: Int) { CERTAIN(R.string.exact_match), POSSIBLE(R.string.possible_match), NONE(R.string.no_match), EXCLUDED(R.string.excluded);
 val label: String get() = Words.get(labelId)
}
data class Attachment(val chatId: Long, val messageId: Long, val fileId: Int, val name: String, val mime: String = "", val size: Long = 0, val date: Long = 0, val caption: String = "", val category: Category = Category.DOCUMENT, val parts: List<Attachment> = emptyList(), val cover: CoverImage? = null, val imagePreview: CoverImage? = null, val remoteUnique: String = "", val cachedSlot: Int? = null) {
 val key: String get() = when {
  remoteUnique.isNotEmpty() -> "$chatId:$messageId:remote:$remoteUnique"
  cachedSlot != null -> "$chatId:$messageId:slot:$cachedSlot"
  else -> "$chatId:$messageId:$fileId"
 }
 fun matchesSource(source: String) = source == key || (fileId > 0 && source == "$chatId:$messageId:$fileId")
 val extension: String get() = name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
}
data class Rule(val id: String = UUID.randomUUID().toString(), val title: String = "", val enabled: Boolean = true, val exclude: Boolean = false, val template: String = "", val contains: String = "", val extensions: Set<String> = emptySet(), val mime: String = "", val category: Category? = null, val channelId: Long? = null)
data class Channel(val id: Long, val title: String, val profile: ChannelProfile = ChannelProfile(), val avatar: CoverImage? = null)
data class ChannelProfile(
 val covers: Boolean = false,
 val initialPeriod: PostPeriodMode = PostPeriodMode.TODAY,
 val archiveContents: Boolean? = null,
 val cacheAttachments: Boolean = false,
 val includeCovers: Boolean = false
) {
 fun useArchiveContents(general: Boolean) = archiveContents ?: general
}
data class Downloaded(val path: String, val originalName: String, val mime: String, val size: Long, val sourceKey: String = "",
 val coverFor: String? = null, val miniature: String = "", val localCover: Downloaded? = null) {
 val name get() = java.io.File(path).name
 val isImage get() = mime.startsWith("image/", true) || name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT) in imageExtensions
 private companion object {
  val imageExtensions = setOf("jpg","jpeg","png","gif","webp","bmp","heic","heif","avif","tiff","tif")
 }
}

/** Resolve once with the same priority for thumbnails, details and full-screen previews. */
data class FilePreview(val image: CoverImage, val localPath: String?)

fun filePreview(local: Downloaded?, attachment: Attachment? = null, showCovers: Boolean = true): FilePreview? {
 val image = attachment?.imagePreview
 val useImage = image != null || local?.isImage == true || local?.coverFor != null
 val source = when {
  useImage -> local
  showCovers -> local?.localCover
  else -> null
 }
 val remote = image ?: attachment?.cover?.takeIf { showCovers && !useImage }
 val preview = remote ?: source?.let { CoverImage(miniature = it.miniature) } ?: return null
 return FilePreview(preview, source?.path)
}

data class LocalDeletion(val files: List<Downloaded>, val coverOnly: Boolean = false) {
 init { require(files.isNotEmpty() && (!coverOnly || (files.size == 1 && files.first().localCover != null))) }
 val covers = files.mapNotNull { it.localCover }.distinctBy { it.path }
 fun targets(includeCovers: Boolean): List<Downloaded> = when {
  coverOnly -> covers
  includeCovers -> (files + covers).distinctBy { it.path }
  else -> files
 }
}

fun localFileRows(files: List<Downloaded>): List<Downloaded> {
 val names = files.mapTo(hashSetOf()) { it.name }
 val covers = mutableMapOf<String, Downloaded>()
 for (image in files) {
  val stem = image.name.substringBeforeLast('.', "")
  val owner = image.coverFor ?: if (image.isImage && stem.endsWith(".cover")) stem.removeSuffix(".cover") else continue
  if (owner in names && owner != image.name && (owner !in covers || covers[owner]?.coverFor == null && image.coverFor != null)) covers[owner] = image
 }
 val hidden = covers.values.mapTo(hashSetOf()) { it.path }
 return files.filterNot { it.path in hidden }.map { it.copy(localCover = covers[it.name]) }
}


data class ChannelConfiguration(val favorites: List<Channel> = emptyList(), val channel: Channel? = null, val rules: List<Rule> = emptyList())
