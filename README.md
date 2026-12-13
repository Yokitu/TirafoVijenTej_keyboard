# TirafoVijenTej 键盘

一个 26 键的 Android 输入法，用来打 **TirafoVijenTej** —— 这套字形是我在 TurboWarp 里手绘的，共 95 个造型，本体是字体仓库 [TiryWebsite/Tirvod/magicfont](https://github.com/Yokitu/TiryWebsite/tree/main/Tirvod/magicfont)。

纯 Java、零第三方依赖，只用了 Android framework 自带的 API，clone 下来可以直接用 Android Studio 打开构建。

## 它做什么

- **26 键**：a–z 常规布局，长按 Shift 锁大写。键帽默认就是 Tirafo 字形，右上角小字标着对应的拉丁字符，关掉字形也认得出键位。
- **两种模式**：映射模式输出真实字符（`a` `1` `，`），私用区模式输出 `U+E0xx`。工具栏一键切换，正在打的词会跟着转。
- **字符转换（⇄）**：把选中的文字、正在输入的词、或者光标前的词，整体转成当前模式的码位。
- **字形面板（字）**：95 个造型全铺出来，点一下就上屏；小猫、圆环这种没有真实字符的造型就只能从这里进。
- **网上词典**：按语言分文件，从仓库里拉，6 小时过期；拉不到就静默用缓存。
- **用户词典**：打过的词自动进 SQLite，候选按频次排；可以查看、搜索、增删、导出/导入 JSON。
- **日夜配色**、按键震动/按键音可关。

## 构建

```bash
# 需要 JDK 17 与 Android SDK 34
./gradlew assembleDebug
```

- `applicationId`：`top.itlaozai.tirafoime`
- `minSdk 21` / `targetSdk 34` / `compileSdk 34`
- AGP 8.5.2 / Gradle 8.7

仓库里没有 `gradle-wrapper.jar`（二进制不方便走网页上传）。Android Studio 首次打开会自动补上，或者手动执行一次：

```bash
gradle wrapper --gradle-version 8.7
```

## 直接下 APK（不用自己构建）

每次 push 到 `main`，GitHub Actions 会自动构建 debug APK 并挂到 Release：

- 下载页：<https://github.com/Yokitu/TirafoVijenTej_keyboard/releases>
- 里面最新的 `app-debug.apk` 手机上点开就能装

工作流在 [.github/workflows/android-build.yml](.github/workflows/android-build.yml)，直接用服务器上的 Gradle 8.7 构建，不依赖仓库里缺失的 `gradle-wrapper.jar`；同一份产物也会留在对应那次 Actions 运行的 Artifacts 里。

构建前还会自动去字体仓库拉一次 `en` / `zh` / `tirafo` 三份词典塞进 APK：**改线上词典就等于改 APK 里的词库**，不用动这里的源码。拉下来有变化会自动回写本仓库，提交信息带 `[skip ci]`，不会再多跑一轮。

## 装到手机上

1. 安装 APK。
2. 打开「Tirafo 键盘」App → 点「① 在系统里启用本输入法」→ 在列表里勾选。
3. 回到 App → 点「② 切换到本输入法」。
4. 任意输入框唤起键盘即可。

## 字体怎么进的包

字体二进制不方便用网页提交，所以 `TirafoVijenTej-MappingPUA.ttf` 以 base64 文本存在
`app/src/main/assets/fonts/tirafo.ttf.b64`，首次运行时解码到 `cacheDir` 再交给 `Typeface`。
源文件在字体仓库 `fonts/` 目录，19,056 字节，解出来和原文件逐字节一致。

## 词典

设置里可改词典地址，默认：

```
https://raw.githubusercontent.com/Yokitu/TiryWebsite/main/Tirvod/magicfont/
```

文件名规则 `<语言>-dictionary.json`，已有 `tirafo`、`en`、`zh` 三份。
**格式说明见 [docs/dictionary-format.md](docs/dictionary-format.md)**，完整示例见 `docs/tirafo-dictionary.example.json`。

App 内置的初始词库：`zh` 308 条（高频日常词，词性统一用 `n.` `v.` `adj.` 这类缩写）、`en` 71 条，断网第一次装也有东西可查。查词支持三种写法（前两个都忽略大小写与全半角）：

- **打汉字**：直接打 `你`，精确命中排第一，其余按频次和词长排；
- **打拼音**：连写或带空格都行 —— `nihao` 与 `ni hao` 都能查到 `你好`；
- **打 Tirafo**：用私用区码位或映射字符输入，先归一化再查。

`tirafo` 那份等你写（404 时静默回退到内置的空占位，不会报错）。

## 目录

```
app/src/main/java/top/itlaozai/tirafoime/
  TirafoIME.java      输入法服务：界面拼装、composing、候选、模式切换、转换
  KeyboardView.java   自绘键盘（4 行，字母页 + 符号页）
  GlyphPanel.java     字形面板
  DictPanel.java      词典面板
  GlyphTable.java     字形表（真实字符 ↔ 私用区，双向映射）
  OnlineDict.java     网上词典（前缀索引、缓存、后台刷新）
  UserDict.java       用户词典（SQLite）
  FontStore.java      字体 base64 解码与缓存
  Prefs.java          设置项
  SettingsActivity.java / UserDictActivity.java
  Ui.java             dp/sp、日夜配色、圆角背景
app/src/main/assets/
  glyphs.json         95 条字形元数据
  fonts/tirafo.ttf.b64
  dict/{tirafo,en,zh}.json   zh 308 条 / en 71 条 / tirafo 待写
docs/dictionary-format.md
.github/workflows/android-build.yml
```

## 许可

见 [LICENSE](LICENSE)。字形与字体另见字体仓库的说明。
