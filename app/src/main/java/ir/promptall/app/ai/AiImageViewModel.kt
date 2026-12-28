package ir.promptall.app.ai

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.cafebazaar.poolakey.entity.PurchaseInfo
import ir.promptall.app.PromptAllApplication
import ir.promptall.app.data.remote.AiAppConfig
import ir.promptall.app.data.remote.AiHistoryItem
import ir.promptall.app.data.remote.AiProfile
import ir.promptall.app.data.remote.AppBootstrapRequest
import ir.promptall.app.data.remote.ConsumedPurchaseRequest
import ir.promptall.app.data.remote.PreparePurchaseRequest
import ir.promptall.app.data.remote.PreparePurchaseResponse
import ir.promptall.app.data.remote.PromptDto
import ir.promptall.app.data.remote.PromptImage
import ir.promptall.app.data.remote.PurchaseStatusResponse
import ir.promptall.app.data.remote.ReplacePurchaseRequest
import ir.promptall.app.data.remote.VerifyPurchaseRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.UUID

data class PendingAiPurchase(
    val purchaseId: Long,
    val postId: Long,
    val productId: String,
    val payload: String,
    val purchaseToken: String?,
    val orderId: String?,
    val flowStarted: Boolean = false,
    val createdAt: Long = 0L,
    val referencePath: String? = null,
    val referenceMime: String = "image/jpeg",
    val promptTitle: String = "",
    val promptText: String = "",
    val promptImageUrl: String = "",
    val promptImageWidth: Int = 1,
    val promptImageHeight: Int = 1,
    val categoryName: String? = null,
    val categorySlug: String? = null,
) {
    fun toPromptDto(): PromptDto = PromptDto(
        id = postId,
        title = promptTitle.ifBlank { "پرامپت #$postId" },
        promptText = promptText,
        image = PromptImage(
            url = promptImageUrl,
            width = promptImageWidth.coerceAtLeast(1),
            height = promptImageHeight.coerceAtLeast(1),
        ),
        categoryName = categoryName,
        categorySlug = categorySlug,
    )
}

data class AiImageUiState(
    val loading: Boolean = true,
    val profileLoading: Boolean = false,
    val storageHolds: Map<Long, Long> = emptyMap(),
    val historyFailed: Boolean = false,
    val config: AiAppConfig? = null,
    val profile: AiProfile? = null,
    val history: List<AiHistoryItem> = emptyList(),
    val referencePath: String? = null,
    val referenceMime: String = "image/jpeg",
    val referencePreparing: Boolean = false,
    val checkoutStage: String? = null,
    val generating: Boolean = false,
    val reconciling: Boolean = false,
    val resultUrl: String? = null,
    val resultPostId: Long? = null,
    val generationPostId: Long? = null,
    val activePurchaseId: Long? = null,
    val pendingPurchases: List<PendingAiPurchase> = emptyList(),
    val error: String? = null,
)

class AiImageViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PromptAllApplication
    private val api = app.aiImageApi
    private val identity = AiAppIdentity(application)

    private val _state = MutableStateFlow(
        AiImageUiState(
            referencePath = identity.pendingReferencePath()?.takeIf { File(it).exists() },
            referenceMime = identity.pendingReferenceMime(),
            pendingPurchases = identity.recoverablePendingPurchases(),
        )
    )
    val state: StateFlow<AiImageUiState> = _state.asStateFlow()

    private val inbox = application.getSharedPreferences("studio_inbox", Context.MODE_PRIVATE)
    private var latest = inbox.getLong("latest", 0L)
    private var seen = inbox.getLong("seen", 0L)
    private val _unread = MutableStateFlow(latest > seen)
    val unread = _unread.asStateFlow()

    private fun recordReady(id: Long, baseline: Boolean = false) {
        if (baseline && !inbox.contains("seen") && latest == 0L) seen = id
        latest = maxOf(latest, id)
        inbox.edit().putLong("latest", latest).putLong("seen", seen).apply()
        _unread.value = latest > seen
    }

    fun markHistorySeen(items: List<AiHistoryItem>) {
        val visible = items.filter { !it.imageUrl.isNullOrBlank() }.maxOfOrNull { it.id } ?: return
        if (visible <= seen) return
        seen = visible
        inbox.edit().putLong("seen", seen).apply()
        _unread.value = latest > seen
    }

    suspend fun watchPendingHistory() {
        if (!_state.value.loading && identity.token().isNotBlank()) loadHistory()
        state.map { ui ->
            !ui.loading && !ui.generating && !ui.reconciling && ui.checkoutStage == null &&
                ui.pendingPurchases.any { !it.purchaseToken.isNullOrBlank() }
        }.distinctUntilChanged().collectLatest { pending ->
            if (pending) repeat(24) {
                delay(if (it < 6) 5000L else 15000L)
                if (!_state.value.profileLoading) loadHistory()
            }
        }
    }

    init {
        initialize()
    }

    fun initialize() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            runCatching {
                val cfg = api.config(System.currentTimeMillis())
                val session = api.bootstrap(
                    AppBootstrapRequest(
                        installationId = identity.installationId(),
                        installSecret = identity.installSecret(),
                    )
                )
                identity.saveToken(session.token)
                cfg to session.profile
            }.onSuccess { (cfg, profile) ->
                _state.value = _state.value.copy(
                    loading = false,
                    config = cfg,
                    profile = profile,
                    pendingPurchases = identity.recoverablePendingPurchases(),
                    error = null,
                )
                loadHistory()
                syncPendingPurchasesSilently()
            }.onFailure {
                _state.value = _state.value.copy(
                    loading = false,
                    error = humanError(it, "اتصال بخش ساخت تصویر برقرار نشد."),
                )
            }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    /**
     * Starts a fresh generator session for the selected prompt.
     * Result state is intentionally prompt-scoped so a completed image from a
     * previous prompt can never leak into the next generator screen.
     */
    fun enterPrompt(postId: Long) {
        _state.value = _state.value.copy(
            resultUrl = null,
            resultPostId = null,
            error = null,
        )
    }

    /**
     * Re-check the server switch on every Generate tap. This makes the admin
     * kill-switch effective immediately without requiring an app restart.
     */
    suspend fun refreshAvailability(): AiAppConfig {
        val fresh = withContext(Dispatchers.IO) { api.config(System.currentTimeMillis()) }
        _state.value = _state.value.copy(config = fresh)
        return fresh
    }

    fun clearResult(keepReference: Boolean = true) {
        if (!keepReference) removeReference()
        _state.value = _state.value.copy(resultUrl = null, resultPostId = null, error = null)
    }

    fun stageReference(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(referencePreparing = true, error = null, resultUrl = null, resultPostId = null)
            runCatching {
                withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val mime = (resolver.getType(uri) ?: "image/jpeg").lowercase()
                    val allowed = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
                    require(mime in allowed) { "فرمت عکس پشتیبانی نمی‌شود. JPG، PNG یا WebP انتخاب کنید." }
                    val maxMb = (_state.value.config?.maxUploadMb ?: 8).coerceAtLeast(1)
                    val ext = when (mime) {
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        else -> "jpg"
                    }
                    val dir = File(context.filesDir, "ai-reference").apply { mkdirs() }
                    val dest = File(dir, "reference-${System.currentTimeMillis()}.$ext")
                    resolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var total = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                total += read
                                require(total <= maxMb * 1024L * 1024L) {
                                    "حجم عکس بیشتر از ${maxMb}MB است. یک عکس کم‌حجم‌تر انتخاب کنید."
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    } ?: error("فایل تصویر قابل خواندن نیست.")
                    val protected = identity.recoverablePendingPurchases().mapNotNull { it.referencePath }.toSet()
                    identity.pendingReferencePath()?.let { old ->
                        if (old != dest.absolutePath && old !in protected) runCatching { File(old).delete() }
                    }
                    identity.savePendingReference(dest.absolutePath, mime)
                    dest.absolutePath to mime
                }
            }.onSuccess { (path, mime) ->
                _state.value = _state.value.copy(
                    referencePreparing = false,
                    referencePath = path,
                    referenceMime = mime,
                    error = null,
                )
            }.onFailure {
                _state.value = _state.value.copy(
                    referencePreparing = false,
                    error = humanError(it, "آماده‌سازی عکس مرجع انجام نشد."),
                )
            }
        }
    }

    fun removeReference() {
        val protected = identity.recoverablePendingPurchases().mapNotNull { it.referencePath }.toSet()
        identity.pendingReferencePath()?.let { if (it !in protected) runCatching { File(it).delete() } }
        identity.clearPendingReference()
        _state.value = _state.value.copy(referencePath = null, resultUrl = null, resultPostId = null, error = null)
    }

    fun hasReference(): Boolean {
        val path = _state.value.referencePath ?: identity.pendingReferencePath()
        return !path.isNullOrBlank() && File(path).exists()
    }

    fun pendingPurchaseFor(postId: Long): PendingAiPurchase? =
        identity.recoverablePendingPurchases()
            .filter { it.postId == postId }
            .maxByOrNull { it.createdAt }

    fun pendingPurchasesForAnotherPrompt(postId: Long): List<PendingAiPurchase> =
        identity.recoverablePendingPurchases()
            .filter { it.postId != postId }
            .sortedByDescending { it.createdAt }

    fun replacePendingPurchaseForPrompt(
        pending: PendingAiPurchase,
        prompt: PromptDto,
        onReady: (PendingAiPurchase) -> Unit,
        retryId: Long = 0L,
    ) {
        val ui = _state.value
        if (ui.checkoutStage != null || ui.referencePreparing || ui.generating || ui.reconciling) return
        val token = identity.token()
        if (token.isBlank()) {
            initialize()
            _state.value = _state.value.copy(error = "نشست برنامه هنوز آماده نیست؛ چند لحظه دیگر دوباره تلاش کنید.")
            return
        }
        if (!hasReference()) {
            _state.value = _state.value.copy(error = "اول یک عکس واضح از چهره خودتان انتخاب کنید.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(
                checkoutStage = "در حال انتقال ساخت قبلی به این پرامپت…",
                error = null,
            )
            try {
                val current = api.purchaseStatus(token, pending.purchaseId)
                check(current.success && current.purchaseId == pending.purchaseId)
                if (current.postId != pending.postId) {
                    // A previous transfer may have committed before its response was lost.
                    if (current.postId == prompt.id && current.status == "consumed" && current.paid) {
                        identity.replacePendingPurchase(pending.purchaseId, prompt, _state.value.referencePath, _state.value.referenceMime)
                        refreshPendingState(pending.purchaseId)
                        _state.value = _state.value.copy(storageHolds = _state.value.storageHolds - pending.purchaseId)
                        showError("انتقال قبلاً انجام شده. ادامه با اعتبار قبلی را بزن.")
                    } else showError("پرامپت خرید روی سرور تغییر کرده. نتیجه را بررسی کن.")
                    return@launch
                }
                if (current.completed || current.status == "used") {
                    applyPurchaseStatus(pending, current, surfaceCompletedResult = false)
                    showError("نتیجه قبلی آماده است. تصاویر من را باز کن. خرید جدیدی انجام نشد.")
                    return@launch
                }
                if (current.storageHeld || storageFailure(current.errorMessage.orEmpty())) {
                    rememberHold(pending.purchaseId, current.storageRetryId)
                    if (retryId <= 0L || retryId != current.storageRetryId) {
                        showError("وضعیت خرید قبلی تغییر کرده. گزینه‌های همان خرید را بررسی کن.")
                        return@launch
                    }
                } else if (retryId != 0L || current.status == "generating") {
                    showError("وضعیت خرید تغییر کرده. ابتدا نتیجه را بررسی کن.")
                    refreshPendingPurchase(pending)
                    return@launch
                }
                val reply = api.replacePurchase(token, ReplacePurchaseRequest(pending.purchaseId, prompt.id, retryId))
                check(reply.success && reply.purchaseId == pending.purchaseId && reply.postId == prompt.id)
                _state.value = _state.value.copy(storageHolds = _state.value.storageHolds - pending.purchaseId)
                identity.replacePendingPurchase(
                    id = pending.purchaseId,
                    post = prompt,
                    referencePath = _state.value.referencePath ?: identity.pendingReferencePath(),
                    referenceMime = _state.value.referenceMime.ifBlank { identity.pendingReferenceMime() },
                )
                refreshPendingState(activeId = pending.purchaseId)
                val updated = identity.pendingPurchaseById(pending.purchaseId)
                _state.value = _state.value.copy(checkoutStage = null, error = null)
                if (updated != null) {
                    if (reply.status == "consumed") generate(prompt.id, updated.purchaseId)
                    else onReady(updated)
                } else {
                    _state.value = _state.value.copy(error = "اطلاعات ساخت جایگزین روی دستگاه پیدا نشد.")
                }
            } catch (error: Throwable) {
                val http = error as? HttpException
                if (http?.code() == 409) {
                    val latest = runCatching { api.purchaseStatus(token, pending.purchaseId) }.getOrNull()
                    when {
                        latest?.status == "used" || latest?.completed == true -> {
                            identity.removePendingPurchase(pending.purchaseId)
                            refreshPendingState(activeId = null)
                            _state.value = _state.value.copy(checkoutStage = null, error = null)
                            showError("خرید قبلی کامل شده. تصاویر من را بررسی کن.")
                        }
                        latest?.status == "generating" -> {
                            _state.value = _state.value.copy(
                                checkoutStage = null,
                                error = "ساخت پرامپت قبلی همین حالا روی سرور در حال انجام است. بعد از پایان ساخت می‌توانید پرامپت جدید را بسازید.",
                            )
                        }
                        else -> {
                            _state.value = _state.value.copy(
                                checkoutStage = null,
                                error = humanError(error, "جایگزینی پرامپت قبلی انجام نشد."),
                            )
                        }
                    }
                } else {
                    _state.value = _state.value.copy(
                        checkoutStage = null,
                        error = humanError(error, "جایگزینی پرامپت قبلی انجام نشد."),
                    )
                }
            }
        }
    }

    fun refreshPendingPurchase(pending: PendingAiPurchase, surfaceCompletedResult: Boolean = false) {
        val token = identity.token()
        if (token.isBlank()) return
        viewModelScope.launch {
            val status = runCatching { api.purchaseStatus(token, pending.purchaseId) }.getOrNull() ?: return@launch
            if (identity.pendingPurchaseById(pending.purchaseId)?.postId != pending.postId) return@launch
            if (status.storageHeld && _state.value.checkoutStage != null) return@launch
            applyPurchaseStatus(
                pending = pending,
                status = status,
                showMissingCompletedError = false,
                surfaceCompletedResult = surfaceCompletedResult,
            )
        }
    }

    fun preparePurchase(prompt: PromptDto, onReady: (PreparePurchaseResponse) -> Unit) {
        val ui = _state.value
        if (ui.checkoutStage != null || ui.referencePreparing || ui.generating || ui.reconciling) return
        val token = identity.token()
        if (token.isBlank()) {
            initialize()
            _state.value = _state.value.copy(error = "نشست برنامه هنوز آماده نیست؛ چند لحظه دیگر دوباره تلاش کنید.")
            return
        }
        if (!hasReference()) {
            _state.value = _state.value.copy(error = "اول یک عکس واضح از چهره خودتان انتخاب کنید.")
            return
        }
        _state.value = _state.value.copy(checkoutStage = "در حال آماده‌سازی خرید…", error = null)
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    api.preparePurchase(token, PreparePurchaseRequest(prompt.id)).also {
                        check(it.success && it.purchaseId > 0 && it.payload.isNotBlank())
                    }
                }
            }
                .onSuccess { prepared ->
                    identity.savePendingPurchase(
                        id = prepared.purchaseId,
                        post = prompt,
                        productId = prepared.productId,
                        payload = prepared.payload,
                        referencePath = _state.value.referencePath ?: identity.pendingReferencePath(),
                        referenceMime = _state.value.referenceMime.ifBlank { identity.pendingReferenceMime() },
                    )
                    refreshPendingState(activeId = null)
                    _state.value = _state.value.copy(checkoutStage = "در انتظار پرداخت امن کافه‌بازار…")
                    onReady(prepared)
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        checkoutStage = null,
                        error = humanError(it, "آماده‌سازی پرداخت انجام نشد."),
                    )
                }
        }
    }

    fun purchaseFlowStarted(purchaseId: Long) {
        identity.markPendingPurchaseFlowStarted(purchaseId)
        refreshPendingState(activeId = null)
        _state.value = _state.value.copy(checkoutStage = "صفحه پرداخت کافه‌بازار باز شد…", error = null)
    }

    fun purchaseCancelled(purchaseId: Long) {
        val pending = identity.pendingPurchaseById(purchaseId)
        if (pending?.purchaseToken.isNullOrBlank()) identity.removePendingPurchase(purchaseId)
        refreshPendingState(activeId = null)
        _state.value = _state.value.copy(
            checkoutStage = null,
            error = "پرداخت لغو شد؛ مبلغی از شما کسر نشده است.",
        )
    }

    fun purchaseFailed(purchaseId: Long, message: String?) {
        val pending = identity.pendingPurchaseById(purchaseId)
        // Keep the receipt-recovery route when Bazaar's payment UI already opened.
        if (pending != null && !pending.flowStarted && pending.purchaseToken.isNullOrBlank()) {
            identity.removePendingPurchase(purchaseId)
        }
        refreshPendingState(activeId = null)
        _state.value = _state.value.copy(
            checkoutStage = null,
            error = message?.takeIf { it.isNotBlank() } ?: "پرداخت بازار انجام نشد.",
        )
    }

    fun showError(message: String) {
        _state.value = _state.value.copy(checkoutStage = null, error = message)
    }

    fun verifyPurchase(prepared: PreparePurchaseResponse, purchase: PurchaseInfo, onVerified: () -> Unit) {
        identity.savePendingPurchaseReceipt(prepared.purchaseId, purchase.purchaseToken, purchase.orderId)
        refreshPendingState(activeId = prepared.purchaseId)
        viewModelScope.launch {
            _state.value = _state.value.copy(checkoutStage = "در حال تأیید خرید روی سرور…", error = null)
            runCatching {
                api.verifyPurchase(
                    identity.token(),
                    VerifyPurchaseRequest(
                        purchaseId = prepared.purchaseId,
                        purchaseToken = purchase.purchaseToken,
                        orderId = purchase.orderId,
                        developerPayload = purchase.payload.ifBlank { prepared.payload },
                    ),
                ).also { check(it.success && it.verified) }
            }.onSuccess { confirmation ->
                identity.removeDuplicateReceiptPendings(
                    keepId = prepared.purchaseId,
                    productId = prepared.productId,
                    payload = purchase.payload,
                    purchaseToken = purchase.purchaseToken,
                )
                refreshPendingState(activeId = prepared.purchaseId)
                _state.value = _state.value.copy(checkoutStage = "پرداخت تأیید شد؛ آماده‌سازی ساخت…")
                if (confirmation.needsConsume) {
                    onVerified()
                } else {
                    _state.value = _state.value.copy(checkoutStage = null)
                    val saved = identity.pendingPurchaseById(prepared.purchaseId)
                    if (saved != null) generate(saved.postId, saved.purchaseId)
                    else showError("برای مشاهده نتیجه، تصاویر من را بررسی کن.")
                }
            }.onFailure {
                _state.value = _state.value.copy(
                    checkoutStage = null,
                    error = humanError(it, "تأیید سروری خرید بازار ناموفق بود."),
                )
            }
        }
    }

    fun verifyRecoveredPurchase(pending: PendingAiPurchase, purchase: PurchaseInfo, onVerified: () -> Unit) {
        verifyPurchase(
            PreparePurchaseResponse(true, pending.purchaseId, pending.productId, pending.payload),
            purchase,
            onVerified,
        )
    }

    // A saved Bazaar receipt is not evidence that consumption is still required.
    // Ask the authenticated server first. Only the matching paid credit may resume.
    fun resumePurchase(pending: PendingAiPurchase, onBillingRequired: (Boolean) -> Unit) {
        val ui = _state.value
        if (ui.checkoutStage != null || ui.generating || ui.reconciling || ui.referencePreparing) return
        _state.value = ui.copy(checkoutStage = "در حال بررسی اعتبار خرید قبلی…", error = null)
        viewModelScope.launch {
            val status = runCatching { api.purchaseStatus(identity.token(), pending.purchaseId) }
                .getOrElse {
                    showError(humanError(it, "بررسی خرید انجام نشد. پرداخت را تکرار نکن."))
                    return@launch
                }
            val local = identity.pendingPurchaseById(pending.purchaseId)
            if (local?.postId != pending.postId && !status.completed) {
                showError("وضعیت خرید تغییر کرده. تصاویر من را بررسی کن.")
                return@launch
            }
            when (resumeRoute(status, pending.purchaseId, pending.postId)) {
                ResumeRoute.RESULT -> applyPurchaseStatus(pending, status)
                ResumeRoute.WAIT -> reconcileAmbiguousGeneration(pending)
                ResumeRoute.HOLD -> {
                    rememberHold(pending.purchaseId, status.storageRetryId)
                    holdForReview(pending.purchaseId)
                }
                ResumeRoute.GENERATE -> {
                    _state.value = _state.value.copy(checkoutStage = null)
                    // generate performs a second status check before uploading the photo.
                    generate(pending.postId, pending.purchaseId)
                }
                ResumeRoute.VERIFY, ResumeRoute.CONSUME -> {
                    _state.value = _state.value.copy(checkoutStage = null)
                    onBillingRequired(status.status == "verified")
                }
                ResumeRoute.STOP -> showError("مجوز ادامه خرید ${pending.purchaseId} تأیید نشد. دوباره پرداخت نکن. نتیجه را بررسی کن.")
            }
        }
    }

    fun verifyStoredReceipt(pending: PendingAiPurchase, onVerified: () -> Unit) {
        val token = pending.purchaseToken
        if (token.isNullOrBlank()) {
            _state.value = _state.value.copy(error = "رسید خرید قبلی کامل نیست؛ بازیابی از کافه‌بازار را امتحان کنید.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(checkoutStage = "در حال بازیابی و تأیید خرید قبلی…", error = null)
            runCatching {
                api.verifyPurchase(
                    identity.token(),
                    VerifyPurchaseRequest(
                        purchaseId = pending.purchaseId,
                        purchaseToken = token,
                        orderId = pending.orderId.orEmpty(),
                        developerPayload = pending.payload,
                    ),
                ).also { check(it.success && it.verified) }
            }.onSuccess { confirmation ->
                _state.value = _state.value.copy(checkoutStage = "خرید قبلی تأیید شد؛ ادامه ساخت…")
                if (confirmation.needsConsume) {
                    onVerified()
                } else {
                    _state.value = _state.value.copy(checkoutStage = null)
                    val saved = identity.pendingPurchaseById(pending.purchaseId)
                    if (saved != null) generate(saved.postId, saved.purchaseId)
                    else showError("برای مشاهده نتیجه، تصاویر من را بررسی کن.")
                }
            }.onFailure {
                _state.value = _state.value.copy(
                    checkoutStage = null,
                    error = humanError(it, "بازیابی خرید قبلی ناموفق بود."),
                )
            }
        }
    }

    fun confirmConsumed(
        pending: PendingAiPurchase,
        purchaseToken: String,
        onReadyToGenerate: () -> Unit,
        onFailure: (() -> Unit)? = null,
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(checkoutStage = "در حال نهایی‌کردن خرید…", error = null)
            var last: Throwable? = null
            repeat(5) { attempt ->
                val result = runCatching {
                    api.confirmConsumed(
                        identity.token(),
                        ConsumedPurchaseRequest(pending.purchaseId, purchaseToken),
                    ).also { check(it.success && it.consumed) }
                }
                if (result.isSuccess) {
                    refreshPendingState(activeId = pending.purchaseId)
                    _state.value = _state.value.copy(checkoutStage = null)
                    onReadyToGenerate()
                    return@launch
                }
                last = result.exceptionOrNull()
                if ((last as? HttpException)?.code() == 502) {
                    showError(humanError(last ?: Exception(), "تأیید خرید در دسترس نیست. پرداخت را تکرار نکن."))
                    onFailure?.invoke()
                    return@launch
                }
                if (attempt < 4) delay(650L * (attempt + 1))
            }
            _state.value = _state.value.copy(
                checkoutStage = null,
                error = humanError(last ?: Exception(), "تأیید نهایی خرید هنوز کامل نشده است."),
            )
            onFailure?.invoke()
        }
    }

    fun checkPurchaseResult(pending: PendingAiPurchase) {
        val ui = _state.value
        if (ui.checkoutStage != null || ui.generating || ui.reconciling) return
        _state.value = ui.copy(reconciling = true, generationPostId = pending.postId,
            checkoutStage = "در حال بررسی نتیجه روی سرور…", error = null)
        viewModelScope.launch {
            val result = runCatching { api.purchaseStatus(identity.token(), pending.purchaseId) }
            val status = result.getOrNull()
            val message = if (status == null) {
                humanError(result.exceptionOrNull() ?: Exception(), "بررسی وضعیت سفارش انجام نشد.")
            } else if (!status.success || status.purchaseId != pending.purchaseId || status.postId != pending.postId) {
                "وضعیت این سفارش قابل تأیید نیست. پرداخت را تکرار نکن."
            } else {
                if (applyPurchaseStatus(pending, status)) return@launch
                when (resumeRoute(status, pending.purchaseId, pending.postId)) {
                    ResumeRoute.WAIT -> "ساخت هنوز در حال انجام است. کمی بعد نتیجه را بررسی کن."
                    ResumeRoute.GENERATE -> "اعتبار خرید آماده است. با «ادامه بدون پرداخت مجدد» ساخت را شروع کن."
                    ResumeRoute.HOLD -> status.errorMessage.orEmpty().ifBlank { "ذخیره تصویر نیاز به بررسی دارد." }
                    ResumeRoute.VERIFY, ResumeRoute.CONSUME -> "تأیید پرداخت کامل نشده. خرید قبلی را پیگیری کن."
                    else -> status.errorMessage.orEmpty().ifBlank { "تصاویر من را بررسی کن. دوباره پرداخت نکن." }
                }
            }
            _state.value = _state.value.copy(reconciling = false, generationPostId = null, checkoutStage = null, error = message)
        }
    }

    private fun rememberHold(id: Long, retryId: Long) {
        _state.value = _state.value.copy(storageHolds = _state.value.storageHolds + (id to retryId))
    }

    private fun holdForReview(id: Long) {
        rememberHold(id, _state.value.storageHolds[id] ?: 0L)
        _state.value = _state.value.copy(
            generating = false, reconciling = false,
            generationPostId = null, checkoutStage = null,
            error = "ذخیره تصویر کامل نشد. ابتدا نتیجه همین خرید را بررسی کن. شماره خرید $id",
        )
    }

    fun generate(postId: Long, purchaseId: Long) {
        val ui = _state.value
        if (ui.generating || ui.checkoutStage != null || ui.reconciling) return
        val pending = identity.pendingPurchaseById(purchaseId)
        if (pending == null || pending.postId != postId) {
            _state.value = _state.value.copy(error = "این خرید برای پرامپت دیگری ثبت شده است و برای تصویر فعلی قابل استفاده نیست.")
            return
        }
        val path = pending.referencePath ?: _state.value.referencePath ?: identity.pendingReferencePath()
        if (path.isNullOrBlank() || !File(path).exists()) {
            _state.value = _state.value.copy(error = "عکس مرجع مربوط به این خرید پیدا نشد؛ پرداخت شما محفوظ است.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(checkoutStage = "در حال بررسی وضعیت ساخت…")
            // First ask the server. If a timed-out request already completed, never generate twice.
            val preflight = runCatching { api.purchaseStatus(identity.token(), purchaseId) }.getOrNull()
            if (preflight == null || !preflight.success || preflight.purchaseId != purchaseId || preflight.postId != postId) {
                showError("وضعیت خرید تأیید نشد. فقط نتیجه را بررسی کن. شماره خرید $purchaseId")
                return@launch
            }
            if (applyPurchaseStatus(pending, preflight)) return@launch
            if (preflight.storageHeld) {
                holdForReview(purchaseId)
                return@launch
            }
            if (preflight.status == "generating") {
                reconcileAmbiguousGeneration(pending)
                return@launch
            }

            if (!preflight.paid || !preflight.canGenerate || preflight.status !in setOf("consumed", "generation_failed") ||
                storageFailure(preflight.errorMessage.orEmpty())) {
                if (storageFailure(preflight.errorMessage.orEmpty())) holdForReview(purchaseId)
                else showError(preflight.errorMessage.orEmpty().ifBlank { "مجوز ساخت تأیید نشد. شماره خرید $purchaseId" })
                return@launch
            }

            _state.value = _state.value.copy(
                generating = true,
                reconciling = false,
                checkoutStage = null,
                error = null,
                resultUrl = null,
                resultPostId = null,
                generationPostId = postId,
                activePurchaseId = purchaseId,
            )
            runCatching {
                withContext(Dispatchers.IO) {
                    val file = File(path)
                    val mime = pending.referenceMime.ifBlank {
                        _state.value.referenceMime.ifBlank { identity.pendingReferenceMime() }
                    }
                    api.generate(
                        token = identity.token(),
                        postId = postId.toString().toRequestBody("text/plain".toMediaTypeOrNull()),
                        purchaseId = purchaseId.toString().toRequestBody("text/plain".toMediaTypeOrNull()),
                        referenceImage = MultipartBody.Part.createFormData(
                            "reference_image",
                            file.name,
                            file.asRequestBody(mime.toMediaTypeOrNull()),
                        ),
                    )
                }
            }.onSuccess { response ->
                if (!response.success || response.imageUrl.isNullOrBlank()) {
                    reconcileAmbiguousGeneration(pending)
                    return@onSuccess
                }
                recordReady(response.generationId)
                identity.removePendingPurchase(purchaseId)
                _state.value = _state.value.copy(
                    generating = false,
                    reconciling = false,
                    resultUrl = response.imageUrl,
                    resultPostId = postId,
                    generationPostId = null,
                    profile = response.profile ?: _state.value.profile,
                    activePurchaseId = null,
                    pendingPurchases = identity.recoverablePendingPurchases(),
                    error = null,
                )
                loadHistory()
            }.onFailure { error ->
                // A timeout / dropped connection does not mean generation failed. A 409
                // can also simply mean the first request is still running on the server.
                // Reconcile with the authoritative server state instead of surfacing a
                // false failure or starting another paid flow.
                val httpCode = (error as? HttpException)?.code()
                if (httpCode == 500 || httpCode == 422) {
                    val message = humanError(error, "نتیجه دریافت نشد. شماره خرید $purchaseId")
                    if (storageFailure(message)) {
                        holdForReview(purchaseId)
                        refreshPendingPurchase(pending)
                    }
                    else _state.value = _state.value.copy(generating = false, generationPostId = null, checkoutStage = null, error = message)
                    return@onFailure
                }
                if (isAmbiguousNetworkFailure(error) || httpCode in setOf(408, 409, 499, 504, 520, 522, 524)) {
                    reconcileAmbiguousGeneration(pending)
                } else {
                    _state.value = _state.value.copy(
                        generating = false,
                        reconciling = false,
                        activePurchaseId = purchaseId,
                        generationPostId = null,
                        pendingPurchases = identity.recoverablePendingPurchases(),
                        error = humanError(
                            error,
                            "ساخت تصویر انجام نشد؛ پرداخت شما محفوظ است و می‌توانید دوباره تلاش کنید.",
                        ),
                    )
                }
            }
        }
    }

    private var historyRequest = 0L

    fun loadHistory() {
        val token = identity.token()
        if (token.isBlank()) return
        val request = ++historyRequest
        viewModelScope.launch {
            _state.value = _state.value.copy(profileLoading = true)
            runCatching { api.history(token).also { check(it.success) } }
                .onSuccess { response ->
                    if (request != historyRequest) return@onSuccess
                    val ready = response.items.filter { !it.imageUrl.isNullOrBlank() }
                    recordReady(ready.maxOfOrNull { it.id } ?: 0L, baseline = true)
                    _state.value = _state.value.copy(
                        profileLoading = false,
                        historyFailed = false,
                        history = response.items,
                        profile = response.profile,
                    )
                }
                .onFailure {
                    if (request == historyRequest) _state.value = _state.value.copy(profileLoading = false, historyFailed = true)
                }
        }
    }

    private suspend fun reconcileAmbiguousGeneration(pending: PendingAiPurchase) {
        _state.value = _state.value.copy(
            generating = false,
            reconciling = true,
            checkoutStage = "ساخت روی سرور ادامه دارد؛ نتیجه به‌صورت خودکار بررسی می‌شود…",
            error = null,
            generationPostId = pending.postId,
            activePurchaseId = pending.purchaseId,
        )

        // Provider generation can take well over a minute. Keep polling the small
        // status endpoint instead of giving up after ~16 seconds and leaving the user
        // with a misleading ambiguous-result message.
        repeat(90) { attempt ->
            val status = runCatching { api.purchaseStatus(identity.token(), pending.purchaseId) }.getOrNull()
            if (status != null) {
                if (applyPurchaseStatus(pending, status)) return
                if (status.storageHeld) {
                    holdForReview(pending.purchaseId)
                    return
                }

                when (status.status) {
                    "generation_failed" -> {
                        _state.value = _state.value.copy(
                            reconciling = false,
                            checkoutStage = null,
                            generationPostId = null,
                            activePurchaseId = pending.purchaseId,
                            error = status.errorMessage.ifBlank { "ساخت قبلی کامل نشد؛ بدون پرداخت مجدد دوباره تلاش کنید." },
                        )
                        return
                    }
                    "consumed" -> {
                        _state.value = _state.value.copy(
                            reconciling = false, checkoutStage = null, generationPostId = null,
                            error = "نتیجه ساخت هنوز تأیید نشده. درخواست مجدد ارسال نشد. ابتدا نتیجه را بررسی کن.",
                        )
                        return
                    }
                    "used" -> {
                        _state.value = _state.value.copy(
                            reconciling = false,
                            checkoutStage = null,
                            generationPostId = null,
                            error = if (status.imageUrl.isBlank()) "ساخت پایان یافته است؛ خروجی را در «تصاویر من» بررسی کنید." else null,
                        )
                        loadHistory()
                        return
                    }
                }
            }

            if (attempt < 89) {
                delay(if (attempt < 14) 2_000L else 3_000L)
            }
        }

        _state.value = _state.value.copy(
            reconciling = false,
            checkoutStage = null,
            generationPostId = null,
            error = "ساخت هنوز روی سرور در حال انجام است. پرداخت دوباره لازم نیست؛ کمی بعد «بررسی نتیجه» یا «ادامه بدون پرداخت مجدد» را بزنید.",
        )
    }

    private fun applyPurchaseStatus(
        pending: PendingAiPurchase,
        status: PurchaseStatusResponse,
        showMissingCompletedError: Boolean = true,
        surfaceCompletedResult: Boolean = true,
    ): Boolean {
        if (status.postId != 0L && status.postId != pending.postId) return false

        if (status.purchaseId != pending.purchaseId || !status.success) return false
        val local = identity.pendingPurchaseById(pending.purchaseId)
        if (local != null && local.postId != pending.postId) return false
        if (status.storageHeld || (status.status == "generation_failed" && storageFailure(status.errorMessage.orEmpty()))) {
            rememberHold(pending.purchaseId, status.storageRetryId)
            if (surfaceCompletedResult && _state.value.checkoutStage == null && !_state.value.generating) {
                holdForReview(pending.purchaseId)
            }
            return false
        }
        if (pending.purchaseId in _state.value.storageHolds && (status.completed || status.status == "consumed")) {
            _state.value = _state.value.copy(storageHolds = _state.value.storageHolds - pending.purchaseId)
        }

        identity.refreshPendingPromptMetadata(
            id = pending.purchaseId,
            title = status.promptTitle,
            imageUrl = status.promptImageUrl,
        )

        if (status.completed && status.imageUrl.isNotBlank()) {
            recordReady(status.generationId)
            identity.removePendingPurchase(pending.purchaseId)
            _state.value = if (surfaceCompletedResult) {
                _state.value.copy(
                    generating = false,
                    reconciling = false,
                    checkoutStage = null,
                    resultUrl = status.imageUrl,
                    resultPostId = pending.postId,
                    generationPostId = null,
                    profile = status.profile ?: _state.value.profile,
                    activePurchaseId = null,
                    pendingPurchases = identity.recoverablePendingPurchases(),
                    error = null,
                )
            } else {
                _state.value.copy(
                    generationPostId = if (_state.value.generationPostId == pending.postId) null else _state.value.generationPostId,
                    activePurchaseId = null,
                    pendingPurchases = identity.recoverablePendingPurchases(),
                )
            }
            loadHistory()
            return true
        }

        if (status.status == "superseded") {
            identity.removePendingPurchase(pending.purchaseId)
            _state.value = _state.value.copy(
                generating = false,
                reconciling = false,
                checkoutStage = null,
                generationPostId = if (_state.value.generationPostId == pending.postId) null else _state.value.generationPostId,
                activePurchaseId = null,
                pendingPurchases = identity.recoverablePendingPurchases(),
            )
            return false
        }

        // A used purchase can never be continued, even if an old/missing generation row
        // prevents imageUrl from being returned. Never keep it as a fake "previous prompt".
        if (status.status == "used") {
            identity.removePendingPurchase(pending.purchaseId)
            _state.value = _state.value.copy(
                generating = false,
                reconciling = false,
                checkoutStage = null,
                generationPostId = if (_state.value.generationPostId == pending.postId) null else _state.value.generationPostId,
                activePurchaseId = null,
                pendingPurchases = identity.recoverablePendingPurchases(),
                error = if (showMissingCompletedError && status.imageUrl.isBlank()) {
                    "ساخت قبلی پایان یافته است و دیگر خرید نیمه‌تمام محسوب نمی‌شود. خروجی را در «تصاویر من» بررسی کنید."
                } else _state.value.error,
            )
            if (status.imageUrl.isNotBlank()) loadHistory()
            return status.imageUrl.isNotBlank()
        }

        refreshPendingState(activeId = pending.purchaseId)
        return false
    }

    private fun syncPendingPurchasesSilently() {
        val pending = identity.recoverablePendingPurchases()
        if (pending.isEmpty()) return
        viewModelScope.launch {
            pending.take(20).forEach { purchase ->
                val status = runCatching { api.purchaseStatus(identity.token(), purchase.purchaseId) }.getOrNull()
                if (status != null) {
                    identity.refreshPendingPromptMetadata(
                        id = purchase.purchaseId,
                        title = status.promptTitle,
                        imageUrl = status.promptImageUrl,
                    )
                    if (status.status == "used" || status.status == "superseded" || (status.completed && status.imageUrl.isNotBlank())) {
                        if (status.imageUrl.isNotBlank()) {
                            recordReady(status.generationId)
                            loadHistory()
                        }
                        identity.removePendingPurchase(purchase.purchaseId)
                    }
                }
            }
            refreshPendingState(activeId = null)
        }
    }

    private fun refreshPendingState(activeId: Long?) {
        _state.value = _state.value.copy(
            pendingPurchases = identity.recoverablePendingPurchases(),
            activePurchaseId = activeId,
        )
    }

    private fun isAmbiguousNetworkFailure(error: Throwable): Boolean {
        if (error is SocketTimeoutException) return true
        if (error is IOException) return true
        val raw = error.message.orEmpty().lowercase()
        return raw.contains("timeout") || raw.contains("timed out") || raw.contains("connection reset") || raw.contains("unexpected end of stream")
    }

    private fun humanError(error: Throwable, fallback: String): String {
        val http = error as? HttpException
        val code = http?.code()
        val raw = error.message.orEmpty()
        val serverMessage = runCatching {
            val body = http?.response()?.errorBody()?.string().orEmpty()
            if (body.isBlank()) null else JSONObject(body).optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
        val combined = ((serverMessage ?: "") + " " + raw).lowercase()
        return when {
            code == 502 && serverMessage.orEmpty().contains("بازار") -> "پاسخ معتبر از بازار دریافت نشد. پرداخت را تکرار نکن. کمی بعد وضعیت خرید را بررسی کن."
            combined.contains("pre-consume quota") || combined.contains("remaining user quota") || combined.contains("required pre-consume quota") || combined.contains("insufficient balance") || combined.contains("هیچ مسیر سازگار") || combined.contains("chat multimodal") || combined.contains("images/edits") -> "سیستم ساخت تصویر موقتاً با مشکل روبه‌رو شده است. اعتبار شما محفوظ است و از بخش پروفایل می‌توانید اعتبار باقی‌مانده را ببینید و بعداً دوباره تلاش کنید."
            code == 401 || raw.contains("401") -> "نشست برنامه منقضی شده است. برنامه را دوباره باز کنید."
            code == 402 || raw.contains("402") -> serverMessage ?: "پرداخت این درخواست کامل یا معتبر نشده است."
            code == 403 -> serverMessage ?: "اجازه انجام این درخواست تأیید نشد. تنظیمات حساب یا خرید را بررسی کنید."
            code == 409 && (serverMessage.orEmpty() + raw).contains("used", ignoreCase = true) -> "این خرید قبلاً برای یک ساخت استفاده شده است. نتیجه را بررسی کنید."
            code == 409 -> serverMessage ?: "$fallback چند ثانیه دیگر دوباره تلاش کنید."
            code == 413 -> "حجم عکس بیشتر از حد مجاز است. یک تصویر کم‌حجم‌تر انتخاب کنید."
            code == 503 -> serverMessage ?: "سرویس ساخت تصویر موقتاً در دسترس نیست. کمی بعد دوباره امتحان کنید."
            raw.contains("Unable to resolve host", ignoreCase = true) -> "اتصال اینترنت برقرار نیست. اینترنت را بررسی کنید."
            !serverMessage.isNullOrBlank() -> serverMessage
            raw.isNotBlank() -> "$fallback\n$raw"
            else -> fallback
        }
    }
}

private class AiAppIdentity(context: Context) {
    private val prefs = context.getSharedPreferences("promptall_image_search", Context.MODE_PRIVATE)
    private val pendingKey = "ai_pending_purchases_v2"

    fun installationId(): String {
        val current = prefs.getString("installation_id", null)
        if (!current.isNullOrBlank()) return current
        return UUID.randomUUID().toString().also { prefs.edit().putString("installation_id", it).apply() }
    }

    fun installSecret(): String {
        val current = prefs.getString("ai_install_secret", null)
        if (!current.isNullOrBlank()) return current
        return (UUID.randomUUID().toString() + UUID.randomUUID().toString()).also {
            prefs.edit().putString("ai_install_secret", it).apply()
        }
    }

    fun token(): String = prefs.getString("ai_app_token", "").orEmpty()
    fun saveToken(value: String) = prefs.edit().putString("ai_app_token", value).apply()

    fun savePendingReference(path: String, mime: String) {
        prefs.edit().putString("ai_reference_path", path).putString("ai_reference_mime", mime).apply()
    }
    fun pendingReferencePath(): String? = prefs.getString("ai_reference_path", null)
    fun pendingReferenceMime(): String = prefs.getString("ai_reference_mime", "image/jpeg").orEmpty().ifBlank { "image/jpeg" }
    fun clearPendingReference() = prefs.edit().remove("ai_reference_path").remove("ai_reference_mime").apply()

    fun savePendingPurchase(
        id: Long,
        post: PromptDto,
        productId: String,
        payload: String,
        referencePath: String?,
        referenceMime: String,
    ) {
        val list = allPendingPurchases().filterNot { it.purchaseId == id }.toMutableList()
        list += PendingAiPurchase(
            purchaseId = id,
            postId = post.id,
            productId = productId,
            payload = payload,
            purchaseToken = null,
            orderId = null,
            // Keep the prepared request recoverable immediately. The old false value
            // could be purged by recoverablePendingPurchases() before Bazaar opened.
            flowStarted = true,
            createdAt = System.currentTimeMillis(),
            referencePath = referencePath,
            referenceMime = referenceMime,
            promptTitle = post.title,
            promptText = post.promptText,
            promptImageUrl = post.image.url,
            promptImageWidth = post.image.width,
            promptImageHeight = post.image.height,
            categoryName = post.categoryName,
            categorySlug = post.categorySlug,
        )
        savePendingList(list)
    }

    fun markPendingPurchaseFlowStarted(id: Long) = updatePurchase(id) { it.copy(flowStarted = true) }
    fun savePendingPurchaseReceipt(id: Long, purchaseToken: String, orderId: String) =
        updatePurchase(id) { it.copy(purchaseToken = purchaseToken, orderId = orderId, flowStarted = true) }

    fun replacePendingPurchase(
        id: Long,
        post: PromptDto,
        referencePath: String?,
        referenceMime: String,
    ) = updatePurchase(id) { current ->
        current.copy(
            postId = post.id,
            referencePath = referencePath ?: current.referencePath,
            referenceMime = referenceMime.ifBlank { current.referenceMime },
            promptTitle = post.title,
            promptText = post.promptText,
            promptImageUrl = post.image.url,
            promptImageWidth = post.image.width,
            promptImageHeight = post.image.height,
            categoryName = post.categoryName,
            categorySlug = post.categorySlug,
        )
    }

    fun refreshPendingPromptMetadata(id: Long, title: String, imageUrl: String) = updatePurchase(id) { current ->
        current.copy(
            promptTitle = title.ifBlank { current.promptTitle },
            promptImageUrl = imageUrl.ifBlank { current.promptImageUrl },
        )
    }

    fun pendingPurchaseById(id: Long): PendingAiPurchase? = recoverablePendingPurchases().firstOrNull { it.purchaseId == id }

    fun recoverablePendingPurchases(): List<PendingAiPurchase> {
        migrateLegacyIfNeeded()
        val all = allPendingPurchases()
        val valid = all.filter { it.purchaseToken?.isNotBlank() == true || it.flowStarted }
        if (valid.size != all.size) savePendingList(valid)
        return valid.sortedByDescending { it.createdAt }
    }

    fun removePendingPurchase(id: Long) {
        savePendingList(allPendingPurchases().filterNot { it.purchaseId == id })
    }

    fun removeDuplicateReceiptPendings(
        keepId: Long,
        productId: String,
        payload: String,
        purchaseToken: String,
    ) {
        val normalizedPayload = payload.trim()
        val normalizedToken = purchaseToken.trim()
        val filtered = allPendingPurchases().filterNot { pending ->
            if (pending.purchaseId == keepId || pending.productId != productId) return@filterNot false
            val samePayload = normalizedPayload.isNotBlank() && pending.payload == normalizedPayload
            val sameToken = normalizedToken.isNotBlank() && pending.purchaseToken == normalizedToken
            samePayload || sameToken
        }
        savePendingList(filtered)
    }

    private fun updatePurchase(id: Long, block: (PendingAiPurchase) -> PendingAiPurchase) {
        savePendingList(allPendingPurchases().map { if (it.purchaseId == id) block(it) else it })
    }

    // Checkout reads the same snapshot several times before opening Bazaar.
    // Key by stored JSON so receipt updates and migrations invalidate it immediately.
    private var cachedPending: Pair<String, List<PendingAiPurchase>>? = null

    private fun allPendingPurchases(): List<PendingAiPurchase> {
        val raw = prefs.getString(pendingKey, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        cachedPending?.let { if (it.first == raw) return it.second }
        return runCatching {
            val array = JSONArray(raw)
            buildList<PendingAiPurchase> {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    val id = o.optLong("purchaseId")
                    val postId = o.optLong("postId")
                    val productId = o.optString("productId")
                    val payload = o.optString("payload")
                    if (id <= 0 || postId <= 0 || productId.isBlank() || payload.isBlank()) continue
                    add(
                        PendingAiPurchase(
                            purchaseId = id,
                            postId = postId,
                            productId = productId,
                            payload = payload,
                            purchaseToken = o.optString("purchaseToken").takeIf { it.isNotBlank() },
                            orderId = o.optString("orderId").takeIf { it.isNotBlank() },
                            flowStarted = o.optBoolean("flowStarted", false),
                            createdAt = o.optLong("createdAt", 0L),
                            referencePath = o.optString("referencePath").takeIf { it.isNotBlank() },
                            referenceMime = o.optString("referenceMime", "image/jpeg").ifBlank { "image/jpeg" },
                            promptTitle = o.optString("promptTitle"),
                            promptText = o.optString("promptText"),
                            promptImageUrl = o.optString("promptImageUrl"),
                            promptImageWidth = o.optInt("promptImageWidth", 1),
                            promptImageHeight = o.optInt("promptImageHeight", 1),
                            categoryName = o.optString("categoryName").takeIf { it.isNotBlank() },
                            categorySlug = o.optString("categorySlug").takeIf { it.isNotBlank() },
                        )
                    )
                }
            }
        }.getOrDefault(emptyList()).also { cachedPending = raw to it }
    }

    private fun savePendingList(list: List<PendingAiPurchase>) {
        val array = JSONArray()
        val snapshot = list.sortedByDescending { it.createdAt }.take(20)
        snapshot.forEach { p ->
            array.put(
                JSONObject().apply {
                    put("purchaseId", p.purchaseId)
                    put("postId", p.postId)
                    put("productId", p.productId)
                    put("payload", p.payload)
                    put("purchaseToken", p.purchaseToken ?: "")
                    put("orderId", p.orderId ?: "")
                    put("flowStarted", p.flowStarted)
                    put("createdAt", p.createdAt)
                    put("referencePath", p.referencePath ?: "")
                    put("referenceMime", p.referenceMime)
                    put("promptTitle", p.promptTitle)
                    put("promptText", p.promptText)
                    put("promptImageUrl", p.promptImageUrl)
                    put("promptImageWidth", p.promptImageWidth)
                    put("promptImageHeight", p.promptImageHeight)
                    put("categoryName", p.categoryName ?: "")
                    put("categorySlug", p.categorySlug ?: "")
                }
            )
        }
        val raw = array.toString()
        prefs.edit().putString(pendingKey, raw).apply()
        cachedPending = raw to snapshot
    }

    private fun migrateLegacyIfNeeded() {
        if (!prefs.getString(pendingKey, null).isNullOrBlank()) return
        val id = prefs.getLong("ai_purchase_id", 0L)
        val postId = prefs.getLong("ai_purchase_post", 0L)
        val productId = prefs.getString("ai_purchase_product", null).orEmpty()
        val payload = prefs.getString("ai_purchase_payload", null).orEmpty()
        if (id > 0 && postId > 0 && productId.isNotBlank() && payload.isNotBlank()) {
            savePendingList(
                listOf(
                    PendingAiPurchase(
                        purchaseId = id,
                        postId = postId,
                        productId = productId,
                        payload = payload,
                        purchaseToken = prefs.getString("ai_purchase_token", null)?.takeIf { it.isNotBlank() },
                        orderId = prefs.getString("ai_purchase_order", null)?.takeIf { it.isNotBlank() },
                        flowStarted = prefs.getBoolean("ai_purchase_flow_started", false),
                        createdAt = prefs.getLong("ai_purchase_created_at", System.currentTimeMillis()),
                        referencePath = prefs.getString("ai_purchase_reference_path", null)?.takeIf { it.isNotBlank() },
                        referenceMime = prefs.getString("ai_purchase_reference_mime", "image/jpeg").orEmpty().ifBlank { "image/jpeg" },
                    )
                )
            )
        }
        prefs.edit()
            .remove("ai_purchase_id").remove("ai_purchase_post").remove("ai_purchase_product")
            .remove("ai_purchase_payload").remove("ai_purchase_token").remove("ai_purchase_order")
            .remove("ai_purchase_flow_started").remove("ai_purchase_created_at")
            .remove("ai_purchase_reference_path").remove("ai_purchase_reference_mime")
            .apply()
    }
}


private enum class ResumeRoute { RESULT, WAIT, HOLD, GENERATE, VERIFY, CONSUME, STOP }

private fun resumeRoute(s: PurchaseStatusResponse, purchase: Long, post: Long): ResumeRoute = when {
    !s.success || purchase <= 0L || post <= 0L || s.purchaseId != purchase || s.postId != post -> ResumeRoute.STOP
    s.completed && !s.imageUrl.isNullOrBlank() -> ResumeRoute.RESULT
    s.completed || s.status == "used" || s.status == "superseded" -> ResumeRoute.STOP
    s.storageHeld || storageFailure(s.errorMessage.orEmpty()) -> ResumeRoute.HOLD
    s.generating || s.status == "generating" -> ResumeRoute.WAIT
    s.paid && s.canGenerate && (s.status == "consumed" || (s.status == "generation_failed" && s.retryable)) -> ResumeRoute.GENERATE
    s.status == "verified" && s.paid && !s.canGenerate -> ResumeRoute.CONSUME
    s.status == "prepared" && !s.paid && !s.canGenerate -> ResumeRoute.VERIFY
    else -> ResumeRoute.STOP
}

private fun storageFailure(message: String): Boolean =
        message.contains("ذخیره") && (message.contains("خروجی") || message.contains("تصویر")) &&
            (message.contains("ناموفق") || message.contains("نیاز به بررسی"))
