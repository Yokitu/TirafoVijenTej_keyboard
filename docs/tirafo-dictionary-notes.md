# tirafo 词典来源与待办

`TiryWebsite/Tirvod/magicfont/tirafo-dictionary.json` 的初版是照《单词.xlsx》生成的，189 条，全部保留，一条没删。

## 数据怎么来

| 来源 | 条数 | 说明 |
| --- | --- | --- |
| Sheet1 「中文翻译」列 | 113 | 直接当 `senses[].zh`，英文是我补的翻译 |
| Sheet2 语法示例 | 9 | `iv` 我、`niy` 你、`tem` 他们、`iz` 是、`fat` 飞、`roy` 爱、`oz` 的、`qu` 疑问词、`es` 是否、`su` 会 |
| 构词规律推得 | 11 | `adu` `apu` `coyur` `edu` `emu` `epu` `iyu` `nu` `vu` `ribanp` `sqit` —— 这些的 `Xä` 形在表里是「形容词」「副词」这类词性名称，所以 X 推断为词性附加词，`note` 里已标「推得」 |
| 待补 | 56 | 表里没填释义，只存了词形，`note` 写的是「释义待补（原表未填）」 |

## 已知问题

- **`hopëdexmir` 里的 `ë`（U+00EB）字体没有这个字形**，键盘 26 键也打不出。要么改成 `e`，要么给字体加一个字、再给键盘加一个长按入口。
- **同义词对**：`blij` / `bliy`（信任）、`Bifälim` / `Situbus`（不祥之地）、`ise` / `isu`（骂人的两个档次）。词典里都留着，`note` 互相注明。
- **`cr.` / `ep.` / `sq.`** 这三个表里的前缀已转成 `tags`，没有当释义用。
- `ati quä`、`ribanp nuä`、`sqit nuä`、`hab ter`、`ees frig` 是带空格的词组，整串输入才能命中（读音索引已忽略空格）。

## 怎么继续填

直接改字体仓库里的 `Tirvod/magicfont/tirafo-dictionary.json` 就行：

```json
{"word": "tam", "pos": "pron.", "senses": [{"zh": "他／她／它", "en": "he; she; it"}], "freq": 8}
```

把 `"note": "释义待补（原表未填）"` 换成 `senses` 即可。下次构建 APK 时会自动拉下来、回写本仓库，不需要改任何代码。

`freq` 不填默认 0，会排在后面；人称代词、水/猫/家这类常用词建议给 7～10。
