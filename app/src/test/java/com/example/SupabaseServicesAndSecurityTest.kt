package com.example

import com.example.backend.BackendException
import com.example.backend.firebase.FirebaseAuthService
import com.example.backend.services.ChatAndMessagingService
import com.example.backend.services.GroupService
import com.example.backend.services.PostAndCommentService
import com.example.backend.services.ProfileAndFollowService
import com.example.backend.services.UploadService
import com.example.backend.supabase.HttpResponseData
import com.example.backend.supabase.HttpTransport
import com.example.backend.supabase.SupabaseClient
import com.example.backend.supabase.SupabaseRealtimeClient
import com.example.backend.validation.StorageBucket
import com.example.model.ChatAttachmentMeta
import com.example.model.PostVisualType
import com.example.model.UserProfile
import com.example.ui.components.StickerCatalog
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeHttpTransport(
    private val handler: (method: String, url: String, headers: Map<String, String>, body: String?) -> HttpResponseData
) : HttpTransport {
    val recordedCalls = mutableListOf<Triple<String, String, Map<String, String>>>()

    override suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        bodyBytes: ByteArray?,
        contentType: String?,
        onUploadProgress: ((Float) -> Unit)?
    ): HttpResponseData {
        val bodyStr = bodyBytes?.toString(Charsets.UTF_8)
        recordedCalls.add(Triple(method, url, headers))
        onUploadProgress?.invoke(1.0f)
        return handler(method, url, headers, bodyStr)
    }
}

class SupabaseServicesAndSecurityTest {

    private fun buildClient(
        transport: HttpTransport,
        isConfigured: Boolean = true,
        tokenProvider: suspend (Boolean) -> String? = { force ->
            if (force) "fresh-firebase-jwt" else "initial-firebase-jwt"
        }
    ): SupabaseClient = SupabaseClient(
        urlProvider = { "https://demo.supabase.co" },
        keyProvider = { "sb_publishable_demo_key" },
        isConfiguredProvider = { isConfigured },
        accessTokenProvider = tokenProvider,
        transport = transport
    )

    @Test
    fun supabaseClient_retriesWithRefreshedTokenOn401() = runTest {
        var attemptCount = 0
        val transport = FakeHttpTransport { _, _, headers, _ ->
            attemptCount++
            if (attemptCount == 1) {
                assertEquals("Bearer initial-firebase-jwt", headers["Authorization"])
                HttpResponseData(401, """{"message":"JWT expired"}""")
            } else {
                assertEquals("Bearer fresh-firebase-jwt", headers["Authorization"])
                assertEquals("sb_publishable_demo_key", headers["apikey"])
                HttpResponseData(200, "[]")
            }
        }
        val client = buildClient(transport)
        val rows = client.select("posts")
        assertTrue(rows.isEmpty())
        assertEquals(2, attemptCount)
    }

    @Test(expected = BackendException.PermissionDeniedException::class)
    fun supabaseClient_maps403RlsErrorToPermissionDenied() = runTest {
        val transport = FakeHttpTransport { _, _, _, _ ->
            HttpResponseData(403, """{"code":"42501","message":"new row violates row-level security policy"}""")
        }
        val client = buildClient(transport)
        client.patch("posts", mapOf("id" to "eq.other"), mapOf("content" to "tampered"))
    }

    @Test(expected = BackendException.ConflictException::class)
    fun supabaseClient_maps23505UsernameConflictToFriendlyMessage() = runTest {
        val transport = FakeHttpTransport { _, _, _, _ ->
            HttpResponseData(409, """{"code":"23505","message":"duplicate key value violates unique constraint profiles_username_lower_uidx"}""")
        }
        val client = buildClient(transport)
        client.patch("profiles", mapOf("id" to "eq.me"), mapOf("username" to "taken_name"))
    }

    @Test(expected = BackendException.NotConfiguredException::class)
    fun supabaseClient_throwsNotConfiguredWhenSecretsMissing() = runTest {
        val transport = FakeHttpTransport { _, _, _, _ -> HttpResponseData(200, "[]") }
        val client = buildClient(transport, isConfigured = false)
        client.select("posts")
    }

