package com.music.saturn.backend

import com.music.bitchord.data.Http
import com.music.bitchord.data.SongInfo
import com.music.bitchord.data.SongInfoRepository
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.model.Song as BcSong
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.model.SongComment
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Fast, cached loader for real YouTube Music Song Info (views, likes, comments count, credits)
 * and live YouTube comments using BitChord's shared OkHttp stack.
 */
object SongDetailsRepository {
    private val infoCache = ConcurrentHashMap<String, SongInfo>()
    private val commentsCache = ConcurrentHashMap<String, List<SongComment>>()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = HttpClient(OkHttp) {
        engine { preconfigured = Http.client }
        install(HttpTimeout) { requestTimeoutMillis = 12_000 }
    }

    suspend fun loadInfo(song: Song): SongInfo? {
        val vid = song.videoId?.takeIf { it.isNotBlank() } ?: return null
        infoCache[vid]?.let { return it }
        val bcSong = BcSong(
            videoId = vid,
            title = song.title,
            artist = song.artistName,
            albumName = song.albumTitle.takeIf { it.isNotBlank() },
            durationText = null,
            thumbnailUrl = song.artworkUrl,
        )
        val loaded = withTimeoutOrNull(10_000) {
            runCatching { SongInfoRepository.load(bcSong) }.getOrNull()
        }
        if (loaded != null && !loaded.failed) {
            infoCache[vid] = loaded
        }
        return loaded
    }

    suspend fun loadComments(videoId: String, forceRefresh: Boolean = false): List<SongComment> {
        if (videoId.isBlank()) return emptyList()
        if (!forceRefresh) commentsCache[videoId]?.let { return it }

        val result = withContext(Dispatchers.IO) {
            withTimeoutOrNull(12_000) {
                runCatching { fetchCommentsInternal(videoId) }.getOrDefault(emptyList())
            }.orEmpty()
        }
        if (result.isNotEmpty()) {
            commentsCache[videoId] = result
        }
        return result
    }

    private suspend fun fetchCommentsInternal(videoId: String): List<SongComment> {
        // Step 1: Call YouTube web /next to locate the comments section continuation token.
        val nextBody = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB")
                    put("clientVersion", "2.20250215.01.00")
                    put("hl", Innertube.currentLanguage)
                    put("gl", Innertube.currentRegion)
                }
            }
            put("videoId", videoId)
        }.toString()

        val nextRaw = client.post("https://www.youtube.com/youtubei/v1/next") {
            contentType(ContentType.Application.Json)
            header("Origin", "https://www.youtube.com")
            header("Referer", "https://www.youtube.com/watch?v=$videoId")
            header("User-Agent", WEB_UA)
            setBody(nextBody)
        }.bodyAsText()

        val nextJson = json.parseToJsonElement(nextRaw)
        val token = findCommentsContinuationToken(nextJson) ?: return emptyList()

        // Step 2: Fetch the actual comments list via continuation token.
        val contBody = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB")
                    put("clientVersion", "2.20250215.01.00")
                    put("hl", Innertube.currentLanguage)
                    put("gl", Innertube.currentRegion)
                }
            }
            put("continuation", token)
        }.toString()

        val contRaw = client.post("https://www.youtube.com/youtubei/v1/next") {
            contentType(ContentType.Application.Json)
            header("Origin", "https://www.youtube.com")
            header("Referer", "https://www.youtube.com/watch?v=$videoId")
            header("User-Agent", WEB_UA)
            setBody(contBody)
        }.bodyAsText()

        val contJson = json.parseToJsonElement(contRaw)
        return parseComments(contJson)
    }

    private fun findCommentsContinuationToken(root: JsonElement): String? {
        // Look inside engagementPanels for comments section first, then fallback to itemSectionRenderer.
        val panels = findObjects(root, "engagementPanelSectionListRenderer")
        for (panel in panels) {
            val id = panel["panelIdentifier"]?.str().orEmpty()
            val target = panel["targetId"]?.str().orEmpty()
            if (id.contains("comment", ignoreCase = true) || target.contains("comment", ignoreCase = true)) {
                val cmd = findObjects(panel, "continuationCommand").firstOrNull()
                cmd?.get("token")?.str()?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        val sections = findObjects(root, "itemSectionRenderer")
        for (sec in sections) {
            val id = sec["sectionIdentifier"]?.str().orEmpty()
            if (id.contains("comment", ignoreCase = true)) {
                val cmd = findObjects(sec, "continuationCommand").firstOrNull()
                cmd?.get("token")?.str()?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return null
    }

    private fun parseComments(root: JsonElement): List<SongComment> {
        val out = ArrayList<SongComment>()
        val seen = HashSet<String>()

        // Modern YouTube entity payloads (commentEntityPayload)
        val entities = findObjects(root, "commentEntityPayload")
        for (entity in entities) {
            val props = entity["properties"]?.obj() ?: continue
            val id = props["commentId"]?.str() ?: continue
            val text = props["content"]?.obj()?.get("content")?.str()?.trim().orEmpty()
            if (text.isBlank() || !seen.add(id)) continue
            val authorObj = entity["author"]?.obj()
            val author = authorObj?.get("displayName")?.str()?.ifBlank { "Listener" } ?: "Listener"
            val avatar = authorObj?.get("avatarThumbnailUrl")?.str()
            val timeAgo = props["publishedTime"]?.str().orEmpty()
            val likes = entity["toolbar"]?.obj()?.get("likeCountNotliked")?.str()
                ?: entity["toolbar"]?.obj()?.get("likeCountA11y")?.str()
                ?: ""
            out += SongComment(
                id = id,
                author = author,
                avatarUrl = avatar,
                text = text,
                likes = likes.trim(),
                timeAgo = timeAgo,
            )
            if (out.size >= 40) return out
        }

        // Classic fallback (commentRenderer)
        val renderers = findObjects(root, "commentRenderer")
        for (r in renderers) {
            val id = r["commentId"]?.str() ?: continue
            val text = r["contentText"]?.runsText()?.trim().orEmpty()
            if (text.isBlank() || !seen.add(id)) continue
            val author = r["authorText"]?.runsText()?.ifBlank { "Listener" } ?: "Listener"
            val avatar = r["authorThumbnail"]?.obj()?.get("thumbnails")?.arr()?.lastOrNull()?.obj()?.get("url")?.str()
            val timeAgo = r["publishedTimeText"]?.runsText().orEmpty()
            val likes = r["voteCount"]?.runsText().orEmpty()
            out += SongComment(
                id = id,
                author = author,
                avatarUrl = avatar,
                text = text,
                likes = likes.trim(),
                timeAgo = timeAgo,
            )
            if (out.size >= 40) break
        }
        return out
    }

    private fun findObjects(element: JsonElement, keyName: String): List<JsonObject> {
        val result = ArrayList<JsonObject>()
        fun walk(node: JsonElement) {
            when (node) {
                is JsonObject -> {
                    val match = node[keyName]
                    if (match is JsonObject) result += match
                    node.values.forEach(::walk)
                }
                is JsonArray -> node.forEach(::walk)
                else -> Unit
            }
        }
        walk(element)
        return result
    }

    private fun JsonElement.obj(): JsonObject? = this as? JsonObject
    private fun JsonElement.arr(): JsonArray? = this as? JsonArray
    private fun JsonElement.str(): String? = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement.runsText(): String {
        val o = this as? JsonObject ?: return ""
        o["simpleText"]?.str()?.let { return it }
        return o["runs"]?.arr()?.joinToString("") { it.obj()?.get("text")?.str().orEmpty() }.orEmpty()
    }

    private const val WEB_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
}
