package com.mediawave.viewer.data

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class GoogleDriveFolderItem(
    val id: String,
    val name: String,
    val modifiedLabel: String? = null,
    val isShared: Boolean = false
)

data class GoogleDriveBreadcrumb(
    val id: String,
    val name: String
)

data class GoogleDriveBrowseResult(
    val folderId: String,
    val folderName: String,
    val subFolders: List<GoogleDriveFolderItem> = emptyList(),
    val supportedMediaCount: Int = 0,
    val totalFileCount: Int = 0,
    val errorMessage: String? = null
)

sealed interface GoogleDriveAuthResult {
    data class Success(val accountLabel: String, val accessToken: String) : GoogleDriveAuthResult
    data class ConsentRequired(val intent: Intent, val accountName: String) : GoogleDriveAuthResult
    data class Error(val message: String) : GoogleDriveAuthResult
}

object GoogleDriveFolderImporter {

    const val ROOT_FOLDER_ID = "root"
    const val SHARED_WITH_ME_ID = "sharedWithMe"
    const val DRIVE_TEXT_SCHEME_PREFIX = "gdrive://text/"
    private const val DRIVE_FOLDER_MIME = "application/vnd.google-apps.folder"
    private const val DRIVE_READONLY_SCOPE = "oauth2:https://www.googleapis.com/auth/drive.readonly"

    private const val PREFS_NAME = "mediawave_gdrive_prefs"
    private const val KEY_ACCOUNT_NAME = "gdrive_account_name"
    private const val KEY_ACCESS_TOKEN = "gdrive_access_token"
    private const val KEY_IS_MANUAL_TOKEN = "gdrive_is_manual_token"
    private const val KEY_API_KEY = "gdrive_api_key"