    @Test
    fun profileService_fetchesPublicProfilesViewAndExcludesPhoneNumber() = runTest {
        val transport = FakeHttpTransport { _, url, _, _ ->
            when {
                url.contains("/rest/v1/public_profiles") -> HttpResponseData(
                    200,
                    """[{"id":"user-2","full_name":"Chisomo Banda","username":"chisomo_b","bio":"Hello","location":"Lilongwe","is_verified":true,"is_online":true,"created_at":"2026-12-01T00:00:00Z"}]"""
                )
                url.contains("/rest/v1/followers") -> HttpResponseData(200, "[]")
                else -> HttpResponseData(200, "[]")
            }
        }
        val client = buildClient(transport)
        val service = ProfileAndFollowService(client)

        val profiles = service.fetchPublicProfiles(currentProfileId = "user-1")
        assertEquals(1, profiles.size)
        assertEquals("Chisomo Banda", profiles.first().fullName)
        assertEquals("", profiles.first().phone)
        assertTrue(transport.recordedCalls.any { it.second.contains("/rest/v1/public_profiles") })
    }

    @Test
    fun uploadStorage_returnsPublicUrlForPublicBucketsAndCanonicalPathForPrivateChatBucket() = runTest {
        val transport = FakeHttpTransport { _, url, _, _ ->
            if (url.contains("/storage/v1/object/sign/chat-attachments/")) {
                HttpResponseData(200, """{"signedURL":"/object/sign/chat-attachments/conv-1/file.jpg?token=abc"}""")
            } else {
                HttpResponseData(200, """{"Key":"ok"}""")
            }
        }
        val client = buildClient(transport)

        val publicUrl = client.uploadStorage(
            bucket = StorageBucket.AVATARS,
            objectPath = "user-1/avatar.jpg",
            bytes = byteArrayOf(1, 2, 3),
            mimeType = "image/jpeg"
        )
        assertEquals("https://demo.supabase.co/storage/v1/object/public/avatars/user-1/avatar.jpg", publicUrl)

        val privatePath = client.uploadStorage(
            bucket = StorageBucket.CHAT_ATTACHMENTS,
            objectPath = "conv-1/file.jpg",
            bytes = byteArrayOf(1, 2, 3),
            mimeType = "image/jpeg"
        )
        assertEquals("chat-attachments/conv-1/file.jpg", privatePath)
        assertFalse(privatePath.contains("/object/public/"))

        val signedUrl = client.createSignedUrl(StorageBucket.CHAT_ATTACHMENTS, privatePath)
        assertTrue(signedUrl.contains("token=abc"))
    }

    @Test
    fun groupService_usesAtomicRpcForGroupCreationAndMemberManagement() = runTest {
        val rpcNames = mutableListOf<String>()
        val transport = FakeHttpTransport { _, url, _, _ ->
            if (url.contains("/rest/v1/rpc/")) {
                rpcNames += url.substringAfter("/rest/v1/rpc/")
            }
            HttpResponseData(200, "\"conv-group-1\"")
        }
        val client = buildClient(transport)
        val groupService = GroupService(client, ProfileAndFollowService(client))

        val convId = groupService.createGroup("Lilongwe Devs", "Kotlin chat", listOf("user-2", "user-3"))
        assertEquals("conv-group-1", convId)
        groupService.addMember("grp-1", "user-4")
        groupService.updateMemberRole("grp-1", "user-4", "admin")
        groupService.removeMember("grp-1", "user-4")

        assertEquals(
            listOf("create_group_conversation", "manage_group_member", "manage_group_member", "manage_group_member"),
            rpcNames
        )
    }

