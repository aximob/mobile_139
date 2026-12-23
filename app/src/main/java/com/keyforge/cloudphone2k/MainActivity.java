package com.keyforge.cloudphone2k;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * KEYFORGE · 移动云手机 2K 客户端
 * WebView 套壳 + document-start 注入 setGear:"2K"，进云机即真实 2K 串流。
 * targetSdk 34 (Android 14)。
 */
public class MainActivity extends Activity {

    // 云手机入口（登录 + 应用列表 + 进云机）
    private static final String HOME_URL = "https://cloud.139.com/#/cloudAppList";
    private WebView web;
    private ProgressBar bar;
    private String injectJs = "";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(Color.parseColor("#0b0f17"));

        web = new WebView(this);
        web.setId(View.generateViewId());
        RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        root.addView(web, lp);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        RelativeLayout.LayoutParams blp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 8);
        blp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        bar.setLayoutParams(blp);
        bar.setMax(100);
        root.addView(bar);

        setContentView(root);

        injectJs = readAsset("2k_inject.js");

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);           // localStorage.playerOptions 必须
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setAllowFileAccess(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMediaPlaybackRequiresUserGesture(false); // WebRTC 自动播放
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        // UA：去掉 wv 标记，伪装标准 Chrome，避免站点拒绝 WebView；保留 Android 以走移动版+安卓硬解
        String ua = s.getUserAgentString().replace("; wv", "");
        s.setUserAgentString(ua);

        // 第三方 Cookie（cmpassport SSO 需要）
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                inject();               // document-start 时机，早于云机 WS 建立
                bar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                inject();               // 幂等兜底
                bar.setVisibility(View.GONE);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                String host = u.getHost();
                // 仅放行 139/10086/cmpassport/5gjoy 域，外链交系统浏览器
                if (host != null && (host.endsWith("139.com") || host.endsWith("10086.cn")
                        || host.endsWith("cmpassport.com") || host.endsWith("5gjoy.com"))) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) {}
                return true;
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();       // 严格校验，中间人抓包时手动改 proceed
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                bar.setProgress(newProgress);
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                request.grant(request.getResources()); // getUserMedia 探测
            }
        });

        web.loadUrl(HOME_URL);
    }

    /** 注入 2K 脚本（幂等，脚本内有 __CP2K_BOOTED 守卫） */
    private void inject() {
        if (injectJs == null || injectJs.isEmpty()) return;
        web.evaluateJavascript(injectJs, (ValueCallback<String>) null);
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    // 返回键：优先回退页面，云机内则提示（不直接退出，防误断流）
    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
        } else {
            web.loadUrl("javascript:window.__cp2kForce&&window.__cp2kForce();void 0");
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }
}