    private val COLMSG_REGEX = Regex("""^(\d+)_(\d+)_(\d{14})\.([A-Za-z0-9]+)$""")

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "webm", "m4v", "3gp")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus")
    private val TEXT_EXTENSIONS = setOf("txt", "md", "log")

    private val SUPPORTED_EXTENSIONS =
        IMAGE_EXTENSIONS + VIDEO_EXTENSIONS + AUDIO_EXTENSIONS + TEXT_EXTENSIONS

    private val downloadLocks = ConcurrentHashMap<String, Any>()
    private val memoryTextCache = ConcurrentHashMap<String, String>()
    private val textFetchDispatcher = Dispatchers.IO.limitedParallelism(8)
    private val VALID_DRIVE_ID_REGEX = Regex("""^[A-Za-z0-9_-]{1,200}$""")

    private const val MAX_TEXT_BYTES = 2 * 1024 * 1024 // 2 MB
    private const val MAX_THUMBNAIL_BYTES = 10 * 1024 * 1024 // 10 MB
    private const val MAX_JSON_BYTES = 8 * 1024 * 1024 // 8 MB

    fun clearMemoryTextCache() {
        memoryTextCache.clear()
    }

    internal fun escapeDriveQueryLiteral(raw: String): String =
        raw.replace("\\", "\\\\").replace("'", "\\'")

    internal fun sanitizeExtension(rawExt: String?): String {
        val cleaned = rawExt.orEmpty()
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9]"""), "")
            .take(10)
        return cleaned.ifEmpty { "bin" }
    }

    internal fun isAllowedGoogleMediaUrl(urlString: String): Boolean {
        val uri = runCatching { URI(urlString.trim()) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return host == "www.googleapis.com" ||
            host == "drive.google.com" ||
            host == "googleusercontent.com" ||
            host.endsWith(".googleusercontent.com")
    }

    internal fun readBytesBounded(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    fun buildDriveTextUri(fileId: String): String = "$DRIVE_TEXT_SCHEME_PREFIX$fileId"

    fun isDriveTextUri(text: String?): Boolean =
        text != null && text.startsWith(DRIVE_TEXT_SCHEME_PREFIX)

    fun extractDriveTextFileId(textUri: String): String? =
        if (textUri.startsWith(DRIVE_TEXT_SCHEME_PREFIX)) {
            textUri.removePrefix(DRIVE_TEXT_SCHEME_PREFIX).trim().takeIf { it.isNotEmpty() }
        } else {
            null
        }

    fun getCachedDriveTextInMemory(fileId: String): String? = memoryTextCache[fileId]

    fun getCachedDriveTextFromDisk(context: Context, fileId: String): String? {
        memoryTextCache[fileId]?.let { return it }
        val safeFileId = fileId.replace(Regex("""[^A-Za-z0-9_-]"""), "_")
        val cachedFile = File(File(context.applicationContext.cacheDir, "gdrive_text"), "$safeFileId.txt")
        if (cachedFile.isFile && cachedFile.length() > 0L) {
            return runCatching {
                cachedFile.readText(StandardCharsets.UTF_8).trim()
            }.getOrNull()?.also { text ->
                if (text.isNotEmpty()) {
                    memoryTextCache[fileId] = text
                }
            }
        }
        return null
    }

    suspend fun fetchDriveTextAsync(context: Context, fileId: String): String? {
        memoryTextCache[fileId]?.let { return it }
        return withContext(textFetchDispatcher) {
            getCachedDriveTextFromDisk(context, fileId)?.let { return@withContext it }
            readDriveTextOrNull(context, fileId)?.trim()?.also { content ->
                memoryTextCache[fileId] = content
            }
        }
    }

    internal data class DriveEntry(
        val id: String,
        val name: String,
        val mimeType: String,
        val lastModified: Long,
        val sizeBytes: Long,
        val thumbnailLink: String? = null,
        val isShared: Boolean = false
    ) {
        val isDirectory: Boolean
            get() = mimeType == DRIVE_FOLDER_MIME

        val extension: String
            get() = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

        val stem: String
            get() = name.substringBeforeLast('.')
    }

    private data class DriveFolderCandidate(
        val folderId: String,
        val folderName: String,
        val parentTag: String?,
        val files: List<DriveEntry>
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSavedAccountLabel(context: Context): String? {
        val p = prefs(context)
        val account = p.getString(KEY_ACCOUNT_NAME, null)
        val token = getSavedAccessToken(context)
        val apiKey = getSavedApiKey(context)
        return when {
            !account.isNullOrBlank() && token.isNotBlank() -> account
            token.isNotBlank() -> "OAuth 2.0 トークン認証済み"
            apiKey.isNotBlank() -> "APIキー設定済み (公開フォルダー用)"
            else -> null
        }
    }

    fun hasCredentials(context: Context): Boolean {
        return getSavedAccessToken(context).isNotBlank() ||
            getSavedApiKey(context).isNotBlank()
    }

    fun getSavedAccessToken(context: Context): String {
        val p = prefs(context)
        val raw = p.getString(KEY_ACCESS_TOKEN, null) ?: return ""
        val plain = SecureTokenCipher.decrypt(raw)
        // Transparently migrate legacy plaintext tokens to Keystore encryption
        if (plain.isNotEmpty() && !SecureTokenCipher.isEncrypted(raw)) {
            p.edit().putString(KEY_ACCESS_TOKEN, SecureTokenCipher.encrypt(plain)).apply()
        }
        return plain
    }

    fun getSavedApiKey(context: Context): String {
        val p = prefs(context)
        val raw = p.getString(KEY_API_KEY, null) ?: return ""
        val plain = SecureTokenCipher.decrypt(raw)
        if (plain.isNotEmpty() && !SecureTokenCipher.isEncrypted(raw)) {
            p.edit().putString(KEY_API_KEY, SecureTokenCipher.encrypt(plain)).apply()
        }
        return plain
    }

    fun saveManualCredentials(
        context: Context,
        accessToken: String,
        apiKey: String = ""
    ) {
        val trimmedToken = accessToken.trim().removePrefix("Bearer ").trim()
        val trimmedKey = apiKey.trim()
        prefs(context).edit().apply {
            if (trimmedToken.isNotEmpty()) {
                putString(KEY_ACCESS_TOKEN, SecureTokenCipher.encrypt(trimmedToken))
                putBoolean(KEY_IS_MANUAL_TOKEN, true)
                if (prefs(context).getString(KEY_ACCOUNT_NAME, null).isNullOrBlank()) {
                    putString(KEY_ACCOUNT_NAME, "OAuth 2.0 トークン認証")
                }
            } else {
                remove(KEY_ACCESS_TOKEN)
                putBoolean(KEY_IS_MANUAL_TOKEN, false)
            }
            if (trimmedKey.isNotEmpty()) {
                putString(KEY_API_KEY, SecureTokenCipher.encrypt(trimmedKey))
            } else {
                remove(KEY_API_KEY)
            }
        }.apply()
    }

    fun signOut(context: Context) {
        val p = prefs(context)
        val oldToken = getSavedAccessToken(context)
        if (oldToken.isNotBlank()) {
            runCatching {
                AccountManager.get(context).invalidateAuthToken("com.google", oldToken)
            }
        }
        p.edit().clear().apply()
    }

    suspend fun requestDeviceAccountToken(
        context: Context,
        accountName: String
    ): GoogleDriveAuthResult = withContext(Dispatchers.IO) {
        runCatching {
            val am = AccountManager.get(context.applicationContext)
            val account = Account(accountName, "com.google")
            val future = am.getAuthToken(
                account,
                DRIVE_READONLY_SCOPE,
                null,
                false,
                null,
                null
            )
            val bundle = future.result
            val consentIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                bundle.getParcelable(AccountManager.KEY_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                bundle.getParcelable(AccountManager.KEY_INTENT) as? Intent
            }
            if (consentIntent != null) {
                return@withContext GoogleDriveAuthResult.ConsentRequired(
                    intent = consentIntent,
                    accountName = accountName
                )
            }
            val token = bundle.getString(AccountManager.KEY_AUTHTOKEN)
            if (!token.isNullOrBlank()) {
                prefs(context).edit()
                    .putString(KEY_ACCOUNT_NAME, accountName)
                    .putString(KEY_ACCESS_TOKEN, SecureTokenCipher.encrypt(token))
                    .putBoolean(KEY_IS_MANUAL_TOKEN, false)
                    .apply()
                GoogleDriveAuthResult.Success(accountName, token)
            } else {
                GoogleDriveAuthResult.Error("Googleアカウントからアクセストークンを取得できませんでした")
            }
        }.getOrElse { e ->
            GoogleDriveAuthResult.Error(
                "Google認証エラー: ${e.localizedMessage ?: "端末のGoogleアカウント設定またはトークン設定を確認してください"}"
            )
        }
    }

    private fun refreshTokenIfNeeded(context: Context): String? {
        val p = prefs(context)
        val isManual = p.getBoolean(KEY_IS_MANUAL_TOKEN, false)
        val accountName = p.getString(KEY_ACCOUNT_NAME, null)
        val oldToken = getSavedAccessToken(context)
        if (isManual || accountName.isNullOrBlank() || !accountName.contains("@")) {
            return null
        }
        return runCatching {
            val am = AccountManager.get(context.applicationContext)
            if (oldToken.isNotBlank()) {
                am.invalidateAuthToken("com.google", oldToken)
            }
            val account = Account(accountName, "com.google")
            val bundle = am.getAuthToken(
                account,
                DRIVE_READONLY_SCOPE,
                null,
                false,
                null,
                null
            ).result
            val newToken = bundle.getString(AccountManager.KEY_AUTHTOKEN)
            if (!newToken.isNullOrBlank()) {
                p.edit().putString(KEY_ACCESS_TOKEN, SecureTokenCipher.encrypt(newToken)).apply()
            }
            newToken
        }.getOrNull()
    }

    fun extractFolderIdFromInput(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        val foldersMatch = Regex("""/folders/([A-Za-z0-9_-]+)""").find(trimmed)
        if (foldersMatch != null) {
            return foldersMatch.groupValues[1]
        }
        val idParamMatch = Regex("""[?&]id=([A-Za-z0-9_-]+)""").find(trimmed)
        if (idParamMatch != null) {
            return idParamMatch.groupValues[1]
        }
        return trimmed.substringBefore('?').substringBefore('#').trim()
    }

    suspend fun resolveFolderName(
        context: Context,
        folderId: String
    ): String? = withContext(Dispatchers.IO) {
        if (folderId == ROOT_FOLDER_ID) return@withContext "マイドライブ"
        if (folderId == SHARED_WITH_ME_ID) return@withContext "共有アイテム"
        val encodedId = URLEncoder.encode(folderId, "UTF-8")
        val url = "https://www.googleapis.com/drive/v3/files/$encodedId?supportsAllDrives=true&fields=id,name,mimeType"
        val response = executeGetJson(context, url) ?: return@withContext null
        response.optString("name").takeIf { it.isNotBlank() }
    }

    suspend fun browseFolder(
        context: Context,
        folderId: String,
        folderName: String
    ): GoogleDriveBrowseResult = withContext(Dispatchers.IO) {
        if (!hasCredentials(context)) {
            return@withContext GoogleDriveBrowseResult(
                folderId = folderId,
                folderName = folderName,
                errorMessage = "Googleアカウントでログインするか、OAuth 2.0 アクセストークンを設定してください"
            )
        }

        val queryResult = queryDriveChildren(context, folderId)
        val entries = queryResult.first
        val err = queryResult.second
        if (err != null) {
            return@withContext GoogleDriveBrowseResult(
                folderId = folderId,
                folderName = folderName,
                errorMessage = err
            )
        }

        val subFolders = entries
            .filter { it.isDirectory && !it.name.startsWith(".") }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
            .map { dir ->
                GoogleDriveFolderItem(
                    id = dir.id,
                    name = dir.name,
                    modifiedLabel = if (dir.lastModified > 0L) {
                        SimpleDateFormat("yyyy/MM/dd", Locale.JAPAN).format(Date(dir.lastModified))
                    } else {
                        null
                    },
                    isShared = dir.isShared
                )
            }

        val nonDirs = entries.filter { !it.isDirectory }
        val supportedCount = nonDirs.count { it.extension in SUPPORTED_EXTENSIONS }

        GoogleDriveBrowseResult(
            folderId = folderId,
            folderName = folderName,
            subFolders = subFolders,
            supportedMediaCount = supportedCount,
            totalFileCount = nonDirs.size,
            errorMessage = null
        )
    }

    suspend fun searchFolders(
        context: Context,
        searchQuery: String
    ): GoogleDriveBrowseResult = withContext(Dispatchers.IO) {
        val clean = escapeDriveQueryLiteral(searchQuery.trim())
        if (clean.isEmpty()) {
            return@withContext browseFolder(context, ROOT_FOLDER_ID, "マイドライブ")
        }
        val q = "mimeType = '$DRIVE_FOLDER_MIME' and name contains '$clean' and trashed = false"
        val queryResult = queryDriveWithRawQ(context, q)
        val entries = queryResult.first
        val err = queryResult.second
        if (err != null) {
            return@withContext GoogleDriveBrowseResult(
                folderId = ROOT_FOLDER_ID,
                folderName = "検索: $searchQuery",
                errorMessage = err
            )
        }
        val folders = entries
            .filter { it.isDirectory }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
            .map { dir ->
                GoogleDriveFolderItem(
                    id = dir.id,
                    name = dir.name,
                    modifiedLabel = if (dir.lastModified > 0L) {
                        SimpleDateFormat("yyyy/MM/dd", Locale.JAPAN).format(Date(dir.lastModified))
                    } else {
                        null
                    },
                    isShared = dir.isShared
                )
            }
        GoogleDriveBrowseResult(
            folderId = ROOT_FOLDER_ID,
            folderName = "検索: $searchQuery",
            subFolders = folders,
            supportedMediaCount = 0,
            totalFileCount = 0
        )
    }

    fun computeRoomId(folderId: String): String =
        "gdrive_${abs(folderId.hashCode())}"

    private fun computeCandidateFingerprint(candidate: DriveFolderCandidate): String {
        val count = candidate.files.size
        val maxMod = candidate.files.maxOfOrNull { it.lastModified } ?: 0L
        val totalSize = candidate.files.sumOf { it.sizeBytes }
        val namesHash = candidate.files.fold(17) { acc, f ->
            31 * acc + f.name.hashCode()
        }
        return "$count:$maxMod:$totalSize:$namesHash"
    }

    suspend fun importFromDriveFolder(
        context: Context,
        folderId: String,
        folderName: String? = null,
        deletedRoomIds: Set<String> = emptySet(),
        cachedRoomsById: Map<String, ImportedFolderRoom> = emptyMap(),
        cachedFingerprints: Map<String, String> = emptyMap(),
        onProgress: (suspend (String) -> Unit)? = null,
        onRoomReady: (suspend (ImportedFolderRoom, String, Boolean) -> Unit)? = null
    ): List<ImportedFolderRoom> = withContext(Dispatchers.IO) {
        onProgress?.invoke("Google Driveのフォルダー階層を探索中...")
        val resolvedName = folderName?.takeIf { it.isNotBlank() }
            ?: resolveFolderName(context, folderId)
            ?: "Google Drive"

        val scanSemaphore = Semaphore(6)
        val candidates = collectDriveFolderCandidatesParallel(
            context = context,
            folderId = folderId,
            folderName = resolvedName,
            parentTag = null,
            depth = 0,
            maxDepth = 2,
            scanSemaphore = scanSemaphore
        )

        val activeCandidates = candidates.filterNot { computeRoomId(it.folderId) in deletedRoomIds }
        val totalRooms = activeCandidates.size
        val textFetchSemaphore = Semaphore(8)
        val result = mutableListOf<ImportedFolderRoom>()

        activeCandidates.forEachIndexed { idx, candidate ->
            val roomId = computeRoomId(candidate.folderId)
            onProgress?.invoke("${candidate.folderName} を読み込み中 (${idx + 1}/$totalRooms)")

            val fingerprint = computeCandidateFingerprint(candidate)
            val cachedRoom = cachedRoomsById[roomId]
            val cachedFp = cachedFingerprints[roomId]
            if (cachedRoom != null && cachedFp == fingerprint) {
                result += cachedRoom
                onRoomReady?.invoke(cachedRoom, fingerprint, false)
                return@forEachIndexed
            }

            val built = buildRoomFromDriveCandidate(
                context = context,
                candidate = candidate,
                textSemaphore = textFetchSemaphore
            )
            if (built != null) {
                result += built
                onRoomReady?.invoke(built, fingerprint, true)
            }
        }
        RoomSnapshotCache.flushTextCache(context)
        result
    }

    private suspend fun collectDriveFolderCandidatesParallel(
        context: Context,
        folderId: String,
        folderName: String,
        parentTag: String?,
        depth: Int,
        maxDepth: Int,
        scanSemaphore: Semaphore
    ): List<DriveFolderCandidate> = coroutineScope {
        val children = scanSemaphore.withPermit {
            queryDriveChildren(context, folderId).first
        }
        val supportedFiles = children.filter { !it.isDirectory && it.extension in SUPPORTED_EXTENSIONS }
        val subDirs = children
            .filter { it.isDirectory && !it.name.startsWith(".") }
            .sortedBy { it.name }

        val currentList = if (supportedFiles.isNotEmpty()) {
            listOf(
                DriveFolderCandidate(
                    folderId = folderId,
                    folderName = folderName,
                    parentTag = parentTag ?: "Google Drive",
                    files = supportedFiles
                )
            )
        } else {
            emptyList()
        }

        if (depth < maxDepth && subDirs.isNotEmpty()) {
            val nextTag = if (depth == 0) {
                if (folderId == ROOT_FOLDER_ID || folderId == SHARED_WITH_ME_ID) "Google Drive" else folderName
            } else {
                parentTag ?: folderName
            }
            val nested = subDirs.map { subDir ->
                async(Dispatchers.IO) {
                    collectDriveFolderCandidatesParallel(
                        context = context,
                        folderId = subDir.id,
                        folderName = subDir.name,
                        parentTag = nextTag,
                        depth = depth + 1,
                        maxDepth = maxDepth,
                        scanSemaphore = scanSemaphore
                    )
                }
            }.awaitAll().flatten()
            currentList + nested
        } else {
            currentList
        }
    }

    private suspend fun buildRoomFromDriveCandidate(
        context: Context,
        candidate: DriveFolderCandidate,
        textSemaphore: Semaphore
    ): ImportedFolderRoom? = coroutineScope {
        if (candidate.files.isEmpty()) return@coroutineScope null

        val roomId = computeRoomId(candidate.folderId)
        val senderName = candidate.folderName
        val senderInitials = senderName.take(2).ifEmpty { "GD" }

        // Fast & Lossless Text Strategy:
        // 1. Read any already-cached texts locally (zero network cost).
        // 2. Only network-fetch up to the latest 3 uncached .txt files per room for immediate snippet preview.
        // 3. All other uncached .txt files keep a lazy "gdrive://text/<fileId>" token resolved on-demand in Timeline
        //    so initial import completes in seconds and failed fetches NEVER drop messages or poison cache.
        val textEntries = candidate.files.filter { it.extension in TEXT_EXTENSIONS }
        val textMap = HashMap<String, String>(textEntries.size)
        val uncachedTextEntries = mutableListOf<DriveEntry>()
        for (txtEntry in textEntries) {
            val cacheKey = RoomSnapshotCache.buildTextCacheKey(
                idOrDocId = "gdrive::${txtEntry.id}",
                lastModified = txtEntry.lastModified,
                sizeBytes = txtEntry.sizeBytes
            )
            val cached = getCachedDriveTextFromDisk(context, txtEntry.id)
                ?: RoomSnapshotCache.getCachedText(context, cacheKey)?.takeIf { it.isNotEmpty() }
            if (cached != null) {
                textMap[txtEntry.id] = cached
                memoryTextCache[txtEntry.id] = cached
            } else {
                uncachedTextEntries += txtEntry
            }
        }

        // Prefetch only the latest 3 uncached .txt files (sorted by colmsg timestamp or lastModified)
        val latestUncached = uncachedTextEntries
            .sortedBy { entry ->
                val m = COLMSG_REGEX.matchEntire(entry.name)
                m?.groupValues?.get(3) ?: entry.lastModified.toString().padStart(20, '0')
            }
            .takeLast(3)

        if (latestUncached.isNotEmpty()) {
            latestUncached.map { txtEntry ->
                async(Dispatchers.IO) {
                    textSemaphore.withPermit {
                        val content = readDriveTextOrNull(context, txtEntry.id)?.trim()
                        if (content != null) {
                            memoryTextCache[txtEntry.id] = content
                            if (content.isNotEmpty()) {
                                val cacheKey = RoomSnapshotCache.buildTextCacheKey(
                                    idOrDocId = "gdrive::${txtEntry.id}",
                                    lastModified = txtEntry.lastModified,
                                    sizeBytes = txtEntry.sizeBytes
                                )
                                RoomSnapshotCache.putCachedText(context, cacheKey, content)
                            }
                            txtEntry.id to content
                        } else {
                            null
                        }
                    }
                }
            }.awaitAll().filterNotNull().forEach { (id, content) ->
                textMap[id] = content
            }
        }

        data class ColmsgParsed(
            val msgId: String,
            val typeCode: Int,
            val timestampStr: String,
            val entry: DriveEntry
        )

        val colmsgItems = mutableListOf<ColmsgParsed>()
        val generalItems = mutableListOf<DriveEntry>()

        for (file in candidate.files) {
            val match = COLMSG_REGEX.matchEntire(file.name)
            if (match != null) {
                colmsgItems += ColmsgParsed(
                    msgId = match.groupValues[1],
                    typeCode = match.groupValues[2].toIntOrNull() ?: 0,
                    timestampStr = match.groupValues[3],
                    entry = file
                )
            } else {
                generalItems += file
            }
        }

        val allImageEntries = candidate.files.filter { it.extension in IMAGE_EXTENSIONS }
        val firstAvatarUri = allImageEntries.lastOrNull()?.let { buildDriveFileUri(it) }
        val secondAvatarUri = if (allImageEntries.size >= 2) {
            buildDriveFileUri(allImageEntries[allImageEntries.size - 2])
        } else {
            null
        }

        val messages = mutableListOf<TimelineMessage>()
        val tracks = mutableListOf<PlayerTrack>()
        val galleryItems = mutableListOf<GalleryGridItem>()
        val audioItems = mutableListOf<GalleryAudioItem>()

        var photoCount = 0
        var videoCount = 0
        var audioCount = 0
        var textCount = 0
        var latestSnippet = "Google Driveフォルダーを読み込みました"
        var latestRoomTimestamp = "今日"

        // 1. Process colmsg grouped items
        val colmsgGrouped = colmsgItems
            .groupBy { "${it.timestampStr}_${it.msgId.padStart(10, '0')}_${it.typeCode}" }
            .toSortedMap()

        for ((_, group) in colmsgGrouped) {
            val sample = group.first()
            val msgId = sample.msgId
            val typeCode = sample.typeCode
            val ts = sample.timestampStr

            val dateLabel = formatColmsgDateLabel(ts)
            val timeLabel = formatColmsgTimeLabel(ts)
            latestRoomTimestamp = formatColmsgRoomDate(ts)

            val txtEntry = group.firstOrNull { it.entry.extension == "txt" }?.entry
            val mediaEntry = group.firstOrNull { it.entry.extension != "txt" }?.entry
            val resolvedText = txtEntry?.let { textMap[it.id] }
            val lazyOrResolvedText = when {
                resolvedText != null -> resolvedText
                txtEntry != null -> buildDriveTextUri(txtEntry.id)
                else -> ""
            }
            val displayTextNow = resolvedText.orEmpty()

            when {
                typeCode == 1 && mediaEntry != null -> {
                    photoCount++
                    val photoUri = buildDriveFileUri(mediaEntry)
                    val sizeStr = "• ${formatFileSize(mediaEntry.sizeBytes)}"
                    messages += TimelineMessage.PhotoCollageBubble(
                        id = "${roomId}_msg_${msgId}_${ts}",
                        roomId = roomId,
                        senderName = senderName,
                        senderInitials = senderInitials,
                        timestamp = timeLabel,
                        isOutgoing = false,
                        photos = listOf(
                            CollagePhoto(
                                assetPath = photoUri,
                                badge = mediaEntry.extension.uppercase(Locale.ROOT),
                                caption = lazyOrResolvedText.ifEmpty { "$senderName ($dateLabel $timeLabel)" }
                            )
                        ),
                        summaryLabel = "1枚の写真 (Drive)",
                        sizeLabel = sizeStr,
                        captionText = lazyOrResolvedText.takeIf { it.isNotEmpty() },
                        dateLabel = dateLabel,
                        senderAvatarAsset = firstAvatarUri
                    )
                    latestSnippet = displayTextNow.ifEmpty { "📷 写真 ($dateLabel)" }

                    galleryItems += GalleryGridItem(
                        id = "${roomId}_gal_${msgId}",
                        imageAsset = photoUri,
                        title = displayTextNow.ifEmpty { "$senderName ($dateLabel)" },
                        isVideo = false,
                        qualityBadge = "JPG",
                        dateLabel = dateLabel,
                        roomId = roomId,
                        roomTitle = senderName
                    )
                }

                typeCode == 2 && mediaEntry != null -> {
                    videoCount++
                    val videoUri = buildDriveFileUri(mediaEntry)
                    val thumbAsset = "video#$videoUri"
                    val trackId = "${roomId}_track_${msgId}"
                    val title = displayTextNow.ifEmpty { "${senderName} 動画 ($dateLabel $timeLabel)" }
                    val sizeStr = formatFileSize(mediaEntry.sizeBytes)

                    val track = PlayerTrack(
                        id = trackId,
                        title = title,
                        artist = senderName,
                        artistRole = candidate.parentTag ?: "Google Drive",
                        artworkAsset = thumbAsset,
                        audioAsset = videoUri,
                        videoUri = videoUri,
                        qualityOverlayBadge = "MP4",
                        tags = listOf("Google Drive", "MP4", senderName),
                        totalSeconds = 20,
                        initialPositionSeconds = 0,
                        linkedChat = LinkedChatExcerpt(
                            roomId = roomId,
                            senderName = senderName,
                            avatarAsset = firstAvatarUri ?: "",
                            timestamp = "$dateLabel $timeLabel",
                            excerpt = displayTextNow.ifEmpty { "「${mediaEntry.name}（動画メッセージ）」" }
                        ),
                        transcript = DeviceFolderImporter.buildStructuredTranscript(
                            rawText = displayTextNow,
                            senderName = senderName,
                            mediaLabel = mediaEntry.name,
                            dateTimeLabel = "$dateLabel $timeLabel",
                            totalSeconds = 20
                        )
                    )
                    tracks += track

                    messages += TimelineMessage.VideoCardBubble(
                        id = "${roomId}_msg_${msgId}_${ts}",
                        roomId = roomId,
                        senderName = senderName,
                        senderInitials = senderInitials,
                        timestamp = timeLabel,
                        isOutgoing = false,
                        thumbnailAsset = thumbAsset,
                        qualityBadge = "MP4",
                        durationLabel = "VIDEO",
                        fileName = mediaEntry.name,
                        fileMeta = "$sizeStr • Google Drive",
                        progress = 0.0f,
                        trackId = trackId,
                        videoUri = videoUri,
                        captionText = lazyOrResolvedText.takeIf { it.isNotEmpty() },
                        dateLabel = dateLabel,
                        senderAvatarAsset = firstAvatarUri
                    )
                    latestSnippet = displayTextNow.ifEmpty { "🎬 動画メッセージ ($dateLabel)" }

                    galleryItems += GalleryGridItem(
                        id = "${roomId}_gal_${msgId}",
                        imageAsset = thumbAsset,
                        title = title,
                        isVideo = true,
                        durationLabel = "VIDEO",
                        qualityBadge = "MP4",
                        trackId = trackId,
                        dateLabel = dateLabel,
                        roomId = roomId,
                        roomTitle = senderName
                    )
                }

                typeCode == 3 && mediaEntry != null -> {
                    audioCount++
                    val audioUri = buildDriveFileUri(mediaEntry)
                    val trackId = "${roomId}_track_${msgId}"
                    val title = displayTextNow.ifEmpty { "${senderName} ボイスメッセージ ($dateLabel $timeLabel)" }
                    val waveform = deterministicWaveform(msgId.hashCode())

                    val track = PlayerTrack(
                        id = trackId,
                        title = title,
                        artist = senderName,
                        artistRole = candidate.parentTag ?: "Google Drive",
                        artworkAsset = firstAvatarUri ?: "",
                        audioAsset = audioUri,
                        qualityOverlayBadge = "VOICE",
                        tags = listOf("Google Drive", "VOICE", senderName),
                        totalSeconds = 18,
                        initialPositionSeconds = 0,
                        linkedChat = LinkedChatExcerpt(
                            roomId = roomId,
                            senderName = senderName,
                            avatarAsset = firstAvatarUri ?: "",
                            timestamp = "$dateLabel $timeLabel",
                            excerpt = displayTextNow.ifEmpty { "「ボイスメッセージ ($dateLabel $timeLabel)」" }
                        ),
                        transcript = DeviceFolderImporter.buildStructuredTranscript(
                            rawText = displayTextNow,
                            senderName = senderName,
                            mediaLabel = mediaEntry.name,
                            dateTimeLabel = "$dateLabel $timeLabel",
                            totalSeconds = 18
                        )
                    )
                    tracks += track

                    messages += TimelineMessage.VoiceWaveformBubble(
                        id = "${roomId}_msg_${msgId}_${ts}",
                        roomId = roomId,
                        senderName = senderName,
                        senderInitials = senderInitials,
                        timestamp = timeLabel,
                        isOutgoing = false,
                        audioAsset = audioUri,
                        elapsedLabel = "00:00",
                        durationLabel = "VOICE",
                        durationSeconds = 18,
                        initialProgress = 0.0f,
                        waveformHeights = waveform,
                        transcript = displayTextNow.ifEmpty { "「${senderName}からのボイスメッセージ（$dateLabel $timeLabel）」" },
                        trackId = trackId,
                        dateLabel = dateLabel,
                        senderAvatarAsset = firstAvatarUri
                    )
                    latestSnippet = displayTextNow.ifEmpty { "🎙️ ボイスメッセージ ($dateLabel)" }

                    audioItems += GalleryAudioItem(
                        id = "${roomId}_aud_${msgId}",
                        fileName = displayTextNow.ifEmpty { "${senderName} ボイス ($dateLabel)" },
                        badgeLabel = "VOICE",
                        durationLabel = "VOICE",
                        subMetaLabel = "$senderName • $dateLabel",
                        audioAsset = audioUri,
                        iconStyle = AudioCardIconStyle.MIC_SECONDARY,
                        waveformHeights = waveform,
                        trackId = trackId,
                        dateLabel = dateLabel,
                        roomId = roomId,
                        roomTitle = senderName
                    )
                }

                else -> {
                    if (lazyOrResolvedText.isNotEmpty()) {
                        textCount++
                        messages += TimelineMessage.TextBubble(
                            id = "${roomId}_msg_${msgId}_${ts}",
                            roomId = roomId,
                            senderName = senderName,
                            senderInitials = senderInitials,
                            timestamp = timeLabel,
                            isOutgoing = false,
                            text = lazyOrResolvedText,
                            dateLabel = dateLabel,
                            senderAvatarAsset = firstAvatarUri
                        )
                        latestSnippet = displayTextNow.replace('\n', ' ').ifEmpty { "メッセージ ($dateLabel)" }
                    }
                }
            }
        }

        // 2. Process general files
        val generalGrouped = generalItems
            .groupBy { it.stem }
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, List<DriveEntry>>> { entry ->
                    entry.value.minOfOrNull { it.lastModified } ?: 0L
                }.thenBy { it.key }
            )

        val dateFormat = SimpleDateFormat("yyyy年M月d日", Locale.JAPAN)
        val timeFormat = SimpleDateFormat("HH:mm", Locale.JAPAN)
        val roomDateFormat = SimpleDateFormat("MM/dd", Locale.JAPAN)

        for ((stem, entries) in generalGrouped) {
            val primary = entries.firstOrNull { it.extension !in TEXT_EXTENSIONS } ?: entries.first()
            val txtEntry = entries.firstOrNull { it.extension in TEXT_EXTENSIONS }
            val timestampMs = primary.lastModified.takeIf { it > 0L } ?: System.currentTimeMillis()
            val dateObj = Date(timestampMs)
            val dateLabel = dateFormat.format(dateObj)
            val timeLabel = timeFormat.format(dateObj)
            latestRoomTimestamp = roomDateFormat.format(dateObj)

            val resolvedGeneralCaption = txtEntry?.let { textMap[it.id] }
            val caption = when {
                resolvedGeneralCaption != null -> resolvedGeneralCaption
                txtEntry != null -> buildDriveTextUri(txtEntry.id)
                else -> ""
            }
            val displayGeneralCaption = resolvedGeneralCaption.orEmpty()
            val ext = primary.extension
            val docUri = buildDriveFileUri(primary)

            when (ext) {
                in IMAGE_EXTENSIONS -> {
                    photoCount++
                    messages += TimelineMessage.PhotoCollageBubble(
                        id = "${roomId}_gen_${stem.hashCode()}",
                        roomId = roomId,
                        senderName = senderName,
                        senderInitials = senderInitials,
                        timestamp = timeLabel,
                        isOutgoing = false,
                        photos = listOf(
                            CollagePhoto(
                                assetPath = docUri,
                                badge = ext.uppercase(Locale.ROOT),
                                caption = caption.ifEmpty { primary.name }
                            )
                        ),
                        summaryLabel = primary.name,
                        sizeLabel = "• ${formatFileSize(primary.sizeBytes)}",
                        captionText = caption.takeIf { it.isNotEmpty() },
                        dateLabel = dateLabel,
                        senderAvatarAsset = firstAvatarUri
                    )
                    latestSnippet = displayGeneralCaption.ifEmpty { "📷 ${primary.name}" }

                    galleryItems += GalleryGridItem(
                        id = "${roomId}_gengal_${stem.hashCode()}",
                        imageAsset = docUri,
                        title = displayGeneralCaption.ifEmpty { primary.name },
                        isVideo = false,
                        qualityBadge = ext.uppercase(Locale.ROOT),
                        dateLabel = dateLabel,
                        roomId = roomId,
                        roomTitle = senderName
                    )
                }

                in VIDEO_EXTENSIONS -> {
                    videoCount++
                    val thumbAsset = "video#$docUri"
                    val trackId = "${roomId}_gentrack_${stem.hashCode()}"
                    val track = PlayerTrack(
                        id = trackId,
                        title = displayGeneralCaption.ifEmpty { primary.name },
                        artist = senderName,
                        artistRole = candidate.parentTag ?: "Google Drive",
                        artworkAsset = thumbAsset,
                        audioAsset = docUri,
                        videoUri = docUri,
                        qualityOverlayBadge = ext.uppercase(Locale.ROOT),
                        tags = listOf("Google Drive", ext.uppercase(Locale.ROOT), senderName),
                        totalSeconds = 30,
                        initialPositionSeconds = 0,
                        linkedChat = LinkedChatExcerpt(
                            roomId = roomId,
                            senderName = senderName,
                            avatarAsset = firstAvatarUri ?: "",
                            timestamp = "$dateLabel $timeLabel",
                            excerpt = displayGeneralCaption.ifEmpty { primary.name }
                        ),
                        transcript = DeviceFolderImporter.buildStructuredTranscript(
                            rawText = displayGeneralCaption,
                            senderName = senderName,
                            mediaLabel = primary.name,
                            dateTimeLabel = "$dateLabel $timeLabel",
                            totalSeconds = 30
                        )
                    )
                    tracks += track

                    messages += TimelineMessage.VideoCardBubble(
                        id = "${roomId}_gen_${stem.hashCode()}",
                        roomId = roomId,
                        senderName = senderName,
                        senderInitials = senderInitials,
                        timestamp = timeLabel,
                        isOutgoing = false,
                        thumbnailAsset = thumbAsset,
                        qualityBadge = ext.uppercase(Locale.ROOT),
                        durationLabel = "VIDEO",
                        fileName = primary.name,
                        fileMeta = "${formatFileSize(primary.sizeBytes)} • Google Drive",
                        progress = 0f,
                        trackId = trackId,
                        videoUri = docUri,
                        captionText = caption.takeIf { it.isNotEmpty() },
                        dateLabel = dateLabel,
                        senderAvatarAsset = firstAvatarUri
                    )
                    latestSnippet = displayGeneralCaption.ifEmpty { "🎬 ${primary.name}" }

                    galleryItems += GalleryGridItem(
                        id = "${roomId}_gengal_${stem.hashCode()}",
                        imageAsset = thumbAsset,
                        title = displayGeneralCaption.ifEmpty { primary.name },
                        isVideo = true,
                        durationLabel = ext.uppercase(Locale.ROOT),
                        qualityBadge = "HD",
                        trackId = trackId,
                        dateLabel = dateLabel,
                        roomId = roomId,
                        roomTitle = senderName
                    )
                }

                in AUDIO_EXTENSIONS -> {
                    audioCount++
                    val trackId = "${roomId}_gentrack_${stem.hashCode()}"
                    val waveform = deterministicWaveform(stem.hashCode())
                    val track = PlayerTrack(
                        id = trackId,
                        title = displayGeneralCaption.ifEmpty { primary.name },
                        artist = senderName,
                        artistRole = candidate.parentTag ?: "Google Drive Audio",
                        artworkAsset = firstAvatarUri ?: "",
                        audioAsset = docUri,
                        qualityOverlayBadge = ext.uppercase(Locale.ROOT),
                        tags = listOf("Google Drive", ext.uppercase(Locale.ROOT), senderName),
                        totalSeconds = 30,
                        initialPositionSeconds = 0,
                        linkedChat = LinkedChatExcerpt(
                            roomId = roomId,
                            senderName = senderName,
                            avatarAsset = firstAvatarUri ?: "",
                            timestamp = "$dateLabel $timeLabel",
                            excerpt = displayGeneralCaption.ifEmpty { primary.name }
                        ),
                        transcript = DeviceFolderImporter.buildStructuredTranscript(
                            rawText = displayGeneralCaption,
                            senderName = senderName,
                            mediaLabel = primary.name,
                            dateTimeLabel = "$dateLabel $timeLabel",
                            totalSeconds = 30
                        )
                    )
                    tracks += track

                    messages += TimelineMessage.VoiceWaveformBubble(
                        id = "${roomId}_gen_${stem.hashCode()}",
                        roomId = roomId,
                        senderName = senderName,
                        senderInitials = senderInitials,
                        timestamp = timeLabel,
                        isOutgoing = false,
                        audioAsset = docUri,
                        elapsedLabel = "00:00",
                        durationLabel = ext.uppercase(Locale.ROOT),
                        durationSeconds = 30,
                        initialProgress = 0f,
                        waveformHeights = waveform,
                        transcript = displayGeneralCaption.ifEmpty { primary.name },
                        trackId = trackId,
                        dateLabel = dateLabel,
                        senderAvatarAsset = firstAvatarUri
                    )
                    latestSnippet = displayGeneralCaption.ifEmpty { "🎵 ${primary.name}" }
                }

                in TEXT_EXTENSIONS -> {
                    if (caption.isNotEmpty()) {
                        textCount++
                        messages += TimelineMessage.TextBubble(
                            id = "${roomId}_gen_${stem.hashCode()}",
                            roomId = roomId,
                            senderName = senderName,
                            senderInitials = senderInitials,
                            timestamp = timeLabel,
                            isOutgoing = false,
                            text = caption,
                            dateLabel = dateLabel,
                            senderAvatarAsset = firstAvatarUri
                        )
                        latestSnippet = displayGeneralCaption.replace('\n', ' ').ifEmpty { primary.name }
                    }
                }
            }
        }

        if (messages.isEmpty()) return@coroutineScope null

        val badges = buildList {
            add(RoomBadge("Drive", BadgeStyle.SECONDARY_CONTAINER, BadgeIconType.CLOUD_DONE))
            if (photoCount > 0) {
                add(RoomBadge("写真 ${photoCount}枚", BadgeStyle.PRIMARY_CONTAINER, BadgeIconType.IMAGE))
            }
            if (videoCount > 0) {
                add(RoomBadge("動画 ${videoCount}本", BadgeStyle.SURFACE_HIGH, BadgeIconType.VIDEOCAM))
            }
            if (audioCount > 0) {
                add(RoomBadge("音声 ${audioCount}件", BadgeStyle.SECONDARY_CONTAINER, BadgeIconType.MIC))
            }
            if (photoCount == 0 && videoCount == 0 && audioCount == 0 && textCount > 0) {
                add(RoomBadge("メッセージ ${textCount}件", BadgeStyle.SURFACE_HIGH, BadgeIconType.FOLDER))
            }
        }

        val avatarStyle = when {
            firstAvatarUri != null && secondAvatarUri != null -> RoomAvatarStyle.COMPOSITE_DUAL
            firstAvatarUri != null -> RoomAvatarStyle.PHOTO_THUMB
            audioCount > 0 -> RoomAvatarStyle.SOUND_WAVE
            else -> RoomAvatarStyle.CLOUD_LOCK
        }

        val room = ChatRoom(
            id = roomId,
            title = senderName,
            tagLabel = candidate.parentTag ?: "Google Drive",
            timestamp = latestRoomTimestamp,
            snippet = latestSnippet,
            memberCount = 1,
            unreadCount = 0,
            hasMedia = (photoCount + videoCount) > 0,
            hasVoice = audioCount > 0,
            avatarStyle = avatarStyle,
            primaryAvatarAsset = firstAvatarUri,
            secondaryAvatarAsset = secondAvatarUri,
            badges = badges,
            trailingStatus = RoomTrailingStatus.DONE_ALL,
            isDeviceFolder = true,
            folderUri = "gdrive://folder/${candidate.folderId}?name=${Uri.encode(candidate.folderName)}"
        )

        val spotlights = buildList {
            galleryItems.takeLast(2).reversed().forEachIndexed { idx, item ->
                add(
                    SpotlightItem(
                        id = "${roomId}_spot_${idx}_${item.id}",
                        title = item.title,
                        categoryLabel = senderName,
                        metaLabel = latestRoomTimestamp,
                        durationLabel = if (item.isVideo) "VIDEO" else null,
                        qualityBadge = item.qualityBadge,
                        countBadge = if (!item.isVideo) "Drive" else null,
                        imageAsset = item.imageAsset,
                        isAudioReel = false,
                        trackId = item.trackId
                    )
                )
            }
            audioItems.lastOrNull()?.let { aud ->
                add(
                    SpotlightItem(
                        id = "${roomId}_spotaud_${aud.id}",
                        title = aud.fileName,
                        categoryLabel = senderName,
                        metaLabel = aud.durationLabel,
                        isAudioReel = true,
                        trackId = aud.trackId
                    )
                )
            }
        }

        ImportedFolderRoom(
            room = room,
            messages = messages,
            tracks = tracks,
            spotlights = spotlights,
            galleryItems = galleryItems,
            audioItems = audioItems
        )
    }

    private fun buildDriveFileUri(entry: DriveEntry): String {
        val builder = Uri.Builder()
            .scheme("gdrive")
            .authority("file")
            .appendPath(entry.id)
            .appendQueryParameter("ext", entry.extension)
            .appendQueryParameter("name", entry.name)
        if (!entry.thumbnailLink.isNullOrBlank()) {
            builder.appendQueryParameter("thumb", entry.thumbnailLink)
        }
        return builder.build().toString()
    }

    fun isGoogleDriveUri(path: String): Boolean {
        return path.startsWith("gdrive://") || path.startsWith("video#gdrive://")
    }

    fun fetchThumbnailBytes(context: Context, gdriveUriString: String): ByteArray? {
        val cleanUri = gdriveUriString.removePrefix("video#")
        val parsed = runCatching { Uri.parse(cleanUri) }.getOrNull() ?: return null
        val thumbUrl = parsed.getQueryParameter("thumb")?.takeIf { it.isNotBlank() } ?: return null
        if (!isAllowedGoogleMediaUrl(thumbUrl)) return null
        return executeGetBytes(context, thumbUrl, maxBytes = MAX_THUMBNAIL_BYTES)
    }

    fun ensureLocalMediaFile(context: Context, gdriveUriString: String): File? {
        val cleanUri = gdriveUriString.removePrefix("video#")
        if (!cleanUri.startsWith("gdrive://")) return null

        val parsed = runCatching { Uri.parse(cleanUri) }.getOrNull() ?: return null
        val fileId = parsed.pathSegments.lastOrNull()?.takeIf { it.isNotBlank() }
            ?: parsed.host?.takeIf { it.isNotBlank() && it != "file" }
            ?: return null
        val ext = sanitizeExtension(parsed.getQueryParameter("ext"))
        val safeFileId = fileId.replace(Regex("""[^A-Za-z0-9_-]"""), "_").take(128)
        if (safeFileId.isEmpty()) return null

        val mediaDir = File(context.applicationContext.cacheDir, "gdrive_media").apply { mkdirs() }
        val mediaDirCanonical = runCatching { mediaDir.canonicalPath }.getOrNull() ?: return null
        val targetFile = File(mediaDir, "$safeFileId.$ext")
        val targetCanonical = runCatching { targetFile.canonicalPath }.getOrNull() ?: return null
        if (!targetCanonical.startsWith("$mediaDirCanonical${File.separator}")) return null

        if (targetFile.isFile && targetFile.length() > 0L) {
            return targetFile
        }

        val lock = downloadLocks.getOrPut(safeFileId) { Any() }
        synchronized(lock) {
            if (targetFile.isFile && targetFile.length() > 0L) {
                return targetFile
            }
            val encodedId = URLEncoder.encode(fileId, "UTF-8")
            val downloadUrl = appendApiKeyIfNeeded(
                context,
                "https://www.googleapis.com/drive/v3/files/$encodedId?alt=media&supportsAllDrives=true"
            )
            val tempFile = File(mediaDir, "$safeFileId.$ext.tmp")
            val tempCanonical = runCatching { tempFile.canonicalPath }.getOrNull() ?: return null
            if (!tempCanonical.startsWith("$mediaDirCanonical${File.separator}")) return null
            val success = downloadUrlToFile(context, downloadUrl, tempFile)
            if (success && tempFile.isFile && tempFile.length() > 0L) {
                tempFile.renameTo(targetFile)
                return targetFile
            } else {
                tempFile.delete()
                return null
            }
        }
    }

    private fun readDriveTextOrNull(context: Context, fileId: String): String? {
        getCachedDriveTextFromDisk(context, fileId)?.let { return it }

        val encodedId = URLEncoder.encode(fileId, "UTF-8")
        val url = appendApiKeyIfNeeded(
            context,
            "https://www.googleapis.com/drive/v3/files/$encodedId?alt=media&supportsAllDrives=true"
        )
        val bytes = executeGetBytesWithRetry(context, url) ?: return null
        val text = String(bytes, StandardCharsets.UTF_8)
        // Cache to disk ONLY after a verified HTTP 2xx response
        val safeFileId = fileId.replace(Regex("""[^A-Za-z0-9_-]"""), "_")
        val textDir = File(context.applicationContext.cacheDir, "gdrive_text").apply { mkdirs() }
        val cachedFile = File(textDir, "$safeFileId.txt")
        runCatching {
            val tmp = File(textDir, "$safeFileId.txt.tmp")
            tmp.writeText(text, StandardCharsets.UTF_8)
            if (!tmp.renameTo(cachedFile)) {
                tmp.copyTo(cachedFile, overwrite = true)
                tmp.delete()
            }
        }
        return text
    }

    private fun executeGetBytesWithRetry(
        context: Context,
        urlString: String,
        maxRetries: Int = 3
    ): ByteArray? {
        var attempt = 0
        var backoffMs = 400L
        while (attempt <= maxRetries) {
            val (bytes, shouldRetry) = executeGetBytesDetailed(context, urlString)
            if (bytes != null) return bytes
            if (!shouldRetry || attempt == maxRetries) return null
            runCatching { Thread.sleep(backoffMs) }
            backoffMs = (backoffMs * 2).coerceAtMost(3000L)
            attempt++
        }
        return null
    }

    private fun executeGetBytesDetailed(
        context: Context,
        urlString: String,
        allowRetryOn401: Boolean = true,
        maxBytes: Int = MAX_TEXT_BYTES,
        redirectHopsLeft: Int = 2
    ): Pair<ByteArray?, Boolean> {
        if (!isAllowedGoogleMediaUrl(urlString)) return null to false
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 12_000
                readTimeout = 25_000
                val token = getSavedAccessToken(context)
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308) && redirectHopsLeft > 0) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (!location.isNullOrBlank() && isAllowedGoogleMediaUrl(location)) {
                    return executeGetBytesDetailed(context, location, allowRetryOn401, maxBytes, redirectHopsLeft - 1)
                }
                return null to false
            }
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED && allowRetryOn401) {
                conn.disconnect()
                val refreshed = refreshTokenIfNeeded(context)
                if (!refreshed.isNullOrBlank()) {
                    return executeGetBytesDetailed(context, urlString, allowRetryOn401 = false, maxBytes = maxBytes)
                }
                return null to false
            }
            if (code in 200..299) {
                val bytes = BufferedInputStream(conn.inputStream).use { readBytesBounded(it, maxBytes) }
                conn.disconnect()
                bytes to false
            } else {
                conn.disconnect()
                val retryable = code == 429 || code == 403 || code in 500..599
                null to retryable
            }
        } catch (_: Throwable) {
            null to true
        }
    }

    private fun queryDriveChildren(
        context: Context,
        parentFolderId: String
    ): Pair<List<DriveEntry>, String?> {
        val q = if (parentFolderId == SHARED_WITH_ME_ID) {
            "sharedWithMe = true and trashed = false"
        } else {
            if (parentFolderId != ROOT_FOLDER_ID && !VALID_DRIVE_ID_REGEX.matches(parentFolderId)) {
                return emptyList<DriveEntry>() to "無効なフォルダーID形式です"
            }
            val safeId = escapeDriveQueryLiteral(parentFolderId)
            "'$safeId' in parents and trashed = false"
        }
        return queryDriveWithRawQ(context, q)
    }

    private fun queryDriveWithRawQ(
        context: Context,
        rawQ: String
    ): Pair<List<DriveEntry>, String?> {
        val result = mutableListOf<DriveEntry>()
        var pageToken: String? = null
        val encodedQ = URLEncoder.encode(rawQ, "UTF-8")
        val fields = URLEncoder.encode(
            "nextPageToken,files(id,name,mimeType,modifiedTime,size,thumbnailLink,shared)",
            "UTF-8"
        )

        do {
            val pageParam = if (!pageToken.isNullOrBlank()) {
                "&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}"
            } else {
                ""
            }
            val url = appendApiKeyIfNeeded(
                context,
                "https://www.googleapis.com/drive/v3/files" +
                    "?q=$encodedQ" +
                    "&pageSize=1000" +
                    "&supportsAllDrives=true" +
                    "&includeItemsFromAllDrives=true" +
                    "&orderBy=folder,name" +
                    "&fields=$fields" +
                    pageParam
            )

            val responsePair = executeGetJsonWithError(context, url)
            val json = responsePair.first
            val errorMsg = responsePair.second
            if (json == null) {
                return if (result.isNotEmpty()) {
                    result to null
                } else {
                    emptyList<DriveEntry>() to (errorMsg ?: "Google Drive APIへの接続に失敗しました")
                }
            }

            val filesArray = json.optJSONArray("files")
            if (filesArray != null) {
                for (i in 0 until filesArray.length()) {
                    val obj = filesArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    val mime = obj.optString("mimeType")
                    val modStr = obj.optString("modifiedTime")
                    val size = obj.optString("size").toLongOrNull() ?: 0L
                    val thumb = obj.optString("thumbnailLink").takeIf { it.isNotBlank() }
                    val shared = obj.optBoolean("shared", false)
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        result += DriveEntry(
                            id = id,
                            name = name,
                            mimeType = mime,
                            lastModified = parseRfc3339Millis(modStr),
                            sizeBytes = size,
                            thumbnailLink = thumb,
                            isShared = shared
                        )
                    }
                }
            }

            pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
        } while (pageToken != null)

        return result to null
    }

    private fun appendApiKeyIfNeeded(context: Context, baseUrl: String): String {
        val apiKey = getSavedApiKey(context)
        if (apiKey.isBlank()) return baseUrl
        val sep = if (baseUrl.contains("?")) "&" else "?"
        return "$baseUrl${sep}key=${URLEncoder.encode(apiKey, "UTF-8")}"
    }

    private fun executeGetJson(context: Context, urlString: String): JSONObject? =
        executeGetJsonWithError(context, urlString).first

    private fun executeGetJsonWithError(
        context: Context,
        urlString: String,
        allowRetryOn401: Boolean = true
    ): Pair<JSONObject?, String?> {
        if (!isAllowedGoogleMediaUrl(urlString)) {
            return null to "許可されていないURLへの接続をブロックしました"
        }
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 12_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
                val token = getSavedAccessToken(context)
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED && allowRetryOn401) {
                conn.disconnect()
                val refreshed = refreshTokenIfNeeded(context)
                if (!refreshed.isNullOrBlank()) {
                    return executeGetJsonWithError(context, urlString, allowRetryOn401 = false)
                }
                return null to "認証トークンの有効期限が切れているか無効です（HTTP 401）。再ログインまたはトークンを更新してください。"
            }
            if (code in 200..299) {
                val bytes = BufferedInputStream(conn.inputStream).use { readBytesBounded(it, MAX_JSON_BYTES) }
                conn.disconnect()
                if (bytes == null) return null to "APIレスポンスサイズ上限を超えました"
                JSONObject(String(bytes, StandardCharsets.UTF_8)) to null
            } else {
                val errBody = runCatching {
                    conn.errorStream?.let { stream ->
                        readBytesBounded(BufferedInputStream(stream), 64 * 1024)?.toString(StandardCharsets.UTF_8)
                    }
                }.getOrNull().orEmpty()
                conn.disconnect()
                val apiReason = runCatching {
                    JSONObject(errBody).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                null to "Google Drive API エラー (HTTP $code): ${apiReason ?: "アクセス権限またはフォルダーIDを確認してください"}"
            }
        } catch (e: Throwable) {
            null to "ネットワーク接続エラー: ${e.localizedMessage ?: "接続を確認してください"}"
        }
    }

    private fun executeGetBytes(
        context: Context,
        urlString: String,
        allowRetryOn401: Boolean = true,
        maxBytes: Int = MAX_THUMBNAIL_BYTES,
        redirectHopsLeft: Int = 2
    ): ByteArray? {
        if (!isAllowedGoogleMediaUrl(urlString)) return null
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 12_000
                readTimeout = 25_000
                val token = getSavedAccessToken(context)
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308) && redirectHopsLeft > 0) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (!location.isNullOrBlank() && isAllowedGoogleMediaUrl(location)) {
                    return executeGetBytes(context, location, allowRetryOn401, maxBytes, redirectHopsLeft - 1)
                }
                return null
            }
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED && allowRetryOn401) {
                conn.disconnect()
                val refreshed = refreshTokenIfNeeded(context)
                if (!refreshed.isNullOrBlank()) {
                    return executeGetBytes(context, urlString, allowRetryOn401 = false, maxBytes = maxBytes)
                }
                return null
            }
            if (code in 200..299) {
                val bytes = BufferedInputStream(conn.inputStream).use { readBytesBounded(it, maxBytes) }
                conn.disconnect()
                bytes
            } else {
                conn.disconnect()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun downloadUrlToFile(
        context: Context,
        urlString: String,
        destFile: File,
        allowRetryOn401: Boolean = true,
        redirectHopsLeft: Int = 2
    ): Boolean {
        if (!isAllowedGoogleMediaUrl(urlString)) return false
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 45_000
                val token = getSavedAccessToken(context)
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308) && redirectHopsLeft > 0) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (!location.isNullOrBlank() && isAllowedGoogleMediaUrl(location)) {
                    return downloadUrlToFile(context, location, destFile, allowRetryOn401, redirectHopsLeft - 1)
                }
                return false
            }
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED && allowRetryOn401) {
                conn.disconnect()
                val refreshed = refreshTokenIfNeeded(context)
                if (!refreshed.isNullOrBlank()) {
                    return downloadUrlToFile(context, urlString, destFile, allowRetryOn401 = false)
                }
                return false
            }
            if (code in 200..299) {
                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }
                conn.disconnect()
                true
            } else {
                conn.disconnect()
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    internal fun parseRfc3339Millis(rfc3339: String): Long {
        if (rfc3339.isBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = runCatching { sdf.parse(rfc3339)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }

    private fun formatColmsgDateLabel(ts: String): String =
        ArchiveTimestampFormatter.formatDateLabel(ts)

    private fun formatColmsgTimeLabel(ts: String): String =
        ArchiveTimestampFormatter.formatTimeLabel(ts)

    private fun formatColmsgRoomDate(ts: String): String =
        ArchiveTimestampFormatter.formatRoomDate(ts)

    private fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "120 KB"
        val kb = bytes / 1024.0
        return if (kb < 1024.0) {
            String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        } else {
            String.format(Locale.US, "%.1f MB", kb / 1024.0)
        }
    }

    private fun deterministicWaveform(seed: Int): List<Float> {
        val base = listOf(
            0.28f, 0.52f, 0.85f, 0.96f, 0.64f, 0.40f, 0.78f,
            0.90f, 0.55f, 0.35f, 0.72f, 0.60f, 0.44f, 0.30f
        )
        val shift = abs(seed) % base.size
        return base.indices.map { i -> base[(i + shift) % base.size] }
    }
}
