package com.linkdeck.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.IntentCompat
import com.linkdeck.app.ui.LinkDeckScreen
import com.linkdeck.app.ui.LinkViewModel
import com.linkdeck.app.ui.theme.LinkDeckTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LinkViewModel by viewModels()
    private var lastShareSignature: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lastShareSignature = savedInstanceState?.getString(KEY_LAST_SHARE)
        setContent {
            LinkDeckTheme {
                LinkDeckScreen(viewModel = viewModel, onOpenUrl = ::openExternalApp)
            }
        }
        handleShareIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_LAST_SHARE, lastShareSignature)
    }

    /**
     * 다른 앱의 '공유하기 → LinkDeck' 또는 '.txt 를 LinkDeck 으로 열기' 로 들어온 내용을 받는다.
     *  - 텍스트: EXTRA_TEXT(또는 HTML). 한 링크면 저장, 여러 링크/대화 형식이면 통째로 임포트.
     *  - 파일: EXTRA_STREAM / clipData / ACTION_VIEW 의 data URI 에 담긴 .txt 파일을 읽어 같은 파서로 임포트.
     */
    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val isShare = action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE
        val viewUri = if (action == Intent.ACTION_VIEW) intent.data?.takeIf { isDocumentUri(it) } else null
        if (!isShare && viewUri == null) return

        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val htmlText = intent.getStringExtra(Intent.EXTRA_HTML_TEXT).orEmpty()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        val payload = text.ifBlank { htmlText }

        val streamUris = collectStreamUris(intent, viewUri)
        val textUris = streamUris.filter { isTextLike(it) }
        if (payload.isBlank() && textUris.isEmpty()) {
            if (streamUris.isNotEmpty()) viewModel.showMessage("텍스트(.txt) 또는 LinkDeck 백업(.json) 파일을 가져올 수 있어요")
            return
        }

        val signature = payload + "\u0000" + subject + "\u0000" + textUris.joinToString(",")
        if (signature == lastShareSignature) return
        lastShareSignature = signature

        viewModel.handleShared(
            text = payload,
            subject = subject,
            uris = textUris,
            label = textUris.firstOrNull()?.let { displayName(it) },
        )
    }

    private fun collectStreamUris(intent: Intent, viewUri: Uri? = null): List<Uri> {
        val result = LinkedHashSet<Uri>()
        viewUri?.let { result.add(it) }
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { result.add(it) }
            }
        }
        when (intent.action) {
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.let { result.add(it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.forEach { result.add(it) }
            }
        }
        return result.toList()
    }

    private fun displayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    /** content:// · file:// 처럼 파일을 가리키는 URI 인지. (ACTION_VIEW 로 열려 온 경우) */
    private fun isDocumentUri(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        return scheme == "content" || scheme == "file"
    }

    private fun fileName(uri: Uri): String =
        (displayName(uri) ?: uri.lastPathSegment).orEmpty().lowercase()

    /**
     * 텍스트로 읽어 볼 만한 파일인지 (MIME 타입 또는 확장자).
     * 카카오톡·파일 관리자는 .txt 를 모든 형식(all), application/txt,
     * application/octet-stream, 또는 MIME 없이 보내는 경우가 있어 확장자로도 판별한다.
     */
    private fun isTextLike(uri: Uri): Boolean {
        val mime = runCatching { contentResolver.getType(uri) }.getOrNull().orEmpty().trim().lowercase()
        if (mime.startsWith("text/")) return true
        if (mime in GENERIC_TEXT_MIME_TYPES) return true
        // MIME 이 비었거나 */* 로 오는 경우에는 파일 이름의 확장자로 판단한다.
        val name = fileName(uri)
        return name.isNotBlank() && TEXT_EXTENSIONS.any { name.endsWith(it) }
    }

    /**
     * '외부 앱으로 열기'. 기기 기본 브라우저·유튜브·X 앱 등이 열리도록 ACTION_VIEW 로 보낸다.
     * 받을 앱이 없으면 Custom Tab → 다시 실패하면 아무것도 하지 않는다.
     */
    private fun openExternalApp(url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        val view = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { startActivity(view) }.isSuccess) return
        openInCustomTab(url)
    }

    /** Chrome Custom Tabs 로 열고, 실패하면 기본 브라우저로 넘긴다. */
    private fun openInCustomTab(url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        try {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setUrlBarHidingEnabled(true)
                .setStartAnimations(this, android.R.anim.slide_in_left, android.R.anim.fade_out)
                .setExitAnimations(this, android.R.anim.fade_in, android.R.anim.slide_out_right)
                .build()
                .launchUrl(this, uri)
        } catch (t: Throwable) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        }
    }

    companion object {
        private const val KEY_LAST_SHARE = "last_share_signature"
        private val GENERIC_TEXT_MIME_TYPES = setOf(
            "*/*",
            "application/octet-stream",
            "application/txt",
            "application/json",
            "application/x-empty",
        )
        private val TEXT_EXTENSIONS = listOf(".txt", ".md", ".csv", ".log", ".tsv", ".text", ".json")
    }
}