    @Test
    fun chatAndPostServices_sendEditDeleteMessageAndCreatePostWithPoll() = runTest {
        val transport = FakeHttpTransport { method, url, _, _ ->
            when {
                method == "POST" && url.contains("/rest/v1/messages") -> HttpResponseData(
                    201,
                    """[{"id":"msg-1","conversation_id":"conv-1","sender_id":"user-1","content":"Moni!","message_type":"text","created_at":"2026-12-01T00:00:00Z"}]"""
                )
                method == "PATCH" && url.contains("/rest/v1/messages") -> HttpResponseData(200, """[{"id":"msg-1"}]""")
                method == "POST" && url.contains("/rest/v1/posts") -> HttpResponseData(
                    201,
                    """[{"id":"post-1","user_id":"user-1","content":"Hello Malawi","media_type":"poll","audience":"public","poll_options":[{"id":"opt_0","label":"Yes","votes":0},{"id":"opt_1","label":"No","votes":0}],"created_at":"2026-12-01T00:00:00Z"}]"""
                )
                else -> HttpResponseData(200, "[]")
            }
        }
        val client = buildClient(transport)
        val realtime = SupabaseRealtimeClient(accessTokenProvider = { "initial-firebase-jwt" })
        val profileService = ProfileAndFollowService(client)
        val chatService = ChatAndMessagingService(client, realtime, profileService)
        val postService = PostAndCommentService(client, realtime, profileService)
        val me = UserProfile(
            id = "user-1",
            fullName = "Tadala Phiri",
            username = "@tadala",
            phone = "+265999123456",
            location = "Lilongwe",
            bio = "Hello"
        )

        val sent = chatService.sendMessage("conv-1", me.id, me, "Moni!")
        assertEquals("msg-1", sent.id)
        assertEquals("Moni!", sent.text)

        chatService.editMessage("msg-1", me.id, "Moni nonse!")
        chatService.softDeleteMessage("msg-1", me.id)

        val post = postService.createPost(
            author = me,
            content = "Hello Malawi",
            pollOptionLabels = listOf("Yes", "No")
        )
        assertEquals("post-1", post.id)
        assertEquals(2, post.pollOptions.size)
    }

    @Test
    fun firebaseAuthErrorMapping_maps17006AndPlayIntegrityAndQuotaErrorsClearly() {
        val disabledByCode = FirebaseAuthService.mapFirebaseErrorDetails(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "This operation is not allowed."
        )
        assertTrue(disabledByCode is BackendException.NotConfiguredException)
        assertTrue(disabledByCode.message.orEmpty().contains("17006"))
        assertTrue(disabledByCode.message.orEmpty().contains("Firebase Console"))

        val disabledByStatusCode = FirebaseAuthService.mapFirebaseErrorDetails(
            errorCode = null,
            rawMessage = "SMS verification code request failed: unknown status code: 17006 null"
        )
        assertTrue(disabledByStatusCode is BackendException.NotConfiguredException)
        assertTrue(disabledByStatusCode.message.orEmpty().contains("Phone Sign-In"))

        val integrityError = FirebaseAuthService.mapFirebaseErrorDetails(
            errorCode = null,
            rawMessage = "Play Integrity Token fetch failed, falling back to Recaptcha-9: Integrity API error (-9): Binding to the service in the Play Store has failed."
        )
        assertTrue(integrityError is BackendException.NotConfiguredException)
        assertTrue(integrityError.message.orEmpty().contains("Play Integrity"))
        assertTrue(integrityError.message.orEmpty().contains("Test Phone Number"))

        val captchaFailed = FirebaseAuthService.mapFirebaseErrorDetails(
            errorCode = "ERROR_CAPTCHA_CHECK_FAILED",
            rawMessage = "reCAPTCHA check failed"
        )
        assertTrue(captchaFailed is BackendException.NotConfiguredException)

        val quotaError = FirebaseAuthService.mapFirebaseErrorDetails(
            errorCode = "ERROR_QUOTA_EXCEEDED",
            rawMessage = "SMS quota exceeded"
        )
        assertTrue(quotaError is BackendException.ValidationException)
    }

