# tirafo 词典来源与待办

`TiryWebsite/Tirvod/magicfont/tirafo-dictionary.json` 现在是 **v2.0.0，190 词 / 304 个义项**，直接由《单词.xlsx》重建。0 条「待补」。

## 原表结构（重要）

Sheet1 是**一行一词、一列一词性**：

| 列 | 表头 | 对应 pos |
| --- | --- | --- |
| A | 单词或短语 | `word` |
| B | 中文翻译（附加后翻译用 ep. 表示） | `n.` / `sq.n.` |
| C | 动词 | `v.` |
| D | 形容词、冠词或同副词 | `ad.` / `ed.` / `ap.` |
| E | 代词 | `r.n.` |
| F | 连词 | `co.` |
| G | 介词 | `em.` |
| H | 数词 | `ni.` |
| I | 语气词 | `iy.` |
| J | 附加词 | `ep.` |
| K | 缩写 | 不是义项，是该词的缩写形 → 收进 `alias` |

所以一个词只要是「名词＋动词＋形容词」，就在 B/C/D 三列各写一条，词典里就是 3 个 sense，`pos` 写成 `n./v./ad.`。**190 个词里有 84 个是多词性**，义项最多的 `ret` 一条占了 9 个词性（n./v./ad./r.n./co./em./ni./iy./ep.）。

## 一词多性怎么写

```json
{"word": "blij", "pos": "n./v./ad.",
 "senses": [{"zh": "信任，可信度", "en": "trust; credibility", "pos": "n."},
            {"zh": "（几乎）完全信任", "en": "to trust almost completely", "pos": "v."},
            {"zh": "（几乎）完全信任的", "en": "trusting", "pos": "ad."}]}
```

`senses[]` 按词性拆义，每条自带 `pos`；`ep` 为 true 的义只在接附加词之后成立。App 只把 `pos` 和 `senses[].zh/en` 拼成副标题，sense 里的 `pos` 当前不显示。

## 缩写列（K）怎么处理

K 列的值是该词的缩写形，归到 `alias`，所以搜 `n.` / `v.` / `ad.` / `ap.` / `ed.` / `em.` / `ep.` / `co.` / `cr.` / `r.n.` / `sq.n.` / `ab.` / `ni.` / `iy.` / `rt'` 都能直接命中对应词。

## 词性缩写表（沿用原表）

`n.` 名词，`sq.n.` 特有名词，`v.` 动词，`ad.` 形容词，`ap.` 副词，`ed.` 冠词，`r.n.` 代词，`co.` 连词，`em.` 介词，`ni.` 数词，`iy.` 语气词，`ep.` 附加词，`ab.` 缩写，`cr.` 词组。

## 待你确认的几处

1. `lab` / `smin` 的名词列写的是「大的」「小的」，先收作「大东西」「小东西」；如果它们其实是形容词，告诉我改到 `ad.`。
2. `nem` 的 ad 列写「不，飞」，「飞」像误笔，暂只收「不」。
3. `dem` 与 `nem` 的 K 列都写了 `'em`，否定词 `'em` 现在挂两条。
4. `edem` 的「同非」按 ed（和）＋非 推成 NAND，其余 `orut` 或 / `orit` 或非 / `oret` 或同 已按 NOR/XNOR 对齐。
5. `iz`（系动词，`Tem iz friz`）原词表没有，已补一条。
6. `hopëdexmir` 的 `ë`（U+00EB）字体里没字形，26 键也打不出，现在词条能查到但没法用键盘输入。

## 怎么继续改

直接改字体仓库里的 `Tirvod/magicfont/tirafo-dictionary.json`。App 运行时自己拉（缓存 6 小时），不重装 APK 也能生效；想马上生效就在键盘里下拉刷新或等缓存过期。
