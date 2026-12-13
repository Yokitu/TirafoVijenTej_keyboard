# tirafo 词典来源与待办

`TiryWebsite/Tirvod/magicfont/tirafo-dictionary.json` 目前是 v1.1.0，**193 条**：原表 189 条 + `nu ivand` + `vu grupo` + `vu rat` + 漏列的系动词 `iz`。

## 一词多性怎么写

Tirafo 的根词大多不锁死词性，靠 `nu` / `vu` / `adu` 这些附加词转。所以：

- `pos` 支持斜线组合，如 `"n./v./adj."`，目前 **24 条**是多词性；
- `senses[]` 按词性拆义，每条 sense 自己带 `pos`，例如：

```json
{"word": "blij", "pos": "n./v./adj.",
 "senses": [{"zh": "信任，可信度", "en": "trust; credibility", "pos": "n."},
            {"zh": "相信，信任", "en": "to trust; believe", "pos": "v."},
            {"zh": "可信的", "en": "trustworthy", "pos": "adj."}]}
```

- 由附加词生出、且意义明显不同的组合，另建一条：`nu ivand`（n. 请求）、`vu grupo`（v. 分类）、`vu rat`（v. 借）；同时把该义写回根词的 `senses`，两种写法都能查到。

> App 目前只把 `pos` 和 `senses[].zh/en` 拼成一行副标题，**sense 里的 `pos` 会忽略**，不影响显示；它是给以后做分词显示、或者给网站渲染用的。

## 表里三个前缀的意思

| 前缀 | 含义 | 词典里怎么处理 |
| --- | --- | --- |
| `ep.` | **该义只在接上另一个词之后才成立**。`ivand` 单独用是语气词「请、求求了」，加了 `nu` 才是名词「请求」 | 单独的词按它的独立义写，另把组合形单独建一条，两条 `note` 互相指向 |
| `sq.` | 特有名词 | `pos` 写 `sq.n.`，并打 `sq.` 标签 |
| `cr.` | 词组（整体成词，不能拆字面理解） | 保留整串词形，打 `cr.` 标签 |

## 数据构成（193 条）

| 来源 | 条数 | 说明 |
| --- | --- | --- |
| Sheet1「中文翻译」列 | 116 | 直接当 `senses[].zh`，英文是补的翻译 |
| Sheet2 语法示例 | 9 | `iv` 我、`niy` 你、`tem` 他们、`iz` 是、`fat` 飞、`oz` 的、`qu` 疑问词、`es` 是否、`su` 会 |
| 构词规律推得 | 10 | `adu` `apu` `coyur` `edu` `emu` `epu` `nu` `ribanp` `sqit` `vu`：它们的 `Xä` 形在表里是词性名称，所以 X 推断为词性附加词 |
| 附加词组合形 | 3 | `nu ivand`、`vu grupo`、`vu rat` |
| 待补 | 56 | 表里没填释义，只存词形，`note` 写「释义待补（原表未填）」 |

## 已知问题

- **`hopëdexmir` 里的 `ë`（U+00EB）字体没这个字形**，26 键也打不出。要么改成 `e`，要么给字体加一个字、再给键盘加一个长按入口。
- **同义词对**：`blij` / `bliy`（信任）、`Bifälim` / `Situbus`（不祥之地）、`ise` / `isu`。全留着，`note` 互相注明。
- 带空格的词条（`ati quä`、`ribanp nuä`、`sqit nuä`、`hab ter`、`ees frig`、`nu ivand`、`vu grupo`、`vu rat`）要整串输入才命中；读音索引已忽略空格。
- 原表没有系动词 `iz`（只在 Sheet2 例句里出现），已补。

## 怎么继续填

直接改字体仓库里的 `Tirvod/magicfont/tirafo-dictionary.json`，把 `"note": "释义待补（原表未填）"` 换成 `senses` 即可。App 运行时会自己去拉（缓存 6 小时），不用重装 APK。

`freq` 不填默认 0，会排在后面；人称代词、水/猫/家这类常用词建议给 7～10。