    @Test
    fun firebaseAuthJwtCheck_detectsAuthenticatedRoleClaim() {
        val encoder = java.util.Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"RS256","typ":"JWT"}""".toByteArray())
        val payloadWithRole = encoder.encodeToString("""{"sub":"uid-1","role":"authenticated"}""".toByteArray())
        val payloadWithoutRole = encoder.encodeToString("""{"sub":"uid-1"}""".toByteArray())

        assertTrue(FirebaseAuthService.hasAuthenticatedRoleClaim("$header.$payloadWithRole.sig"))
        assertFalse(FirebaseAuthService.hasAuthenticatedRoleClaim("$header.$payloadWithoutRole.sig"))
        assertFalse(FirebaseAuthService.hasAuthenticatedRoleClaim("not-a-jwt"))
    }

    @Test(expected = BackendException.NotConfiguredException::class)
    fun supabaseClient_maps404Pgrst205MissingTableToNotConfigured() = runTest {
        val transport = FakeHttpTransport { _, _, _, _ ->
            HttpResponseData(
                404,
                """{"code":"PGRST205","message":"Could not find the table 'public.profiles' in the schema cache"}"""
            )
        }
        val client = buildClient(transport)
        client.select("profiles")
    }

    @Test
    fun profileUploadAndPatch_usesFirebaseUidFolderAndPersistsAvatarAndCoverUrls() = runTest {
        val firebaseUid = "firebaseUidAbc123"
        val profileUuid = "11111111-2222-3333-4444-555555555555"
        var capturedPatchBody = ""

        val transport = FakeHttpTransport { method, url, _, body ->
            when {
                method == "POST" && url.contains("/storage/v1/object/") ->
                    HttpResponseData(200, """{"Key":"ok"}""")
                method == "PATCH" && url.contains("/rest/v1/profiles") -> {
                    capturedPatchBody = body.orEmpty()
                    HttpResponseData(
                        200,
                        """[{
                            "id":"$profileUuid",
                            "firebase_uid":"$firebaseUid",
                            "phone_number":"+265999123456",
                            "full_name":"Tadala Phiri",
                            "username":"tadala_p",
                            "bio":"Updated bio",
                            "location":"Lilongwe",
                            "avatar_url":"https://demo.supabase.co/storage/v1/object/public/avatars/$firebaseUid/100_abcd.jpg",
                            "cover_image_url":"https://demo.supabase.co/storage/v1/object/public/covers/$firebaseUid/101_efgh.jpg"
                        }]"""
                    )
                }
                else -> HttpResponseData(200, "[]")
            }
        }

        val client = buildClient(transport)
        val avatarObjectPath = UploadService.buildObjectPath(
            scopeId = firebaseUid,
            extension = UploadService.extensionForMime("image/jpeg"),
            timestampMillis = 100L,
            randomSuffix = "abcd"
        )
        val coverObjectPath = UploadService.buildObjectPath(
            scopeId = firebaseUid,
            extension = UploadService.extensionForMime("image/jpeg"),
            timestampMillis = 101L,
            randomSuffix = "efgh"
        )
        assertTrue(avatarObjectPath.startsWith("$firebaseUid/"))
        assertTrue(coverObjectPath.startsWith("$firebaseUid/"))

        val avatarPublicUrl = client.uploadStorage(
            bucket = StorageBucket.AVATARS,
            objectPath = avatarObjectPath,
            bytes = byteArrayOf(1, 2, 3),
            mimeType = "image/jpeg",
            upsert = false
        )
        val coverPublicUrl = client.uploadStorage(
            bucket = StorageBucket.COVERS,
            objectPath = coverObjectPath,
            bytes = byteArrayOf(4, 5, 6),
            mimeType = "image/jpeg",
            upsert = false
        )

        val profileService = ProfileAndFollowService(client)
        val updated = profileService.updateMyProfile(
            profileId = profileUuid,
            fullName = "Tadala Phiri",
            usernameRaw = "@tadala_p",
            bio = "Updated bio",
            location = "Lilongwe",
            avatarUrl = avatarPublicUrl,
            coverImageUrl = coverPublicUrl
        )

        assertTrue(capturedPatchBody.contains("avatar_url"))
        assertTrue(capturedPatchBody.contains("cover_image_url"))
        assertEquals(avatarPublicUrl, updated.avatarUrl)
        assertEquals(coverPublicUrl, updated.coverImageUrl)
    }

    @Test
    fun uploadService_sniffsImageAndVideoMimeTypesFromHeaderBytes() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
        val webp = byteArrayOf(0x52, 0x49, 0x46, 0x46, 0, 0, 0, 0, 'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte())
        val mp4 = byteArrayOf(0, 0, 0, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'm'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(), '2'.code.toByte())
        val mov = byteArrayOf(0, 0, 0, 0x14, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'q'.code.toByte(), 't'.code.toByte(), ' '.code.toByte(), ' '.code.toByte())
        val webm = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)

        assertEquals("image/jpeg", UploadService.sniffMimeTypeFromBytes(jpeg))
        assertEquals("image/png", UploadService.sniffMimeTypeFromBytes(png))
        assertEquals("image/webp", UploadService.sniffMimeTypeFromBytes(webp))
        assertEquals("video/mp4", UploadService.sniffMimeTypeFromBytes(mp4))
        assertEquals("video/quicktime", UploadService.sniffMimeTypeFromBytes(mov))
        assertEquals("video/webm", UploadService.sniffMimeTypeFromBytes(webm))
        assertEquals(null, UploadService.sniffMimeTypeFromBytes(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun newsPosting_uploadsUnderFirebaseUidFolderAndCreatesMultiMediaAndPollPosts() = runTest {
        val firebaseUid = "firebaseNewsUid789"
        val insertedTables = mutableListOf<String>()
        val transport = FakeHttpTransport { method, url, _, _ ->
            when {
                method == "POST" && url.contains("/storage/v1/object/post-media/") ->
                    HttpResponseData(200, """{"Key":"ok"}""")
                method == "POST" && url.contains("/rest/v1/posts") -> {
                    insertedTables += "posts"
                    HttpResponseData(
                        201,
                        """[{
                            "id":"post-media-1",
                            "user_id":"user-1",
                            "content":"News update",
                            "media_type":"image",
                            "media_url":"https://demo.supabase.co/storage/v1/object/public/post-media/$firebaseUid/100_aa.jpg",
                            "audience":"public",
                            "created_at":"2026-12-02T00:00:00Z"
                        }]"""
                    )
                }
                method == "POST" && url.contains("/rest/v1/post_media") -> {
                    insertedTables += "post_media"
                    HttpResponseData(
                        201,
                        """[{"post_id":"post-media-1","media_url":"https://demo.supabase.co/storage/v1/object/public/post-media/$firebaseUid/img.jpg","media_type":"image","display_order":0}]"""
                    )
                }
                else -> HttpResponseData(200, "[]")
            }
        }
        val client = buildClient(transport)
        val realtime = SupabaseRealtimeClient(accessTokenProvider = { "initial-firebase-jwt" })
        val postService = PostAndCommentService(client, realtime, ProfileAndFollowService(client))
        val me = UserProfile(
            id = "user-1",
            fullName = "Tadala Phiri",
            username = "@tadala",
            phone = "+265999123456",
            location = "Lilongwe",
            bio = "Hello"
        )

        val path1 = UploadService.buildObjectPath(firebaseUid, "jpg", 100L, "aa")
        val path2 = UploadService.buildObjectPath(firebaseUid, "jpg", 101L, "bb")
        val url1 = client.uploadStorage(StorageBucket.POST_MEDIA, path1, byteArrayOf(1, 2, 3), "image/jpeg", upsert = false)
        val url2 = client.uploadStorage(StorageBucket.POST_MEDIA, path2, byteArrayOf(4, 5, 6), "image/jpeg", upsert = false)

        assertTrue(url1.contains("/post-media/$firebaseUid/"))
        assertTrue(url2.contains("/post-media/$firebaseUid/"))

        val created = postService.createPost(
            author = me,
            content = "News update",
            uploadedMedia = listOf(url1 to "image", url2 to "image"),
            audience = "Public"
        )
        assertEquals(PostVisualType.DRAWABLE_IMAGE, created.visualType)
        assertEquals(2, created.mediaUrls.size)
        assertTrue(created.isFollowingAuthor)
        assertEquals(listOf("posts", "post_media", "post_media"), insertedTables)

        val pollOnly = postService.createPost(
            author = me,
            content = "",
            pollOptionLabels = listOf("Option A", "Option B")
        )
        assertEquals("post-media-1", pollOnly.id)
    }

    @Test
    fun chatAttachmentMeta_encodesParsesAndFormatsSizesAccurately() {
        val docRaw = ChatAttachmentMeta.encode(
            mimeType = "application/pdf",
            fileName = "Quarterly Report;v2.pdf",
            sizeBytes = 2_621_440L
        )
        val docParsed = ChatAttachmentMeta.parse(docRaw)
        assertEquals("application/pdf", docParsed.mimeType)
        assertEquals("Quarterly Report_v2.pdf", docParsed.fileName)
        assertEquals(2_621_440L, docParsed.sizeBytes)
        assertEquals("2.5 MB", ChatAttachmentMeta.formatFileSize(docParsed.sizeBytes))
        assertEquals("512 B", ChatAttachmentMeta.formatFileSize(512L))

        val vnRaw = ChatAttachmentMeta.encode(
            mimeType = "audio/mp4",
            fileName = "vn_123.m4a",
            sizeBytes = 48_128L,
            durationLabel = "0:24"
        )
        val vnParsed = ChatAttachmentMeta.parse(vnRaw)
        assertEquals("audio/mp4", vnParsed.mimeType)
        assertEquals("0:24", vnParsed.durationLabel)
        assertEquals("47 KB", ChatAttachmentMeta.formatFileSize(vnParsed.sizeBytes))

        val stickerRaw = ChatAttachmentMeta.encode(
            mimeType = "application/x-loyalchat-sticker",
            stickerId = "moni_wave",
            stickerPack = "GREETINGS",
            stickerLabel = "MONI!"
        )
        val stickerParsed = ChatAttachmentMeta.parse(stickerRaw)
        assertEquals("moni_wave", stickerParsed.stickerId)
        assertEquals("GREETINGS", stickerParsed.stickerPack)
        assertEquals("MONI!", stickerParsed.stickerLabel)
    }

    @Test
    fun uploadService_sniffsDocumentsAndAudioAndMapsExtensions() {
        val pdfBytes = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37)
        val zipOrDocxBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x06, 0x00)
        val m4aBytes = byteArrayOf(
            0, 0, 0, 0x18,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            'M'.code.toByte(), '4'.code.toByte(), 'A'.code.toByte(), ' '.code.toByte()
        )

        assertEquals("application/pdf", UploadService.sniffMimeTypeFromBytes(pdfBytes))
        assertEquals("application/zip", UploadService.sniffMimeTypeFromBytes(zipOrDocxBytes))
        assertEquals("audio/mp4", UploadService.sniffMimeTypeFromBytes(m4aBytes))

        assertEquals("application/pdf", UploadService.mimeTypeFromExtension("pdf"))
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            UploadService.mimeTypeFromExtension(".docx")
        )
        assertEquals("docx", UploadService.extensionForMime("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
        assertEquals("m4a", UploadService.extensionForMime("audio/mp4"))
    }

    @Test
    fun uploadService_sniffsHeicAvifGifAndCanonicalizesPostMediaMimes() {
        val heicBytes = byteArrayOf(
            0, 0, 0, 0x18,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            'h'.code.toByte(), 'e'.code.toByte(), 'i'.code.toByte(), 'c'.code.toByte()
        )
        val avifBytes = byteArrayOf(
            0, 0, 0, 0x18,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            'a'.code.toByte(), 'v'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte()
        )
        val gifBytes = "GIF89a".toByteArray(Charsets.US_ASCII)

        assertEquals("image/heic", UploadService.sniffMimeTypeFromBytes(heicBytes))
        assertEquals("image/avif", UploadService.sniffMimeTypeFromBytes(avifBytes))
        assertEquals("image/gif", UploadService.sniffMimeTypeFromBytes(gifBytes))

        assertEquals("image/jpeg", UploadService.canonicalizeMimeForBucket("image/jpg", StorageBucket.POST_MEDIA))
        assertEquals("video/mp4", UploadService.canonicalizeMimeForBucket("video/3gpp", StorageBucket.POST_MEDIA))
        assertEquals("video/mp4", UploadService.canonicalizeMimeForBucket("video/x-m4v", StorageBucket.POST_MEDIA))
        assertEquals("video/webm", UploadService.canonicalizeMimeForBucket("video/x-matroska", StorageBucket.POST_MEDIA))
    }

    @Test
    fun stickerCatalog_containsRichPacksAndResolvesIds() {
        assertTrue(StickerCatalog.allStickers.size >= 24)
        val sticker = StickerCatalog.findById("yebo_yes")
        assertEquals("YEBO!!", sticker?.bannerText)
        assertEquals(null, StickerCatalog.findById("non_existent_id"))
    }

    @Test
    fun chatMediaEditor_filterPresetsAndCropModesAreValid() {
        com.example.ui.components.MediaFilterPreset.entries.forEach { preset ->
            val matrix = preset.toColorMatrix()
            assertEquals("Matrix for ${preset.name} must have 20 entries", 20, matrix.size)
            assertEquals("Alpha scale must preserve opacity for ${preset.name}", 1f, matrix[18])
            assertTrue("All matrix values must be finite for ${preset.name}", matrix.all { it.isFinite() })
        }
        assertEquals(null, com.example.ui.components.MediaCropMode.ORIGINAL.ratio)
        assertEquals(1f, com.example.ui.components.MediaCropMode.SQUARE.ratio)
        assertEquals(0.8f, com.example.ui.components.MediaCropMode.PORTRAIT.ratio)
        assertTrue((com.example.ui.components.MediaCropMode.LANDSCAPE.ratio ?: 0f) > 1.7f)
    }

    @Test
    fun groupMessagesIntoTimeline_stacksConsecutivePhotosWithCaptionAndSplitsBatches() {
        fun photoMsg(
            id: String,
            senderId: String = "u1",
            isFromMe: Boolean = true,
            text: String = "Photo",
            rawCreatedAt: String = "2026-12-04T16:32:00Z",
            timestamp: String = "16:32"
        ) = com.example.model.ChatMessage(
            id = id,
            conversationId = "c1",
            senderId = senderId,
            senderName = "Alice",
            text = text,
            timestamp = timestamp,
            isFromMe = isFromMe,
            attachmentUrl = "https://example.com/$id.jpg",
            attachmentType = "image/jpeg",
            rawCreatedAt = rawCreatedAt
        )

        val textMsg = com.example.model.ChatMessage(
            id = "t1",
            conversationId = "c1",
            senderId = "u1",
            senderName = "Alice",
            text = "Hello",
            timestamp = "16:30",
            isFromMe = true,
            rawCreatedAt = "2026-12-04T16:30:00Z"
        )

        val timeline = com.example.ui.components.groupMessagesIntoTimeline(
            listOf(
                textMsg,
                photoMsg("p1", text = "such a great weekend", rawCreatedAt = "2026-12-04T16:32:00Z"),
                photoMsg("p2", text = "Photo", rawCreatedAt = "2026-12-04T16:32:02Z"),
                photoMsg("p3", text = "", rawCreatedAt = "2026-12-04T16:32:04Z"),
                photoMsg("p4", text = "Photo", senderId = "u2", isFromMe = false, rawCreatedAt = "2026-12-04T16:32:10Z")
            )
        )

        assertEquals(3, timeline.size)
        assertTrue(timeline[0] is com.example.ui.components.ChatTimelineItem.Single)
        val stack = timeline[1] as com.example.ui.components.ChatTimelineItem.PhotoStack
        assertEquals(3, stack.messages.size)
        assertEquals("such a great weekend", stack.caption)
        assertTrue(timeline[2] is com.example.ui.components.ChatTimelineItem.Single)
    }

    @Test
    fun formatDocumentMetaLine_formatsPagesSizeExtensionAndProgress() {
        assertEquals(
            "38 pages • 1.3 MB • pdf",
            com.example.ui.components.formatDocumentMetaLine(
                pageCount = 38,
                sizeLabel = "1.3 MB",
                extensionLower = "PDF",
                isPending = false,
                uploadProgress = null,
                isDownloading = false
            )
        )
        assertEquals(
            "1 page • 220 KB • pdf • Uploading 45%",
            com.example.ui.components.formatDocumentMetaLine(
                pageCount = 1,
                sizeLabel = "220 KB",
                extensionLower = "pdf",
                isPending = true,
                uploadProgress = 0.45f,
                isDownloading = false
            )
        )
        assertEquals(
            "4.2 MB • docx • Opening...",
            com.example.ui.components.formatDocumentMetaLine(
                pageCount = null,
                sizeLabel = "4.2 MB",
                extensionLower = "docx",
                isPending = false,
                uploadProgress = null,
                isDownloading = true
            )
        )
    }

    @Test
    fun groupMessagesIntoTimeline_stacksConsecutiveVideosSeparatelyFromPhotos() {
        fun mediaMsg(id: String, mime: String, text: String, rawCreatedAt: String) =
            com.example.model.ChatMessage(
                id = id,
                conversationId = "c1",
                senderId = "u1",
                senderName = "Alice",
                text = text,
                timestamp = "17:10",
                isFromMe = true,
                attachmentUrl = "https://example.com/$id",
                attachmentType = mime,
                rawCreatedAt = rawCreatedAt
            )

        val timeline = com.example.ui.components.groupMessagesIntoTimeline(
            listOf(
                mediaMsg("v1", "video/mp4", "Weekend clips", "2026-12-04T17:10:00Z"),
                mediaMsg("v2", "video/mp4", "Video", "2026-12-04T17:10:03Z"),
                mediaMsg("p1", "image/jpeg", "Photo", "2026-12-04T17:10:05Z")
            )
        )

        assertEquals(2, timeline.size)
        val videoStack = timeline[0] as com.example.ui.components.ChatTimelineItem.VideoStack
        assertEquals(2, videoStack.messages.size)
        assertEquals("Weekend clips", videoStack.caption)
        assertTrue(timeline[1] is com.example.ui.components.ChatTimelineItem.Single)
    }

    @Test
    fun createPost_usesReturnMinimalHeaderAndHandlesEmpty201Body() = runTest {
        var capturedPreferHeader: String? = null
        val transport = FakeHttpTransport { method, url, headers, _ ->
            when {
                method == "POST" && url.contains("/rest/v1/posts") -> {
                    capturedPreferHeader = headers["Prefer"]
                    HttpResponseData(201, "")
                }
                method == "POST" && url.contains("/rest/v1/post_media") ->
                    HttpResponseData(201, "")
                else -> HttpResponseData(200, "[]")
            }
        }
        val client = buildClient(transport)
        val realtime = SupabaseRealtimeClient(accessTokenProvider = { "initial-firebase-jwt" })
        val service = PostAndCommentService(client, realtime, ProfileAndFollowService(client))
        val author = UserProfile(
            id = "11111111-2222-3333-4444-555555555555",
            fullName = "Michael",
            username = "@michael",
            phone = "+265999000001",
            location = "Lilongwe",
            bio = "Member"
        )
        val created = service.createPost(
            author = author,
            content = "our God is able",
            uploadedMedia = listOf("https://demo.supabase.co/storage/v1/object/public/post-media/u/a.jpg" to "image"),
            audience = "Public"
        )
        assertEquals("return=minimal", capturedPreferHeader)
        assertTrue(created.id.isNotBlank())
        assertEquals("our God is able", created.content)
        assertEquals(1, created.mediaUrls.size)
    }
}
