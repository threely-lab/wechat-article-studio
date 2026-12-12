package com.cue.articlepilot;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.Html;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.commonmark.node.Node;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int REQUEST_FILE_CHOOSER = 801;
    private static final int REQUEST_MARKDOWN_IMPORT = 802;
    private static final String PORTAL_URL = "https://mp.weixin.qq.com/";
    private static final int DESKTOP_VIEWPORT_WIDTH = 1280;
    private static final List<Extension> MARKDOWN_EXTENSIONS = Arrays.asList(
            StrikethroughExtension.create(), TablesExtension.create());
    private static final Parser MARKDOWN_PARSER = Parser.builder()
            .extensions(MARKDOWN_EXTENSIONS).build();
    private static final HtmlRenderer MARKDOWN_RENDERER = HtmlRenderer.builder()
            .extensions(MARKDOWN_EXTENSIONS).escapeHtml(true).sanitizeUrls(true).build();
    private static final int INK = Color.rgb(40, 43, 46);
    private static final int MUTED = Color.rgb(126, 131, 135);
    private static final int ACCENT = Color.rgb(232, 93, 67);
    private static final int CANVAS = Color.rgb(247, 246, 242);
    private static final int LINE = Color.rgb(235, 233, 228);

    private LinearLayout root;
    private FrameLayout pageHost;
    private LinearLayout editorPage;
    private LinearLayout portalPage;
    private LinearLayout appHeader;
    private LinearLayout bottomNavigation;
    private ImageView brandLogo;
    private TextView headerTitle;
    private TextView headerSubtitle;
    private TextView headerAction;
    private TextView navEditor;
    private TextView navPortal;
    private EditText articleInput;
    private WebView previewWebView;
    private WebView portalWebView;
    private ProgressBar portalProgress;
    private int previewRenderVersion = 0;
    private String activePreviewBaseUrl = "";
    private ValueCallback<Uri[]> filePathCallback;
    private boolean portalLoaded = false;
    private boolean portalVisible = false;
    private boolean markdownMode = false;
    private int selectedTemplate = 0;
    private final List<TextView> templateChoices = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(CANVAS);
        getWindow().setNavigationBarColor(CANVAS);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        buildLayout();
        showEditor();
        renderPreview();
    }

    private void buildLayout() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CANVAS);
        setContentView(root);
        applySystemBarInsets();

        buildHeader();
        pageHost = new FrameLayout(this);
        root.addView(pageHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        editorPage = buildEditorPage();
        portalPage = buildPortalPage();
        pageHost.addView(editorPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pageHost.addView(portalPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        portalPage.setVisibility(View.GONE);

        buildBottomNavigation();
    }

    private void applySystemBarInsets() {
        if (Build.VERSION.SDK_INT < 35) return;
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets safe = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        root.post(root::requestApplyInsets);
    }

    private void buildHeader() {
        appHeader = new LinearLayout(this);
        appHeader.setGravity(Gravity.CENTER_VERTICAL);
        appHeader.setPadding(dp(20), dp(10), dp(18), dp(8));
        appHeader.setBackgroundColor(CANVAS);
        root.addView(appHeader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(66)));

        brandLogo = new ImageView(this);
        brandLogo.setImageResource(R.drawable.ic_oa_logo);
        brandLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        appHeader.addView(brandLogo, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout titleGroup = new LinearLayout(this);
        titleGroup.setOrientation(LinearLayout.VERTICAL);
        titleGroup.setPadding(dp(11), 0, 0, 0);
        appHeader.addView(titleGroup, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        headerTitle = text("公众号排版助手", 16, INK, Typeface.BOLD);
        headerSubtitle = text("粘贴文章 · 选择样式 · 复制到编辑器", 11, MUTED, Typeface.NORMAL);
        titleGroup.addView(headerTitle);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(3);
        titleGroup.addView(headerSubtitle, subLp);

        headerAction = text("公众号网页", 12, ACCENT, Typeface.BOLD);
        headerAction.setGravity(Gravity.CENTER);
        headerAction.setPadding(dp(12), dp(9), dp(12), dp(9));
        headerAction.setBackground(roundRect(Color.WHITE, 14, 1, LINE));
        headerAction.setOnClickListener(v -> {
            if (portalVisible) {
                if (portalWebView != null) portalWebView.reload();
            } else {
                showPortal();
            }
        });
        appHeader.addView(headerAction, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
    }

    private LinearLayout buildEditorPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(10), dp(18), dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView intro = text("把文章，排得更好看。", 25, INK, Typeface.BOLD);
        content.addView(intro);
        TextView introSub = text("先在这里生成富文本，再粘贴进公众号图文编辑器。", 13, MUTED, Typeface.NORMAL);
        LinearLayout.LayoutParams introSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introSubLp.topMargin = dp(8);
        content.addView(introSub, introSubLp);

        LinearLayout desktopTip = new LinearLayout(this);
        desktopTip.setOrientation(LinearLayout.VERTICAL);
        desktopTip.setPadding(dp(13), dp(11), dp(13), dp(11));
        desktopTip.setBackground(roundRect(Color.rgb(255, 248, 238), 15, 1,
                Color.rgb(246, 230, 205)));
        LinearLayout.LayoutParams desktopTipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        desktopTipLp.topMargin = dp(14);
        content.addView(desktopTip, desktopTipLp);
        desktopTip.addView(text("公众号网页版提示", 13, Color.rgb(112, 78, 35), Typeface.BOLD));
        TextView desktopTipBody = text("默认显示电脑版布局并适配屏幕宽度，可用双指缩放；登录时请扫码。",
                11, Color.rgb(133, 109, 78), Typeface.NORMAL);
        LinearLayout.LayoutParams desktopTipBodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        desktopTipBodyLp.topMargin = dp(4);
        desktopTip.addView(desktopTipBody, desktopTipBodyLp);

        LinearLayout inputCard = card();
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(20);
        content.addView(inputCard, cardLp);

        LinearLayout inputHeaderRow = new LinearLayout(this);
        inputHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        inputCard.addView(inputHeaderRow);
        TextView inputLabel = text("文章内容", 15, INK, Typeface.BOLD);
        inputHeaderRow.addView(inputLabel, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView importButton = button("导入 Markdown", Color.rgb(255, 243, 239), ACCENT, 12);
        importButton.setPadding(dp(12), dp(9), dp(12), dp(9));
        importButton.setBackground(roundRect(Color.rgb(255, 243, 239), 12, 0, Color.TRANSPARENT));
        inputHeaderRow.addView(importButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        importButton.setOnClickListener(v -> chooseMarkdownFile());
        TextView inputHint = text("支持标题、段落、列表、链接与加粗；纯文本第一行作为标题", 12, MUTED, Typeface.NORMAL);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(5);
        inputCard.addView(inputHint, hintLp);

        articleInput = new EditText(this);
        articleInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        articleInput.setTextColor(INK);
        articleInput.setHintTextColor(Color.rgb(164, 167, 169));
        articleInput.setHint("粘贴或输入公众号文章……");
        articleInput.setGravity(Gravity.TOP | Gravity.START);
        articleInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        articleInput.setMinLines(6);
        articleInput.setMaxLines(10);
        articleInput.setPadding(dp(14), dp(13), dp(14), dp(13));
        articleInput.setBackground(roundRect(Color.rgb(250, 250, 249), 14, 1, LINE));
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = dp(14);
        inputCard.addView(articleInput, inputLp);

        TextView templateLabel = text("选择排版模板", 15, INK, Typeface.BOLD);
        LinearLayout.LayoutParams templateLabelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        templateLabelLp.topMargin = dp(18);
        inputCard.addView(templateLabel, templateLabelLp);

        HorizontalScrollView templateScroll = new HorizontalScrollView(this);
        templateScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"清爽留白", "醒目重点", "雅致阅读", "新闻简报", "温暖故事", "知识卡片"};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView choice = text(labels[i], 12, MUTED, Typeface.BOLD);
            choice.setGravity(Gravity.CENTER);
            choice.setPadding(dp(15), dp(11), dp(15), dp(11));
            choice.setBackground(roundRect(Color.rgb(250, 250, 249), 13, 1, LINE));
            LinearLayout.LayoutParams choiceLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
            choiceLp.rightMargin = dp(8);
            choices.addView(choice, choiceLp);
            templateChoices.add(choice);
            choice.setOnClickListener(v -> {
                selectedTemplate = index;
                updateTemplateChoices();
                renderPreview();
            });
        }
        templateScroll.addView(choices);
        LinearLayout.LayoutParams templateScrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        templateScrollLp.topMargin = dp(10);
        inputCard.addView(templateScroll, templateScrollLp);

        TextView previewButton = button("预览这个模板", Color.rgb(255, 241, 236), ACCENT, 14);
        LinearLayout.LayoutParams previewButtonLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        previewButtonLp.topMargin = dp(12);
        inputCard.addView(previewButton, previewButtonLp);
        previewButton.setOnClickListener(v -> {
            hideKeyboard();
            renderPreview();
            Toast.makeText(this, "预览已更新", Toast.LENGTH_SHORT).show();
        });

        LinearLayout previewCard = card();
        LinearLayout.LayoutParams previewCardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        previewCardLp.topMargin = dp(14);
        content.addView(previewCard, previewCardLp);
        LinearLayout previewTitleRow = new LinearLayout(this);
        previewTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        previewCard.addView(previewTitleRow);
        TextView previewTitle = text("排版预览", 15, INK, Typeface.BOLD);
        previewTitleRow.addView(previewTitle, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView templateBadge = text("整篇可滚动", 11, ACCENT, Typeface.BOLD);
        templateBadge.setPadding(dp(9), dp(6), dp(9), dp(6));
        templateBadge.setBackground(roundRect(Color.rgb(255, 243, 239), 10, 0, Color.TRANSPARENT));
        previewTitleRow.addView(templateBadge);

        previewWebView = new WebView(this);
        previewWebView.setBackgroundColor(Color.WHITE);
        previewWebView.setVerticalScrollBarEnabled(false);
        previewWebView.setHorizontalScrollBarEnabled(false);
        previewWebView.setNestedScrollingEnabled(false);
        WebSettings previewSettings = previewWebView.getSettings();
        previewSettings.setJavaScriptEnabled(true);
        previewSettings.setDefaultTextEncodingName("UTF-8");
        previewWebView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                String finishedUrl = url;
                view.evaluateJavascript("(function(){return Math.ceil(Math.max(document.body.scrollHeight,document.documentElement.scrollHeight)*window.devicePixelRatio);})()",
                        result -> {
                            if (finishedUrl == null || !finishedUrl.equals(activePreviewBaseUrl)) return;
                            try {
                                int contentHeight = (int) Math.ceil(Double.parseDouble(result.trim()));
                                if (contentHeight > 0 && view.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                                    LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
                                    if (Math.abs(params.height - contentHeight) > dp(2)) {
                                        params.height = contentHeight;
                                        view.setLayoutParams(params);
                                    }
                                }
                            } catch (Exception ignored) {
                                // Keep the initial preview height if the page cannot report its dimensions.
                            }
                        });
            }
        });
        LinearLayout.LayoutParams previewWebLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
        previewWebLp.topMargin = dp(12);
        previewCard.addView(previewWebView, previewWebLp);

        TextView copyButton = button("复制富文本", ACCENT, Color.WHITE, 15);
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        copyLp.topMargin = dp(16);
        content.addView(copyButton, copyLp);
        copyButton.setOnClickListener(v -> copyRichText());

        TextView openButton = button("打开公众号网页", Color.WHITE, INK, 14);
        openButton.setBackground(roundRect(Color.WHITE, 16, 1, LINE));
        LinearLayout.LayoutParams openLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        openLp.topMargin = dp(10);
        content.addView(openButton, openLp);
        openButton.setOnClickListener(v -> showPortal());

        TextView footer = text("粘贴时请使用编辑器里的“粘贴”操作。此版本不会自动发布文章。",
                11, MUTED, Typeface.NORMAL);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(dp(8), dp(13), dp(8), dp(4));
        content.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        updateTemplateChoices();
        return wrapScroll(scroll);
    }

    private LinearLayout buildPortalPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, 0, 0, 0);

        portalProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        portalProgress.setMax(100);
        portalProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        portalProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(241, 238, 233)));
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        progressLp.topMargin = 0;
        page.addView(portalProgress, progressLp);

        portalWebView = new WebView(this);
        portalWebView.setBackgroundColor(Color.WHITE);
        portalWebView.setVerticalScrollBarEnabled(true);
        portalWebView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings settings = portalWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        portalWebView.setInitialScale(desktopInitialScalePercent());
        settings.setLayoutAlgorithm(WebSettings.LayoutAlgorithm.NORMAL);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setDefaultTextEncodingName("UTF-8");
        settings.setUserAgentString(desktopUserAgent(settings.getUserAgentString()));
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(portalWebView, true);

        portalWebView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri == null ? "" : String.valueOf(uri.getScheme());
                if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) {
                    return false;
                }
                if (uri != null) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {
                        Toast.makeText(MainActivity.this, "无法打开此链接", Toast.LENGTH_SHORT).show();
                    }
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                if (portalProgress != null) {
                    portalProgress.setVisibility(View.VISIBLE);
                    portalProgress.setProgress(8);
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (portalProgress != null) {
                    portalProgress.setProgress(100);
                    portalProgress.postDelayed(() -> portalProgress.setVisibility(View.GONE), 250);
                }
                view.evaluateJavascript(desktopViewportScript(), null);
                CookieManager.getInstance().flush();
            }
        });
        portalWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (portalProgress != null) {
                    portalProgress.setProgress(newProgress);
                    if (newProgress < 100) portalProgress.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback,
                                             FileChooserParams fileChooserParams) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(intent, "选择图片或文件"), REQUEST_FILE_CHOOSER);
                } catch (Exception e) {
                    filePathCallback = null;
                    callback.onReceiveValue(null);
                    return false;
                }
                return true;
            }
        });

        page.addView(portalWebView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return page;
    }

    private void buildBottomNavigation() {
        bottomNavigation = new LinearLayout(this);
        bottomNavigation.setGravity(Gravity.CENTER);
        bottomNavigation.setOrientation(LinearLayout.HORIZONTAL);
        bottomNavigation.setPadding(dp(9), dp(7), dp(9), dp(8));
        bottomNavigation.setBackground(roundRect(Color.WHITE, 22, 1, LINE));
        LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(62));
        navLp.setMargins(dp(16), dp(4), dp(16), dp(10));
        root.addView(bottomNavigation, navLp);

        navEditor = text("排版工具", 14, INK, Typeface.BOLD);
        navEditor.setGravity(Gravity.CENTER);
        navEditor.setOnClickListener(v -> showEditor());
        bottomNavigation.addView(navEditor, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        navPortal = text("公众号网页", 14, MUTED, Typeface.BOLD);
        navPortal.setGravity(Gravity.CENTER);
        navPortal.setOnClickListener(v -> showPortal());
        bottomNavigation.addView(navPortal, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));
    }

    private void setBrowserChrome(boolean compact) {
        LinearLayout.LayoutParams headerLp = (LinearLayout.LayoutParams) appHeader.getLayoutParams();
        headerLp.height = dp(compact ? 48 : 66);
        appHeader.setLayoutParams(headerLp);
        appHeader.setPadding(dp(compact ? 14 : 20), dp(compact ? 4 : 10),
                dp(compact ? 14 : 18), dp(compact ? 4 : 8));
        ViewGroup.LayoutParams logoLp = brandLogo.getLayoutParams();
        logoLp.width = dp(compact ? 34 : 42);
        logoLp.height = dp(compact ? 34 : 42);
        brandLogo.setLayoutParams(logoLp);
        headerSubtitle.setVisibility(compact ? View.GONE : View.VISIBLE);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, compact ? 15 : 16);
        LinearLayout.LayoutParams actionLp = (LinearLayout.LayoutParams) headerAction.getLayoutParams();
        actionLp.height = dp(compact ? 34 : 38);
        headerAction.setLayoutParams(actionLp);
        headerAction.setPadding(dp(compact ? 9 : 12), dp(compact ? 7 : 9),
                dp(compact ? 9 : 12), dp(compact ? 7 : 9));
        LinearLayout.LayoutParams navLp = (LinearLayout.LayoutParams) bottomNavigation.getLayoutParams();
        navLp.height = dp(46);
        navLp.setMargins(dp(10), dp(2), dp(10), dp(4));
        bottomNavigation.setLayoutParams(navLp);
        bottomNavigation.setPadding(dp(6), dp(3), dp(6), dp(3));
    }

    private void showEditor() {
        portalVisible = false;
        editorPage.setVisibility(View.VISIBLE);
        portalPage.setVisibility(View.GONE);
        headerTitle.setText("公众号排版助手");
        headerSubtitle.setText("粘贴文章 · 选择样式 · 复制到编辑器");
        headerAction.setText("公众号网页");
        setBrowserChrome(false);
        updateNavSelection();
    }

    private void showPortal() {
        hideKeyboard();
        portalVisible = true;
        editorPage.setVisibility(View.GONE);
        portalPage.setVisibility(View.VISIBLE);
        headerTitle.setText("公众号平台");
        headerSubtitle.setText("扫码登录 · 浏览器内编辑");
        headerAction.setText("刷新网页");
        setBrowserChrome(true);
        updateNavSelection();
        if (!portalLoaded) {
            portalLoaded = true;
            portalWebView.loadUrl(PORTAL_URL);
        }
    }

    private void updateNavSelection() {
        if (navEditor == null || navPortal == null) return;
        styleNavigationTab(navEditor, !portalVisible);
        styleNavigationTab(navPortal, portalVisible);
    }

    private void styleNavigationTab(TextView tab, boolean selected) {
        tab.setTextColor(selected ? ACCENT : MUTED);
        tab.setBackground(roundRect(selected ? Color.rgb(255, 243, 239) : Color.TRANSPARENT,
                16, 0, Color.TRANSPARENT));
    }

    private void updateTemplateChoices() {
        for (int i = 0; i < templateChoices.size(); i++) {
            TextView item = templateChoices.get(i);
            boolean chosen = i == selectedTemplate;
            item.setTextColor(chosen ? ACCENT : MUTED);
            item.setBackground(roundRect(chosen ? Color.rgb(255, 243, 239) : Color.rgb(250, 250, 249),
                    13, 1, chosen ? Color.rgb(246, 207, 195) : LINE));
        }
    }

    private void renderPreview() {
        if (previewWebView == null) return;
        String raw = articleInput == null ? "" : articleInput.getText().toString();
        String fragment;
        if (raw.trim().isEmpty()) {
            fragment = makeArticleFragment(new Article("文章标题预览",
                    listOf("粘贴文章内容后，选择模板并点击预览。", "完成后复制富文本，切到公众号网页粘贴。")));
        } else {
            fragment = renderCurrentContent(raw);
        }
        String doc = "<!doctype html><html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><style>html,body{margin:0;padding:0;background:#fff}body{padding:22px 18px;font-family:-apple-system,BlinkMacSystemFont,'PingFang SC','Microsoft YaHei',sans-serif;color:#333;line-height:1.8;word-break:break-word}</style></head><body>"
                + fragment + "</body></html>";
        activePreviewBaseUrl = "https://preview.local/" + (++previewRenderVersion) + "/";
        previewWebView.loadDataWithBaseURL(activePreviewBaseUrl, doc, "text/html", "UTF-8", null);
    }

    private void copyRichText() {
        String raw = articleInput == null ? "" : articleInput.getText().toString();
        if (raw.trim().isEmpty()) {
            Toast.makeText(this, "请先粘贴或输入文章内容", Toast.LENGTH_SHORT).show();
            return;
        }
        String html = renderCurrentContent(raw);
        String plain = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().trim();
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newHtmlText("公众号排版内容", plain, html));
        Toast.makeText(this, "富文本已复制，切到公众号网页后长按粘贴", Toast.LENGTH_LONG).show();
    }

    private Article parseArticle(String raw) {
        String normalized = raw == null ? "" : raw.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalized.isEmpty()) return new Article("", new ArrayList<>());
        String title;
        String body;
        int newline = normalized.indexOf('\n');
        if (newline < 0) {
            title = normalized;
            body = "";
        } else {
            title = normalized.substring(0, newline).trim();
            body = normalized.substring(newline + 1).trim();
        }
        List<String> paragraphs = new ArrayList<>();
        if (!body.isEmpty()) {
            String[] blocks = body.split("\\n\\s*\\n");
            for (String block : blocks) {
                String cleaned = block.trim();
                if (!cleaned.isEmpty()) paragraphs.add(cleaned);
            }
        }
        return new Article(title, paragraphs);
    }

    private String renderCurrentContent(String raw) {
        if (!markdownMode) return makeArticleFragment(parseArticle(raw));
        Node document = MARKDOWN_PARSER.parse(raw);
        String markdownHtml = MARKDOWN_RENDERER.render(document);
        return "<section style=\"max-width:100%;\">" + styleMarkdownBlocks(markdownHtml)
                + "</section>";
    }

    private String styleMarkdownBlocks(String source) {
        String titleStyle;
        String subheadingStyle;
        String paragraphStyle;
        String quoteStyle;
        String linkColor = selectedTemplate == 2 ? "#49656b"
                : selectedTemplate == 3 ? "#426b88"
                : selectedTemplate == 4 ? "#8c654f"
                : selectedTemplate == 5 ? "#426c84" : "#e85d43";
        if (selectedTemplate == 0) {
            titleStyle = "margin:0 0 20px;text-align:center;font-size:24px;line-height:1.5;color:#25292c;";
            subheadingStyle = "margin:24px 0 12px;font-size:19px;line-height:1.5;color:#30383b;";
            paragraphStyle = "margin:0 0 18px;font-size:16px;line-height:1.95;color:#40464a;";
            quoteStyle = "margin:18px 0;padding:10px 14px;border-left:3px solid #e85d43;background:#fff8f5;color:#555;";
        } else if (selectedTemplate == 1) {
            titleStyle = "margin:0 0 20px;padding:10px 0 10px 14px;border-left:4px solid #e85d43;font-size:23px;line-height:1.5;color:#25292c;";
            subheadingStyle = "margin:22px 0 10px;padding-bottom:6px;border-bottom:1px solid #f1d4ca;font-size:19px;color:#34393c;";
            paragraphStyle = "margin:0 0 13px;padding:12px 14px;background:#fff6f3;border-left:3px solid #e85d43;border-radius:0 10px 10px 0;font-size:15px;line-height:1.9;color:#45494c;";
            quoteStyle = "margin:16px 0;padding:12px 14px;border-left:3px solid #e85d43;background:#fff1ec;color:#56504e;";
        } else if (selectedTemplate == 2) {
            titleStyle = "margin:0 0 22px;padding:0 0 14px;text-align:center;border-bottom:1px solid #d9e1df;font-size:23px;line-height:1.5;color:#35535a;";
            subheadingStyle = "margin:24px 0 12px;padding-left:10px;border-left:3px solid #7f9c97;font-size:19px;color:#35535a;";
            paragraphStyle = "margin:0 0 18px;font-size:16px;line-height:2;color:#465458;letter-spacing:.02em;";
            quoteStyle = "margin:18px 0;padding:10px 14px;border-left:3px solid #7f9c97;background:#f4f8f6;color:#526366;";
        } else if (selectedTemplate == 3) {
            titleStyle = "margin:0 0 18px;padding:10px 14px;border-left:4px solid #426b88;background:#f2f6f9;font-size:23px;line-height:1.5;color:#334b5b;";
            subheadingStyle = "margin:22px 0 10px;padding-bottom:7px;border-bottom:1px solid #d5e1e8;font-size:18px;color:#426b88;";
            paragraphStyle = "margin:0 0 15px;padding:0 0 12px;border-bottom:1px dashed #dce5eb;font-size:15px;line-height:1.9;color:#3f4b54;";
            quoteStyle = "margin:16px 0;padding:10px 14px;border-left:3px solid #426b88;background:#f2f6f9;color:#4d5d67;";
        } else if (selectedTemplate == 4) {
            titleStyle = "margin:0 0 22px;padding:0 0 14px;text-align:center;border-bottom:1px solid #e9ded5;font-size:23px;line-height:1.6;color:#765b4f;";
            subheadingStyle = "margin:24px 0 12px;padding-left:10px;border-left:3px solid #b4876d;font-size:19px;color:#765b4f;";
            paragraphStyle = "margin:0 0 18px;text-indent:2em;font-size:16px;line-height:2.05;color:#514641;";
            quoteStyle = "margin:18px 0;padding:11px 15px;border-left:3px solid #b4876d;background:#faf5f0;color:#66584f;";
        } else {
            titleStyle = "margin:0 0 18px;padding:12px 14px;border:1px solid #d9e3eb;border-radius:10px;background:#f1f5f9;font-size:23px;line-height:1.5;color:#385477;";
            subheadingStyle = "margin:22px 0 10px;padding:8px 12px;border-left:3px solid #6f9b8b;border-radius:0 8px 8px 0;background:#edf4f2;font-size:18px;color:#3b6b6b;";
            paragraphStyle = "margin:0 0 12px;padding:12px 14px;border-left:3px solid #6f9b8b;border-radius:0 10px 10px 0;background:#f6f9f8;font-size:15px;line-height:1.9;color:#3f4b4b;";
            quoteStyle = "margin:16px 0;padding:12px 14px;border-left:3px solid #6686b5;border-radius:0 10px 10px 0;background:#f2f5f9;color:#4d5d67;";
        }
        String listStyle = "margin:0 0 18px;padding-left:1.5em;font-size:15px;line-height:1.9;color:#45494c;";
        String codeStyle = "padding:2px 5px;border-radius:4px;background:#f2f2f0;color:#8a4637;font-family:monospace;";
        String preStyle = "overflow-x:auto;margin:14px 0;padding:12px;border-radius:10px;background:#f5f5f3;font-size:13px;line-height:1.6;";
        String tableStyle = "width:100%;border-collapse:collapse;margin:16px 0;font-size:14px;line-height:1.7;";
        String tableHeadStyle = "padding:8px 10px;border:1px solid #e5e5e2;background:#f5f5f3;text-align:left;font-weight:700;";
        String tableCellStyle = "padding:8px 10px;border:1px solid #e5e5e2;text-align:left;";
        String html = source.replace("<h1>", "<h1 style=\"" + titleStyle + "\">")
                .replace("<h2>", "<h2 style=\"" + subheadingStyle + "\">")
                .replace("<h3>", "<h3 style=\"" + subheadingStyle + "font-size:17px;\">")
                .replace("<h4>", "<h4 style=\"" + subheadingStyle + "font-size:16px;\">")
                .replace("<h5>", "<h5 style=\"" + subheadingStyle + "font-size:15px;\">")
                .replace("<h6>", "<h6 style=\"" + subheadingStyle + "font-size:14px;\">")
                .replace("<p>", "<p style=\"" + paragraphStyle + "\">")
                .replace("<ul>", "<ul style=\"" + listStyle + "\">")
                .replace("<ol>", "<ol style=\"" + listStyle + "\">")
                .replace("<li>", "<li style=\"margin:0 0 7px;\">")
                .replace("<blockquote>", "<blockquote style=\"" + quoteStyle + "\">")
                .replace("<strong>", "<strong style=\"font-weight:700;\">")
                .replace("<em>", "<em style=\"font-style:italic;\">")
                .replace("<del>", "<del style=\"text-decoration:line-through;color:#777;\">")
                .replace("<code>", "<code style=\"" + codeStyle + "\">")
                .replace("<pre>", "<pre style=\"" + preStyle + "\">")
                .replace("<table>", "<table style=\"" + tableStyle + "\">")
                .replaceAll("<th(?=[ >])", "<th style=\"" + tableHeadStyle + "\"")
                .replaceAll("<td(?=[ >])", "<td style=\"" + tableCellStyle + "\"")
                .replace("<a ", "<a style=\"color:" + linkColor + ";text-decoration:underline;\" ")
                .replace("<img ", "<img style=\"max-width:100%;height:auto;\" ")
                .replace("<hr />", "<hr style=\"margin:22px 0;border:0;border-top:1px solid #e5e5e2;\">");
        return html;
    }

    private String makeArticleFragment(Article article) {
        String title = escapeHtml(article.title).replace("\n", "<br>");
        StringBuilder html = new StringBuilder();
        if (selectedTemplate == 0) {
            html.append("<h1 style=\"margin:0 auto 10px;text-align:center;font-size:24px;line-height:1.48;font-weight:700;color:#25292c;letter-spacing:.02em;\">")
                    .append(title).append("</h1>")
                    .append("<div style=\"width:34px;height:3px;margin:0 auto 22px;background:#e85d43;border-radius:4px;\"></div>");
        } else if (selectedTemplate == 1) {
            html.append("<h1 style=\"margin:0 0 20px;padding:10px 0 10px 14px;border-left:4px solid #e85d43;font-size:23px;line-height:1.5;font-weight:700;color:#25292c;\">")
                    .append(title).append("</h1>");
        } else if (selectedTemplate == 2) {
            html.append("<h1 style=\"margin:0 0 22px;padding:0 0 14px;text-align:center;border-bottom:1px solid #d9e1df;font-size:23px;line-height:1.5;font-weight:700;color:#35535a;\">")
                    .append(title).append("</h1>");
        } else if (selectedTemplate == 3) {
            html.append("<h1 style=\"margin:0 0 18px;padding:10px 14px;border-left:4px solid #426b88;background:#f2f6f9;font-size:23px;line-height:1.5;font-weight:700;color:#334b5b;\">")
                    .append(title).append("</h1>");
        } else if (selectedTemplate == 4) {
            html.append("<h1 style=\"margin:0 0 22px;padding:0 0 14px;text-align:center;border-bottom:1px solid #e9ded5;font-size:23px;line-height:1.6;font-weight:700;color:#765b4f;\">")
                    .append(title).append("</h1>");
        } else {
            html.append("<h1 style=\"margin:0 0 18px;padding:12px 14px;border:1px solid #d9e3eb;border-radius:10px;background:#f1f5f9;font-size:23px;line-height:1.5;font-weight:700;color:#385477;\">")
                    .append(title).append("</h1>");
        }
        for (String paragraph : article.paragraphs) {
            String text = escapeHtml(paragraph).replace("\n", "<br>");
            if (selectedTemplate == 0) {
                html.append("<p style=\"margin:0 0 18px;font-size:16px;line-height:1.95;color:#40464a;letter-spacing:.01em;\">")
                        .append(text).append("</p>");
            } else if (selectedTemplate == 1) {
                html.append("<p style=\"margin:0 0 13px;padding:12px 14px;background:#fff6f3;border-left:3px solid #e85d43;border-radius:0 10px 10px 0;font-size:15px;line-height:1.9;color:#45494c;\">")
                        .append(text).append("</p>");
            } else if (selectedTemplate == 2) {
                html.append("<p style=\"margin:0 0 18px;font-size:16px;line-height:2;color:#465458;letter-spacing:.02em;\">")
                        .append(text).append("</p>");
            } else if (selectedTemplate == 3) {
                html.append("<p style=\"margin:0 0 15px;padding:0 0 12px;border-bottom:1px dashed #dce5eb;font-size:15px;line-height:1.9;color:#3f4b54;\">")
                        .append(text).append("</p>");
            } else if (selectedTemplate == 4) {
                html.append("<p style=\"margin:0 0 18px;text-indent:2em;font-size:16px;line-height:2.05;color:#514641;\">")
                        .append(text).append("</p>");
            } else {
                html.append("<p style=\"margin:0 0 12px;padding:12px 14px;border-left:3px solid #6f9b8b;border-radius:0 10px 10px 0;background:#f6f9f8;font-size:15px;line-height:1.9;color:#3f4b4b;\">")
                        .append(text).append("</p>");
            }
        }
        return "<section style=\"max-width:100%;\">" + html + "</section>";
    }

    private String articleToPlainText(Article article) {
        StringBuilder plain = new StringBuilder(article.title);
        for (String paragraph : article.paragraphs) {
            if (plain.length() > 0) plain.append("\n\n");
            plain.append(paragraph);
        }
        return plain.toString();
    }

    private String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String desktopUserAgent(String current) {
        Matcher matcher = Pattern.compile("Chrome/([0-9.]+)").matcher(current == null ? "" : current);
        String version = matcher.find() ? matcher.group(1) : "131.0.0.0";
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"
                + version + " Safari/537.36";
    }

    private int desktopInitialScalePercent() {
        float density = getResources().getDisplayMetrics().density;
        int widthPx = portalWebView != null && portalWebView.getWidth() > 0
                ? portalWebView.getWidth() : getResources().getDisplayMetrics().widthPixels;
        float fitScale = (widthPx / density) / (float) DESKTOP_VIEWPORT_WIDTH;
        return Math.max(25, Math.min(100, Math.round(fitScale * 100f)));
    }

    private String desktopViewportScript() {
        String initialScale = String.format(java.util.Locale.US, "%.2f",
                desktopInitialScalePercent() / 100f);
        return "(function(){var c='width=" + DESKTOP_VIEWPORT_WIDTH + ",initial-scale=" + initialScale
                + ",minimum-scale=0.25,maximum-scale=5,user-scalable=yes';"
                + "var a=document.querySelectorAll('meta[name=viewport]');"
                + "if(!a.length){var m=document.createElement('meta');m.name='viewport';"
                + "m.content=c;(document.head||document.documentElement).appendChild(m);}"
                + "else{for(var i=0;i<a.length;i++){a[i].setAttribute('content',c);}}"
                + "document.documentElement.style.minWidth='" + DESKTOP_VIEWPORT_WIDTH + "px';"
                + "if(document.body){document.body.style.minWidth='" + DESKTOP_VIEWPORT_WIDTH + "px';}"
                + "window.dispatchEvent(new Event('resize'));})()";
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(roundRect(Color.WHITE, 20, 1, LINE));
        return card;
    }

    private TextView button(String label, int background, int foreground, int textSize) {
        TextView view = text(label, textSize, foreground, Typeface.BOLD);
        view.setGravity(Gravity.CENTER);
        view.setBackground(roundRect(background, 16, 0, Color.TRANSPARENT));
        return view;
    }

    private TextView text(String label, int size, int color, int style) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif", style));
        view.setIncludeFontPadding(false);
        return view;
    }

    private GradientDrawable roundRect(int fill, int radiusDp, int strokeWidthDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeWidthDp > 0) drawable.setStroke(dp(strokeWidthDp), strokeColor);
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private LinearLayout wrapScroll(ScrollView scroll) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return wrapper;
    }

    private List<String> listOf(String... values) {
        List<String> list = new ArrayList<>();
        for (String value : values) list.add(value);
        return list;
    }

    private void hideKeyboard() {
        if (articleInput == null) return;
        InputMethodManager inputManager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        inputManager.hideSoftInputFromWindow(articleInput.getWindowToken(), 0);
        articleInput.clearFocus();
    }

    private void chooseMarkdownFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/markdown", "text/x-markdown", "text/plain", "application/octet-stream"
        });
        try {
            startActivityForResult(Intent.createChooser(intent, "选择 Markdown 文件"), REQUEST_MARKDOWN_IMPORT);
        } catch (Exception e) {
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
        }
    }

    private void importMarkdownFile(Uri uri) {
        try {
            InputStream stream = getContentResolver().openInputStream(uri);
            if (stream == null) throw new IllegalStateException("文件无法读取");
            StringBuilder contents = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (contents.length() > 0) contents.append('\n');
                    contents.append(line);
                }
            }
            String markdown = contents.toString().replaceFirst("^\\uFEFF", "");
            if (markdown.trim().isEmpty()) {
                Toast.makeText(this, "这个 Markdown 文件没有内容", Toast.LENGTH_SHORT).show();
                return;
            }
            markdownMode = true;
            articleInput.setText(markdown);
            articleInput.setSelection(articleInput.length());
            renderPreview();
            hideKeyboard();
            Toast.makeText(this, "Markdown 已导入，可继续选择模板", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "导入失败，请确认文件为 UTF-8 编码", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_MARKDOWN_IMPORT) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                importMarkdownFile(data.getData());
            }
            return;
        }
        if (requestCode == REQUEST_FILE_CHOOSER && filePathCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    result = new Uri[count];
                    for (int i = 0; i < count; i++) result[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    result = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(result);
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (portalVisible) {
            if (portalWebView != null && portalWebView.canGoBack()) {
                portalWebView.goBack();
            } else {
                showEditor();
            }
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (previewWebView != null) previewWebView.destroy();
        if (portalWebView != null) portalWebView.destroy();
        super.onDestroy();
    }

    private static final class Article {
        final String title;
        final List<String> paragraphs;

        Article(String title, List<String> paragraphs) {
            this.title = title;
            this.paragraphs = paragraphs;
        }
    }
}
