# 公众号排版助手

一款用于微信公众号文章排版的 Android 应用。导入 Markdown 后，可以套用排版模板、预览效果并复制富文本；也可以在应用内打开微信公众号网页编辑器继续编辑。

## 主要功能

- 导入 Markdown 文章内容。
- 使用 CommonMark 解析 Markdown 格式。
- 从 6 款排版模板中选择样式。
- 预览排版效果，并复制为富文本。
- 通过 Android WebView 打开微信公众号网页编辑器；可在网页中扫码登录。

## 使用流程

1. 导入 Markdown 文章。
2. 选择一个排版模板并预览。
3. 复制排版后的富文本。
4. 打开微信公众号网页编辑器，扫码登录后粘贴并继续编辑。

## 系统要求

最低支持 Android 7.0（API 24）。

## 下载

当前正式版：**0.8.1**

- [查看 GitHub Release](https://github.com/threely-lab/wechat-article-studio/releases/tag/v0.8.1)
- [直接下载 APK](https://github.com/threely-lab/wechat-article-studio/releases/download/v0.8.1/article-studio-release-0.8.1.apk)

## 技术说明

应用使用 Java 编写，微信公众号网页编辑器通过 Android WebView 加载，Markdown 解析使用 CommonMark。
