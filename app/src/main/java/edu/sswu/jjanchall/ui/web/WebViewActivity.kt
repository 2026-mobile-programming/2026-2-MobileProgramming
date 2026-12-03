package edu.sswu.jjanchall.ui.web

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import edu.sswu.jjanchall.R
import edu.sswu.jjanchall.databinding.ActivityWebViewBinding
import edu.sswu.jjanchall.util.applySystemBarsPadding
import edu.sswu.jjanchall.util.enableLightEdgeToEdge

/**
 * SETTING-05 웹 페이지 화면
 * 도움말·개인정보처리방침처럼 HTML로 만든 페이지를 앱 안에서 보여줘요.
 * - assets/web 안의 파일은 file:///android_asset/web/... 주소로 열어요.
 * - 웹 링크(http/https)는 앱 안에서 이어서 열고, 메일·전화 같은 링크는 다른 앱으로 넘겨요.
 */
class WebViewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWebViewBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLightEdgeToEdge()
        binding = ActivityWebViewBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        binding.appBar.tvAppBarTitle.setText(intent.getIntExtra(EXTRA_TITLE, R.string.app_name))
        binding.appBar.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        setupWebView()
        setupBackPress()

        // 화면 회전 등으로 다시 만들어지면 보던 페이지 그대로 복원
        if (savedInstanceState == null || binding.webView.restoreState(savedInstanceState) == null) {
            binding.webView.loadUrl(intent.getStringExtra(EXTRA_URL) ?: URL_HELP)
        }
    }

    private fun setupWebView() = with(binding.webView) {
        // 우리가 만든 페이지는 자바스크립트가 필요 없어서 꺼둬요 (보안상 기본값 유지)
        settings.javaScriptEnabled = false
        settings.allowFileAccess = false
        settings.builtInZoomControls = true
        settings.displayZoomControls = false

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return handleUrl(request.url)
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                binding.progress.setProgressCompat(newProgress, true)
                binding.progress.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
            }
        }
    }

    /** true를 돌려주면 WebView가 직접 열지 않아요 */
    private fun handleUrl(uri: Uri): Boolean {
        return when (uri.scheme) {
            "http", "https", "file" -> false
            else -> {
                // mailto:, tel: 등은 암시적 인텐트로 알맞은 앱에 맡겨요
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.web_no_app, Toast.LENGTH_SHORT).show()
                }
                true
            }
        }
    }

    // 뒤로 가기: 웹 페이지 기록이 있으면 이전 페이지로, 없으면 화면 닫기
    private fun setupBackPress() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.webView.canGoBack()) {
                    binding.webView.goBack()
                } else {
                    finish()
                }
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        binding.webView.saveState(outState)
    }

    override fun onDestroy() {
        binding.webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_URL = "extra_url"

        const val URL_HELP = "file:///android_asset/web/help.html"
        const val URL_PRIVACY = "file:///android_asset/web/privacy.html"

        fun newIntent(context: Context, @StringRes titleRes: Int, url: String): Intent =
            Intent(context, WebViewActivity::class.java)
                .putExtra(EXTRA_TITLE, titleRes)
                .putExtra(EXTRA_URL, url)
    }
}
